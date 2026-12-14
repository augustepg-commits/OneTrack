package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.auth.diagnoseAppCheckFailure
import com.example.data.model.AiLabelSuggestion
import com.example.data.model.ImportedMlProduct
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class ScreenshotListingProposal(
    val imported: ImportedMlProduct,
    val photoYMin: Int?,
    val photoXMin: Int?,
    val photoYMax: Int?,
    val photoXMax: Int?
)

class PartLabelAiAnalyzer(
    private val userApiKeyProvider: () -> String? = { null },
    private val devApiClient: GeminiDeveloperApiClient = GeminiDeveloperApiClient()
) {

    private val labelSchema = Schema.obj(
        properties = mapOf(
            "whatIsIt" to Schema.string(
                description = "Explicación breve y clara en español de qué repuesto automotriz es la pieza o etiqueta."
            ),
            "suggestedTitle" to Schema.string(
                description = "Título comercial claro para publicar en Venezuela (máx. 65 caracteres, incluye tipo, marca y aplicación si aplica)."
            ),
            "sku" to Schema.string(
                description = "Código de parte, OEM o referencia leído en la etiqueta; cadena vacía si no es legible."
            ),
            "brand" to Schema.string(
                description = "Marca detectada en la etiqueta o empaque; cadena vacía si no aparece."
            ),
            "vehicleCompatibility" to Schema.string(
                description = "Vehículos, motores o años compatibles habituales en Venezuela según el código/etiqueta."
            ),
            "suggestedPriceUsd" to Schema.double(
                description = "Precio de venta sugerido al público en dólares USD en el mercado venezolano."
            ),
            "priceRangeNote" to Schema.string(
                description = "Nota corta en español explicando el rango estimado en Venezuela en USD y nivel de calidad/marca."
            ),
            "description" to Schema.string(
                description = "Descripción comercial lista para enviar por WhatsApp a clientes (incluye qué es, código, marca y compatibilidad)."
            ),
            "searchQueries" to Schema.array(
                items = Schema.string(),
                description = "1 a 2 consultas cortas para buscar fotos reales del repuesto en Mercado Libre Venezuela (ej. código OEM + tipo de pieza)."
            )
        ),
        optionalProperties = listOf("sku", "brand", "vehicleCompatibility", "searchQueries")
    )

    private val systemPromptText =
        "Eres un especialista experto en repuestos automotrices y maquinaria diésel en Venezuela " +
            "(marcas frecuentes como Toyota, Chevrolet, Isuzu, Mitsubishi, Cummins, PAI, Denso, Bosch, ACDelco, etc.). " +
            "Analizas fotografías de etiquetas, códigos de barras, cajas o piezas de repuestos. " +
            "Responde SIEMPRE en español natural comercial venezolano, sé preciso con los códigos impresos en la etiqueta " +
            "y estima un precio justo de mercado en dólares USD para Venezuela. Si algún dato no aparece claramente en la etiqueta, " +
            "dedúcelo solo si es estándar para ese número de parte exacto o déjalo breve sin inventar compatibilidades falsas."

    private val systemPrompt = content {
        text(systemPromptText)
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = labelSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    suspend fun analyzeLabelBitmap(bitmap: Bitmap): AiLabelSuggestion {
        val scaledBitmap = scaleBitmapForVision(bitmap, maxSide = 1024)
        try {
            val userPromptText =
                "Analiza esta etiqueta o empaque de repuesto. Identifica qué repuesto es, lee el número de parte/SKU y marca, " +
                    "redacta un título comercial atractivo, sugiere un precio de venta en USD realista para Venezuela con su rango estimado, " +
                    "indica los vehículos compatibles si los conoces, redacta una descripción lista para compartir al cliente, " +
                    "y propone 1 o 2 consultas cortas para buscar fotos de referencia del producto."

            val personalApiKey = userApiKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
            val jsonString = if (personalApiKey != null) {
                devApiClient.generateStructuredJsonWithImage(
                    apiKey = personalApiKey,
                    bitmap = scaledBitmap,
                    systemInstruction = systemPromptText,
                    userPrompt = userPromptText,
                    responseSchemaJson = labelRestSchemaJson()
                )
            } else {
                val prompt = content {
                    image(scaledBitmap)
                    text(userPromptText)
                }
                runWithFallback { model ->
                    generateStructuredJson(model, prompt)
                }
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("La IA no devolvió respuesta. Intenta tomar una foto más nítida de la etiqueta.")
            }

            val json = JSONObject(jsonString.trim())
            val queriesArr = json.optJSONArray("searchQueries")
            val queries = buildList {
                if (queriesArr != null) {
                    for (i in 0 until queriesArr.length()) {
                        val q = queriesArr.optString(i, "").trim()
                        if (q.isNotBlank()) add(q)
                    }
                }
            }

            return AiLabelSuggestion(
                whatIsIt = json.optString("whatIsIt", "").trim()
                    .ifBlank { "Repuesto automotriz detectado" },
                suggestedTitle = json.optString("suggestedTitle", "").trim()
                    .ifBlank { json.optString("whatIsIt", "Repuesto automotriz").trim() },
                sku = json.optString("sku", "").trim(),
                brand = json.optString("brand", "").trim(),
                vehicleCompatibility = json.optString("vehicleCompatibility", "").trim(),
                suggestedPriceUsd = json.optDouble("suggestedPriceUsd", 0.0).coerceAtLeast(0.0),
                priceRangeNote = json.optString("priceRangeNote", "").trim(),
                description = json.optString("description", "").trim(),
                searchQueries = queries
            )
        } finally {
            if (scaledBitmap !== bitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    private val screenshotSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(
                description = "Título completo del repuesto o artículo mostrado en la captura de pantalla."
            ),
            "salePriceUsd" to Schema.double(
                description = "Precio en dólares USD mostrado en la publicación; 0 si solo aparece en Bolívares o no es visible."
            ),
            "currencyNote" to Schema.string(
                description = "Si el precio estaba en Bs/VES u otra moneda o hay varios precios, nota explicativa breve; vacío si está en USD."
            ),
            "sku" to Schema.string(
                description = "Código de parte, SKU o ID MLV visible en la captura; vacío si no aparece."
            ),
            "vehicleCompatibility" to Schema.string(
                description = "Marca o vehículo compatible visible en el título o ficha."
            ),
            "description" to Schema.string(
                description = "Descripción comercial clara armada con la información visible en la captura."
            ),
            "photoYMin" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde superior ajustado SOLO al repuesto físico dentro de la foto principal (excluye menús, títulos, precios, botones, miniaturas laterales y texto de la página)."
            ),
            "photoXMin" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde izquierdo ajustado SOLO al repuesto físico dentro de la foto principal (excluye la barra lateral de miniaturas pequeñas de la galería)."
            ),
            "photoYMax" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde inferior ajustado SOLO al repuesto físico dentro de la foto principal (excluye títulos o secciones inferiores como Características)."
            ),
            "photoXMax" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde derecho ajustado SOLO al repuesto físico dentro de la foto principal (excluye la columna derecha de precio, título y botón Comprar)."
            )
        ),
        optionalProperties = listOf(
            "currencyNote",
            "sku",
            "vehicleCompatibility",
            "photoYMin",
            "photoXMin",
            "photoYMax",
            "photoXMax"
        )
    )

    private fun buildScreenshotModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = screenshotSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryScreenshotModel by lazy {
        buildScreenshotModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackScreenshotModel by lazy {
        buildScreenshotModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    suspend fun analyzeListingScreenshot(bitmap: Bitmap): ScreenshotListingProposal {
        val scaledBitmap = scaleBitmapForVision(bitmap, maxSide = 1024)
        try {
            val userPromptText =
                "Analiza esta captura de pantalla de una publicación de venta de repuestos (por ejemplo Mercado Libre Venezuela o Marketplace). " +
                    "Extrae exactamente el título del producto, el precio en dólares USD (si está en Bolívares pon salePriceUsd=0 e indícalo en currencyNote), " +
                    "código/SKU o marca si es visible y una descripción útil para clientes. " +
                    "MUY IMPORTANTE para las coordenadas (photoYMin, photoXMin, photoYMax, photoXMax en escala 0..1000): " +
                    "distingue entre la interfaz de la página (barra izquierda de miniaturas pequeñas, botones, corazones, título, precio, Comprar ahora, textos o líneas divisoras) " +
                    "y la fotografía principal del producto (normalmente sobre fondo blanco). " +
                    "Enmarca ÚNICAMENTE la pieza/repuesto físico completo dentro de la foto principal (si el repuesto es un kit de varias piezas en esa foto principal, inclúyelas todas juntas) " +
                    "con un pequeño margen blanco limpio alrededor, dejando fuera TODA la UI de la página."

            val personalApiKey = userApiKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
            val jsonString = if (personalApiKey != null) {
                devApiClient.generateStructuredJsonWithImage(
                    apiKey = personalApiKey,
                    bitmap = scaledBitmap,
                    systemInstruction = systemPromptText,
                    userPrompt = userPromptText,
                    responseSchemaJson = screenshotRestSchemaJson()
                )
            } else {
                val prompt = content {
                    image(scaledBitmap)
                    text(userPromptText)
                }
                runWithFallback(
                    primary = primaryScreenshotModel,
                    fallback = fallbackScreenshotModel
                ) { model ->
                    generateStructuredJson(model, prompt)
                }
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("La IA no pudo leer los datos de la captura. Intenta con una captura más clara.")
            }

            val json = JSONObject(jsonString.trim())
            val title = json.optString("title", "").trim()
                .ifBlank { "Repuesto importado de captura" }
            val priceUsd = json.optDouble("salePriceUsd", 0.0).let { if (it > 0.0) it else null }
            val currencyNote = json.optString("currencyNote", "").trim().takeIf { it.isNotBlank() }

            val yMin = if (json.has("photoYMin") && !json.isNull("photoYMin")) json.optInt("photoYMin") else null
            val xMin = if (json.has("photoXMin") && !json.isNull("photoXMin")) json.optInt("photoXMin") else null
            val yMax = if (json.has("photoYMax") && !json.isNull("photoYMax")) json.optInt("photoYMax") else null
            val xMax = if (json.has("photoXMax") && !json.isNull("photoXMax")) json.optInt("photoXMax") else null

            return ScreenshotListingProposal(
                imported = ImportedMlProduct(
                    mlItemId = "",
                    mlUrl = "",
                    title = title,
                    description = json.optString("description", "").trim(),
                    salePriceUsd = priceUsd,
                    currencyNote = currencyNote,
                    sku = json.optString("sku", "").trim(),
                    vehicleCompatibility = json.optString("vehicleCompatibility", "").trim(),
                    stock = 1L,
                    photoUrls = emptyList()
                ),
                photoYMin = yMin,
                photoXMin = xMin,
                photoYMax = yMax,
                photoXMax = xMax
            )
        } finally {
            if (scaledBitmap !== bitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    private suspend fun generateStructuredJson(model: GenerativeModel, prompt: Content): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val streamed = buffer.toString()
            if (streamed.isNotBlank()) {
                streamed
            } else {
                model.generateContent(prompt).text.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isNonRetryableClientOrAppCheckError(e)) {
                throw e
            }
            Log.w(TAG, "Streaming failed (${e.javaClass.simpleName}), retrying unary generateContent on same model", e)
            currentCoroutineContext().ensureActive()
            model.generateContent(prompt).text.orEmpty()
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient/stream error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isNonRetryableClientOrAppCheckError(e: Throwable): Boolean {
        if (e is ResponseStoppedException) return true
        val chain = generateSequence<Throwable>(e) { it.cause }.toList()
        for (item in chain) {
            val cls = item.javaClass.simpleName.lowercase()
            val msg = item.message.orEmpty().lowercase()
            if ("invalidapikey" in cls || "promptblocked" in cls || "recaptcha" in cls) {
                return true
            }
            if ("app check" in msg || "appcheck" in msg || "recaptcha" in msg || "attestation" in msg ||
                "api key" in msg || "permission_denied" in msg || "permission denied" in msg ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)
            ) {
                return true
            }
        }
        return false
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isNonRetryableClientOrAppCheckError(e)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException || e is SerializationException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        // Fallback for transient stream/transport UnknownException (never triggered for 400/401/403/AppCheck)
        val cls = e.javaClass.simpleName.lowercase()
        val msg = e.message.orEmpty().lowercase()
        return "unknown" in cls || "unexpected" in msg || e.cause is IOException
    }

    private fun scaleBitmapForVision(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        val needsScale = w > maxSide || h > maxSide
        val needsConfig = source.config != Bitmap.Config.ARGB_8888
        if (!needsScale && !needsConfig) return source

        val ratio = if (needsScale) {
            minOf(maxSide.toFloat() / w.toFloat(), maxSide.toFloat() / h.toFloat())
        } else {
            1f
        }
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = if (needsScale) {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }
        if (scaled.config == Bitmap.Config.ARGB_8888) {
            return scaled
        }
        val argb = scaled.copy(Bitmap.Config.ARGB_8888, false)
        if (scaled !== source) scaled.recycle()
        return argb
    }

    private fun labelRestSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject()
                .put("whatIsIt", JSONObject().put("type", "STRING"))
                .put("suggestedTitle", JSONObject().put("type", "STRING"))
                .put("sku", JSONObject().put("type", "STRING"))
                .put("brand", JSONObject().put("type", "STRING"))
                .put("vehicleCompatibility", JSONObject().put("type", "STRING"))
                .put("suggestedPriceUsd", JSONObject().put("type", "NUMBER"))
                .put("priceRangeNote", JSONObject().put("type", "STRING"))
                .put("description", JSONObject().put("type", "STRING"))
                .put(
                    "searchQueries",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put("items", JSONObject().put("type", "STRING"))
                )
        )
        put(
            "required",
            JSONArray(listOf("whatIsIt", "suggestedTitle", "suggestedPriceUsd", "priceRangeNote", "description"))
        )
    }

    private fun screenshotRestSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject()
                .put("title", JSONObject().put("type", "STRING"))
                .put("salePriceUsd", JSONObject().put("type", "NUMBER"))
                .put("currencyNote", JSONObject().put("type", "STRING"))
                .put("sku", JSONObject().put("type", "STRING"))
                .put("vehicleCompatibility", JSONObject().put("type", "STRING"))
                .put("description", JSONObject().put("type", "STRING"))
                .put(
                    "photoYMin",
                    JSONObject().put("type", "INTEGER").put(
                        "description",
                        "Coordenada normalizada 0..1000 del borde superior ajustado SOLO al repuesto físico dentro de la foto principal (excluye menús, títulos, precios, botones, miniaturas laterales y texto de la página)."
                    )
                )
                .put(
                    "photoXMin",
                    JSONObject().put("type", "INTEGER").put(
                        "description",
                        "Coordenada normalizada 0..1000 del borde izquierdo ajustado SOLO al repuesto físico dentro de la foto principal (excluye la barra lateral de miniaturas pequeñas de la galería)."
                    )
                )
                .put(
                    "photoYMax",
                    JSONObject().put("type", "INTEGER").put(
                        "description",
                        "Coordenada normalizada 0..1000 del borde inferior ajustado SOLO al repuesto físico dentro de la foto principal (excluye títulos o secciones inferiores como Características)."
                    )
                )
                .put(
                    "photoXMax",
                    JSONObject().put("type", "INTEGER").put(
                        "description",
                        "Coordenada normalizada 0..1000 del borde derecho ajustado SOLO al repuesto físico dentro de la foto principal (excluye la columna derecha de precio, título y botón Comprar)."
                    )
                )
        )
        put(
            "required",
            JSONArray(listOf("title", "salePriceUsd", "description"))
        )
    }

    companion object {
        private const val TAG = "PartLabelAiAnalyzer"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        suspend fun formatUserFriendlyAiError(
            e: Throwable,
            fallbackMessage: String
        ): String {
            if (e is GeminiApiKeyException) {
                return e.message ?: fallbackMessage
            }

            val chain = generateSequence<Throwable>(e) { it.cause }.toList()
            val detailSummary = chain.mapNotNull { item ->
                val cls = item.javaClass.simpleName
                val msg = item.message?.trim().orEmpty()
                if (msg.isNotEmpty()) "$cls: $msg" else cls
            }.distinct().joinToString(" -> ")

            val combinedLower = detailSummary.lowercase()
            if ("app check" in combinedLower || "appcheck" in combinedLower ||
                "recaptcha" in combinedLower || "403" in combinedLower || "attestation" in combinedLower
            ) {
                return "Error de verificación Firebase App Check / reCAPTCHA al conectar con la IA.\nDetalle: $detailSummary"
            }

            if (chain.any { it is IOException } || "unknownhost" in combinedLower ||
                "failed to connect" in combinedLower || "timeout" in combinedLower
            ) {
                return "Error de red al conectar con el servicio de IA. Verifica tu internet e intenta de nuevo.\nDetalle: $detailSummary"
            }

            if (e is QuotaExceededException || "429" in combinedLower || "quota" in combinedLower) {
                return "Se alcanzó el límite temporal de consultas de IA. Espera unos segundos e intenta nuevamente."
            }

            if (e is ResponseStoppedException) {
                return "La IA detuvo el análisis antes de completarlo. Intenta con una imagen más clara."
            }

            val isOpaqueUnknown = "something unexpected happened" in combinedLower ||
                e.javaClass.simpleName.contains("Unknown", ignoreCase = true)
            if (isOpaqueUnknown) {
                val appCheckDiag = diagnoseAppCheckFailure()
                if (appCheckDiag != null) {
                    return "La verificación de seguridad (App Check) falló en este teléfono al llamar a la IA.\n$appCheckDiag\nDetalle: $detailSummary"
                }
            }

            return "$fallbackMessage\nDetalle: $detailSummary"
        }
    }
}
