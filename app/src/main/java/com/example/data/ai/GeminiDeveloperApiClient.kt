package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class GeminiApiKeyException(
    val httpStatus: Int,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class GeminiKeyValidationResult(
    val textModel: String,
    val imageModel: String?,
    val availableModelsCount: Int
)

class GeminiDeveloperApiClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(55, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private data class DiscoveredModels(
        val textModels: List<String>,
        val imageModels: List<String>,
        val totalSupported: Int
    )

    private val cachedModelsByKeyHash = ConcurrentHashMap<Int, DiscoveredModels>()

    suspend fun validateApiKey(apiKey: String): GeminiKeyValidationResult = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            throw GeminiApiKeyException(400, "Ingresa una clave API válida de Google AI Studio.")
        }
        val discovered = fetchAndCacheModels(cleaned, forceRefresh = true)
        val primaryText = discovered.textModels.firstOrNull()
            ?: throw GeminiApiKeyException(
                404,
                "Tu clave API es válida, pero no tiene modelos Gemini compatibles habilitados en Google AI Studio."
            )
        GeminiKeyValidationResult(
            textModel = primaryText,
            imageModel = discovered.imageModels.firstOrNull(),
            availableModelsCount = discovered.totalSupported
        )
    }

    suspend fun generateStructuredJsonWithImage(
        apiKey: String,
        bitmap: Bitmap,
        systemInstruction: String,
        userPrompt: String,
        responseSchemaJson: JSONObject
    ): String = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        val discovered = fetchAndCacheModels(cleanedKey, forceRefresh = false)
        val candidates = discovered.textModels.ifEmpty { DEFAULT_TEXT_MODELS }
        val base64Jpeg = encodeBitmapToBase64Jpeg(bitmap)

        val requestBodyJson = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(
                                JSONObject().put(
                                    "inlineData",
                                    JSONObject()
                                        .put("mimeType", "image/jpeg")
                                        .put("data", base64Jpeg)
                                )
                            )
                            .put(JSONObject().put("text", userPrompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", responseSchemaJson)
                    .put("maxOutputTokens", 4096)
            )
        }

        var lastError: Exception? = null
        for (model in candidates) {
            try {
                val responseJson = executeGenerateContent(cleanedKey, model, requestBodyJson)
                val text = extractFirstText(responseJson)
                if (text.isNotBlank()) {
                    return@withContext text
                }
                lastError = IllegalStateException("El modelo $model devolvió una respuesta vacía.")
            } catch (e: GeminiApiKeyException) {
                lastError = e
                // Never retry on invalid key / bad request / unauthorized
                if (e.httpStatus in listOf(400, 401, 403)) {
                    throw e
                }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No se pudo obtener respuesta de Gemini con tu clave API.")
    }

    suspend fun editImageToStudioWhite(
        apiKey: String,
        bitmap: Bitmap,
        prompt: String
    ): Bitmap = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        val discovered = fetchAndCacheModels(cleanedKey, forceRefresh = false)
        val candidates = discovered.imageModels.ifEmpty { DEFAULT_IMAGE_MODELS }
        val base64Jpeg = encodeBitmapToBase64Jpeg(bitmap)

        val requestBodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(
                                JSONObject().put(
                                    "inlineData",
                                    JSONObject()
                                        .put("mimeType", "image/jpeg")
                                        .put("data", base64Jpeg)
                                )
                            )
                            .put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().put(
                    "responseModalities",
                    JSONArray().put("IMAGE")
                )
            )
        }

        var lastError: Exception? = null
        for (model in candidates) {
            try {
                val responseJson = executeGenerateContent(cleanedKey, model, requestBodyJson)
                val outBitmap = extractFirstImageBitmap(responseJson)
                if (outBitmap != null) {
                    return@withContext outBitmap
                }
                lastError = IllegalStateException("El modelo $model no devolvió una imagen editada.")
            } catch (e: GeminiApiKeyException) {
                lastError = e
                if (e.httpStatus in listOf(400, 401, 403)) {
                    throw e
                }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException(
            "Tu clave de Google AI Studio no tiene habilitado un modelo de edición de imagen (Nano Banana / Flash Image)."
        )
    }

    private fun fetchAndCacheModels(apiKey: String, forceRefresh: Boolean): DiscoveredModels {
        val cacheKey = apiKey.hashCode()
        if (!forceRefresh) {
            cachedModelsByKeyHash[cacheKey]?.let { return it }
        }

        val req = Request.Builder()
            .url("$BASE_URL/models?pageSize=100")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, raw)
            }
            val root = JSONObject(raw)
            val arr = root.optJSONArray("models") ?: JSONArray()
            val allSupported = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGenerate = false
                for (m in 0 until methods.length()) {
                    if (methods.optString(m) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
                if (!supportsGenerate) continue
                val name = item.optString("name", "")
                    .removePrefix("models/")
                    .trim()
                if (name.startsWith("gemini") && "tts" !in name && "embedding" !in name) {
                    allSupported.add(name)
                }
            }

            val prioritizedText = buildList {
                for (preferred in DEFAULT_TEXT_MODELS) {
                    if (preferred in allSupported) add(preferred)
                }
                for (candidate in allSupported) {
                    if (candidate !in this && "image" !in candidate && "nano-banana" !in candidate) {
                        add(candidate)
                    }
                }
            }.ifEmpty { DEFAULT_TEXT_MODELS }

            val prioritizedImage = buildList {
                for (preferred in DEFAULT_IMAGE_MODELS) {
                    if (preferred in allSupported) add(preferred)
                }
                for (candidate in allSupported) {
                    if (candidate !in this && ("image" in candidate || "nano-banana" in candidate)) {
                        add(candidate)
                    }
                }
            }.ifEmpty { DEFAULT_IMAGE_MODELS }

            return DiscoveredModels(
                textModels = prioritizedText.take(4),
                imageModels = prioritizedImage.take(4),
                totalSupported = allSupported.size
            ).also {
                cachedModelsByKeyHash[cacheKey] = it
            }
        }
    }

    private fun executeGenerateContent(
        apiKey: String,
        modelName: String,
        bodyJson: JSONObject
    ): JSONObject {
        val req = Request.Builder()
            .url("$BASE_URL/models/$modelName:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, raw)
            }
            return JSONObject(raw)
        }
    }

    private fun mapHttpError(code: Int, rawBody: String): GeminiApiKeyException {
        val apiMessage = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val cleanDetail = apiMessage.ifBlank { rawBody.take(180) }.trim()
        val friendly = when (code) {
            400 -> if ("api key" in cleanDetail.lowercase() || "key_invalid" in cleanDetail.lowercase()) {
                "La clave API de Gemini no es válida. Verifica que la hayas copiado completa desde Google AI Studio."
            } else {
                "Solicitud rechazada por Gemini (400): $cleanDetail"
            }
            401, 403 -> "Tu clave API de Gemini fue rechazada o no tiene permisos ($code): $cleanDetail"
            404 -> "Modelo no disponible en tu cuenta de Google AI Studio (404): $cleanDetail"
            429 -> "Se agotó temporalmente la cuota gratuita de tu clave API de Gemini (429). Espera unos segundos o revisa tu cuenta en Google AI Studio."
            500, 503, 504 -> "Gemini está temporalmente ocupado ($code). Intenta nuevamente."
            else -> "Error de Gemini ($code): $cleanDetail"
        }
        return GeminiApiKeyException(code, friendly)
    }

    private fun extractFirstText(responseJson: JSONObject): String {
        val candidates = responseJson.optJSONArray("candidates") ?: return ""
        val first = candidates.optJSONObject(0) ?: return ""
        val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        return sb.toString()
    }

    private fun extractFirstImageBitmap(responseJson: JSONObject): Bitmap? {
        val candidates = responseJson.optJSONArray("candidates") ?: return null
        val first = candidates.optJSONObject(0) ?: return null
        val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
            val base64 = inlineData.optString("data", "")
            if (base64.isNotBlank()) {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (decoded != null) return decoded
            }
        }
        return null
    }

    private fun encodeBitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val DEFAULT_TEXT_MODELS = listOf(
            "gemini-4-hydrogen",
            "gemini-3.5-flash-lite",
            "gemini-3.8-flash",
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite"
        )
        val DEFAULT_IMAGE_MODELS = listOf(
            "gemini-nano-banana-2.1",
            "gemini-3.1-flash-lite-image",
            "gemini-nano-banana-3",
            "gemini-2.5-flash-image"
        )
    }
}
