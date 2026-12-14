package com.example.data.importer

import com.example.data.model.ImportedMlProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class MercadoLibreImporter {

    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun importFromUrl(rawInputUrl: String): Result<ImportedMlProduct> = withContext(Dispatchers.IO) {
        try {
            val normalizedUrl = normalizeUrl(rawInputUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Ingresa un enlace válido de Mercado Libre Venezuela (https://articulo.mercadolibre.com.ve/...)")
                )

            // 1. Resolve redirects (handles shortened mercadolibre.com.ve links) & extract MLV ID
            var resolvedUrl = normalizedUrl
            var mlItemId = extractMlvId(resolvedUrl)

            var htmlCache: String? = null
            if (mlItemId == null) {
                val htmlResponse = fetchHtmlWithFinalUrl(normalizedUrl)
                if (htmlResponse != null) {
                    resolvedUrl = htmlResponse.first
                    htmlCache = htmlResponse.second
                    mlItemId = extractMlvId(resolvedUrl) ?: extractMlvId(htmlCache)
                }
            }

            if (mlItemId == null) {
                return@withContext Result.failure(
                    IllegalArgumentException("No se detectó un código MLV válido en ese enlace.")
                )
            }

            // 2. Try Mercado Libre Public API first
            val apiResult = fetchFromPublicApi(mlItemId, resolvedUrl)
            if (apiResult != null) {
                return@withContext Result.success(apiResult)
            }

            // 3. Fallback: Parse JSON-LD / OpenGraph / Preloaded State from page HTML
            val html = htmlCache ?: fetchHtmlWithFinalUrl(resolvedUrl)?.second
            if (!html.isNullOrBlank()) {
                val parsedHtml = parseFromHtml(mlItemId, resolvedUrl, html)
                if (parsedHtml != null) {
                    return@withContext Result.success(parsedHtml)
                }
            }

            Result.failure(
                IllegalStateException("Mercado Libre bloqueó temporalmente la lectura automática. Puedes completar los datos manualmente con el ID $mlItemId.")
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("No se pudo conectar con Mercado Libre: ${e.localizedMessage ?: "error de red"}")
            )
        }
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val urlMatch = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(trimmed)?.value ?: trimmed
        val withScheme = if (urlMatch.startsWith("http://", true) || urlMatch.startsWith("https://", true)) {
            urlMatch.replaceFirst("http://", "https://", ignoreCase = true)
        } else {
            "https://$urlMatch"
        }
        if (!withScheme.contains("mercadolibre", ignoreCase = true) && !withScheme.contains("mlv", ignoreCase = true)) {
            return null
        }
        return withScheme
    }

    internal fun extractMlvId(text: String): String? {
        val match = Regex("MLV-?(\\d{6,14})", RegexOption.IGNORE_CASE).find(text) ?: return null
        return "MLV${match.groupValues[1]}"
    }

    private fun fetchFromPublicApi(itemId: String, originalUrl: String): ImportedMlProduct? {
        val itemReq = Request.Builder()
            .url("https://api.mercadolibre.com/items/$itemId")
            .header("Accept", "application/json")
            .header("User-Agent", "RepuestoTrack-Android/1.0")
            .build()

        val itemJson = client.newCall(itemReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            JSONObject(body)
        }

        val title = itemJson.optString("title", "").trim()
        if (title.isEmpty()) return null

        val currencyId = itemJson.optString("currency_id", "USD")
        val rawPrice = itemJson.optDouble("price", -1.0)
        val salePriceUsd = if (currencyId.equals("USD", true) && rawPrice > 0.0) rawPrice else null
        val currencyNote = if (!currencyId.equals("USD", true) && rawPrice > 0.0) {
            "Publicación original en $currencyId ($rawPrice). Ajusta el precio en USD."
        } else null

        val availableQty = itemJson.optLong("available_quantity", 1L).coerceAtLeast(1L)
        val permalink = itemJson.optString("permalink", "").ifBlank { originalUrl }

        val photos = mutableListOf<String>()
        val picturesArr = itemJson.optJSONArray("pictures") ?: JSONArray()
        for (i in 0 until picturesArr.length()) {
            val pic = picturesArr.optJSONObject(i) ?: continue
            val url = pic.optString("secure_url", "").ifBlank { pic.optString("url", "") }
                .replaceFirst("http://", "https://")
            if (url.isNotBlank() && url !in photos) {
                photos.add(url)
            }
            if (photos.size >= 8) break
        }
        if (photos.isEmpty()) {
            val thumb = itemJson.optString("thumbnail", "").replaceFirst("http://", "https://")
            if (thumb.isNotBlank()) photos.add(thumb)
        }

        var brand = ""
        var partNumber = ""
        var model = ""
        val attrs = itemJson.optJSONArray("attributes") ?: JSONArray()
        for (i in 0 until attrs.length()) {
            val attr = attrs.optJSONObject(i) ?: continue
            val attrId = attr.optString("id", "")
            val valName = attr.optString("value_name", "").trim()
            if (valName.isBlank() || valName.equals("null", true)) continue
            when (attrId) {
                "BRAND" -> brand = valName
                "PART_NUMBER", "OEM" -> if (partNumber.isBlank()) partNumber = valName
                "MODEL" -> model = valName
            }
        }
        val sku = partNumber.ifBlank { itemId }
        val compatibility = listOf(brand, model).filter { it.isNotBlank() }.joinToString(" • ")

        // Fetch plain_text description
        var description = ""
        try {
            val descReq = Request.Builder()
                .url("https://api.mercadolibre.com/items/$itemId/description")
                .header("Accept", "application/json")
                .header("User-Agent", "RepuestoTrack-Android/1.0")
                .build()
            client.newCall(descReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val descJson = JSONObject(resp.body?.string() ?: "{}")
                    description = descJson.optString("plain_text", "").trim()
                }
            }
        } catch (_: Exception) {
            // Description endpoint optional fallback
        }

        return ImportedMlProduct(
            mlItemId = itemId,
            mlUrl = permalink,
            title = title,
            description = description,
            salePriceUsd = salePriceUsd,
            currencyNote = currencyNote,
            sku = sku,
            vehicleCompatibility = compatibility,
            stock = availableQty,
            photoUrls = photos
        )
    }

    private fun fetchHtmlWithFinalUrl(url: String): Pair<String, String>? {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept-Language", "es-VE,es;q=0.9,en;q=0.8")
            .build()

        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val finalUrl = resp.request.url.toString()
            val body = resp.body?.string() ?: return null
            finalUrl to body
        }
    }

    private fun parseFromHtml(itemId: String, resolvedUrl: String, html: String): ImportedMlProduct? {
        var title = ""
        var description = ""
        var salePriceUsd: Double? = null
        var currencyNote: String? = null
        var sku = itemId
        var brand = ""
        val photos = mutableListOf<String>()

        // 1. JSON-LD extraction
        val ldPattern = Pattern.compile(
            "<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>",
            Pattern.DOTALL or Pattern.CASE_INSENSITIVE
        )
        val ldMatcher = ldPattern.matcher(html)
        while (ldMatcher.find()) {
            val rawJson = ldMatcher.group(1)?.trim() ?: continue
            try {
                val obj = JSONObject(rawJson)
                if (obj.optString("@type").equals("Product", true)) {
                    if (title.isBlank()) title = obj.optString("name", "").trim()
                    if (description.isBlank()) description = obj.optString("description", "").trim()
                    val objSku = obj.optString("sku", "").trim()
                    if (objSku.isNotBlank()) sku = objSku
                    val brandObj = obj.optJSONObject("brand")
                    if (brandObj != null) brand = brandObj.optString("name", "").trim()

                    val offers = obj.optJSONObject("offers")
                    if (offers != null) {
                        val currency = offers.optString("priceCurrency", "")
                        val price = offers.optDouble("price", -1.0)
                        if (price > 0.0) {
                            if (currency.equals("USD", true) || currency.isBlank()) {
                                salePriceUsd = price
                            } else {
                                currencyNote = "Precio detectado en $currency ($price). Ajusta en USD."
                            }
                        }
                    }

                    when (val imgVal = obj.opt("image")) {
                        is String -> addPhotoIfValid(photos, imgVal)
                        is JSONArray -> {
                            for (i in 0 until imgVal.length()) {
                                addPhotoIfValid(photos, imgVal.optString(i, ""))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 2. OpenGraph meta tags fallback
        if (title.isBlank()) {
            title = extractMetaContent(html, "og:title")
                .replace(" | MercadoLibre", "", ignoreCase = true)
                .trim()
        }
        if (description.isBlank()) {
            description = extractMetaContent(html, "og:description").trim()
        }
        val ogImg = extractMetaContent(html, "og:image")
        addPhotoIfValid(photos, ogImg)

        // 3. Extract high-res mlstatic image URLs embedded in HTML if few photos found
        if (photos.size < 4) {
            val imgRegex = Regex("https://http2\\.mlstatic\\.com/D_NQ_NP_[^\"'\\\\\\s]+\\.jpg")
            imgRegex.findAll(html).forEach { match ->
                val url = match.value
                if (!url.contains("-T.") && !url.contains("-I.") && photos.size < 8) {
                    addPhotoIfValid(photos, url)
                }
            }
        }

        if (title.isBlank()) return null

        return ImportedMlProduct(
            mlItemId = itemId,
            mlUrl = resolvedUrl,
            title = title,
            description = description,
            salePriceUsd = salePriceUsd,
            currencyNote = currencyNote,
            sku = sku,
            vehicleCompatibility = brand,
            stock = 1L,
            photoUrls = photos.take(8)
        )
    }

    private fun extractMetaContent(html: String, propertyName: String): String {
        val pattern = Pattern.compile(
            "<meta[^>]+(?:property|name)=[\"']${Pattern.quote(propertyName)}[\"'][^>]+content=[\"']([^\"']*)[\"'][^>]*>",
            Pattern.CASE_INSENSITIVE
        )
        val m = pattern.matcher(html)
        if (m.find()) return m.group(1)?.let { decodeHtmlEntities(it) } ?: ""

        val revPattern = Pattern.compile(
            "<meta[^>]+content=[\"']([^\"']*)[\"'][^>]+(?:property|name)=[\"']${Pattern.quote(propertyName)}[\"'][^>]*>",
            Pattern.CASE_INSENSITIVE
        )
        val rm = revPattern.matcher(html)
        return if (rm.find()) rm.group(1)?.let { decodeHtmlEntities(it) } ?: "" else ""
    }

    private fun decodeHtmlEntities(text: String): String =
        text.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")

    private fun addPhotoIfValid(target: MutableList<String>, rawUrl: String) {
        val clean = rawUrl.trim().replaceFirst("http://", "https://")
        if (clean.startsWith("https://") && clean !in target && target.size < 8) {
            target.add(clean)
        }
    }
}
