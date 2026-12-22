package com.example.data.share

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class ShortenedUrlResult(
    val shortUrl: String,
    val provider: String,
    val usedCustomAlias: Boolean
)

object UrlShortenerHelper {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    /**
     * Builds a safe suggested custom alias for is.gd (letters, numbers, underscore; 5..30 chars).
     */
    fun suggestAlias(storeSlug: String): String {
        val cleaned = storeSlug.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(18)
            .ifBlank { "tienda" }
        return "onetrack_$cleaned".take(30)
    }

    fun sanitizeAlias(rawAlias: String): String {
        return rawAlias.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(30)
    }

    /**
     * Shortens a live portal HTTPS URL via is.gd (supports optional custom alias) with automatic
     * fallback to TinyURL if the alias is already taken or is.gd is unreachable.
     */
    suspend fun shorten(
        longUrl: String,
        customAlias: String = ""
    ): Result<ShortenedUrlResult> = withContext(Dispatchers.IO) {
        val cleanLong = longUrl.trim()
        if (!cleanLong.startsWith("https://") && !cleanLong.startsWith("http://")) {
            return@withContext Result.failure(IllegalArgumentException("El enlace debe comenzar con https://"))
        }

        val sanitizedAlias = sanitizeAlias(customAlias)
        val encodedUrl = URLEncoder.encode(cleanLong, "UTF-8")

        // 1. Try is.gd with custom alias (if provided and >= 5 chars)
        if (sanitizedAlias.length >= 5) {
            val isGdAliasResult = requestIsGd(encodedUrl, sanitizedAlias)
            if (isGdAliasResult.isSuccess) {
                return@withContext isGdAliasResult
            }
        }

        // 2. Fallback: is.gd without custom alias
        val isGdAuto = requestIsGd(encodedUrl, null)
        if (isGdAuto.isSuccess) {
            return@withContext isGdAuto
        }

        // 3. Fallback: TinyURL
        val tiny = requestTinyUrl(encodedUrl)
        if (tiny.isSuccess) {
            return@withContext tiny
        }

        Result.failure(
            isGdAuto.exceptionOrNull()
                ?: tiny.exceptionOrNull()
                ?: IllegalStateException("No se pudo acortar el enlace. Revisa tu conexión.")
        )
    }

    private fun requestIsGd(encodedUrl: String, alias: String?): Result<ShortenedUrlResult> {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = buildString {
                append("https://is.gd/create.php?format=json&url=").append(encodedUrl)
                if (!alias.isNullOrBlank()) {
                    append("&shorturl=").append(URLEncoder.encode(alias, "UTF-8"))
                }
            }
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = JSONObject(body)
            val shortUrl = json.optString("shorturl", "").trim()
            if (shortUrl.startsWith("https://") || shortUrl.startsWith("http://")) {
                Result.success(
                    ShortenedUrlResult(
                        shortUrl = shortUrl,
                        provider = "is.gd",
                        usedCustomAlias = !alias.isNullOrBlank()
                    )
                )
            } else {
                val errMsg = json.optString("errormessage", "No se pudo crear el enlace corto.")
                Result.failure(IllegalStateException(errMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun requestTinyUrl(encodedUrl: String): Result<ShortenedUrlResult> {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = "https://tinyurl.com/api-create.php?url=$encodedUrl"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("TinyURL no disponible ($code)"))
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
            if (body.startsWith("https://") || body.startsWith("http://")) {
                Result.success(
                    ShortenedUrlResult(
                        shortUrl = body,
                        provider = "TinyURL",
                        usedCustomAlias = false
                    )
                )
            } else {
                Result.failure(IllegalStateException("Respuesta inválida del acortador."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
