package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiLabelSuggestion
import com.example.data.model.ImportedMlProduct
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

data class ScreenshotListingProposal(
    val imported: ImportedMlProduct,
    val photoYMin: Int?,
    val photoXMin: Int?,
    val photoYMax: Int?,
    val photoXMax: Int?
)

class PartLabelAiAnalyzer {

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

    private val systemPrompt = content {
        text(
            "Eres un especialista experto en repuestos automotrices y maquinaria diésel en Venezuela " +
                "(marcas frecuentes como Toyota, Chevrolet, Isuzu, Mitsubishi, Cummins, PAI, Denso, Bosch, ACDelco, etc.). " +
                "Analizas fotografías de etiquetas, códigos de barras, cajas o piezas de repuestos. " +
                "Responde SIEMPRE en español natural comercial venezolano, sé preciso con los códigos impresos en la etiqueta " +
                "y estima un precio justo de mercado en dólares USD para Venezuela. Si algún dato no aparece claramente en la etiqueta, " +
                "dedúcelo solo si es estándar para ese número de parte exacto o déjalo breve sin inventar compatibilidades falsas."
        )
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
        val scaledBitmap = scaleBitmapForVision(bitmap, maxSide = 1280)
        try {
            val jsonString = runWithFallback { model ->
                val prompt = content {
                    image(scaledBitmap)
                    text(
                        "Analiza esta etiqueta o empaque de repuesto. Identifica qué repuesto es, lee el número de parte/SKU y marca, " +
                            "redacta un título comercial atractivo, sugiere un precio de venta en USD realista para Venezuela con su rango estimado, " +
                            "indica los vehículos compatibles si los conoces, redacta una descripción lista para compartir al cliente, " +
                            "y propone 1 o 2 consultas cortas para buscar fotos de referencia del producto."
                    )
                }
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("La IA no devolvió respuesta. Intenta tomar una foto más nítida de la etiqueta.")
            }

            val json = JSONObject(jsonString)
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
                description = "Coordenada normalizada 0..1000 del borde superior de la foto principal del producto dentro de la captura."
            ),
            "photoXMin" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde izquierdo de la foto principal del producto dentro de la captura."
            ),
            "photoYMax" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde inferior de la foto principal del producto dentro de la captura."
            ),
            "photoXMax" to Schema.integer(
                description = "Coordenada normalizada 0..1000 del borde derecho de la foto principal del producto dentro de la captura."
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
        val scaledBitmap = scaleBitmapForVision(bitmap, maxSide = 1440)
        try {
            val jsonString = runWithFallback(
                primary = primaryScreenshotModel,
                fallback = fallbackScreenshotModel
            ) { model ->
                val prompt = content {
                    image(scaledBitmap)
                    text(
                        "Analiza esta captura de pantalla de una publicación de venta de repuestos (por ejemplo Mercado Libre Venezuela o Marketplace). " +
                            "Extrae exactamente el título del producto, el precio en dólares USD (si está en Bolívares pon salePriceUsd=0 e indícalo en currencyNote), " +
                            "código/SKU o marca si es visible, una descripción útil para clientes, " +
                            "y las coordenadas normalizadas 0..1000 (photoYMin, photoXMin, photoYMax, photoXMax) que enmarcan la fotografía principal del producto en la captura."
                    )
                }
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("La IA no pudo leer los datos de la captura. Intenta con una captura más clara.")
            }

            val json = JSONObject(jsonString)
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
            Log.w(TAG, "Primary AI model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun scaleBitmapForVision(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val ratio = minOf(maxSide.toFloat() / w.toFloat(), maxSide.toFloat() / h.toFloat())
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private companion object {
        const val TAG = "PartLabelAiAnalyzer"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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
    }
}
