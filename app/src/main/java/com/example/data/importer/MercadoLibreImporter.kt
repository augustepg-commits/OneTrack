package com.example.data.importer

import com.example.data.model.ImportedMlProduct
import com.example.data.model.MlMarketLookupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class MlBrowserInteractionRequiredException(
    val url: String,
    message: String
) : IllegalStateException(message)

class MercadoLibreImporter {

    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val existing = cookieStore[url.host].orEmpty()
                .filter { prev -> cookies.none { it.name == prev.name } }
            cookieStore[url.host] = existing + cookies
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            return cookieStore[url.host].orEmpty().filter { it.expiresAt >= now }
        }
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun importFromUrl(
        rawInputUrl: String,
        webPageExtractor: (suspend (String) -> MlWebViewOutcome)? = null
    ): Result<ImportedMlProduct> = withContext(Dispatchers.IO) {
        try {
            val normalizedUrl = normalizeUrl(rawInputUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Ingresa un enlace válido de Mercado Libre Venezuela (https://articulo.mercadolibre.com.ve/...)")
                )

            // 1. Resolve redirects (handles meli.la & shortened mercadolibre links) & extract MLV ID
            var resolvedUrl = normalizedUrl
            var mlItemId = extractMlvId(resolvedUrl)

            var htmlCache: String? = null
            if (mlItemId == null || resolvedUrl.contains("meli.la", ignoreCase = true)) {
                val htmlResponse = runCatching { fetchHtmlWithFinalUrl(normalizedUrl) }.getOrNull()
                if (htmlResponse != null) {
                    resolvedUrl = htmlResponse.first
                    htmlCache = htmlResponse.second
                    mlItemId = extractMlvId(resolvedUrl) ?: extractMlvId(htmlCache)

                    // Follow meta refresh or JS redirect inside meli.la HTML if still not on mercadolibre.com.ve
                    if (!resolvedUrl.contains("mercadolibre.com", ignoreCase = true)) {
                        val embeddedTarget = extractRedirectTargetFromHtml(htmlCache)
                        if (embeddedTarget != null) {
                            val secondHop = runCatching { fetchHtmlWithFinalUrl(embeddedTarget) }.getOrNull()
                            if (secondHop != null) {
                                resolvedUrl = secondHop.first
                                htmlCache = secondHop.second
                                mlItemId = extractMlvId(resolvedUrl) ?: extractMlvId(htmlCache) ?: mlItemId
                            } else {
                                resolvedUrl = embeddedTarget
                                mlItemId = extractMlvId(resolvedUrl) ?: mlItemId
                            }
                        }
                    }
                }
            }

            // 2. Try Mercado Libre Public API first (when MLV ID is known)
            if (mlItemId != null) {
                val isCatalogUrl = resolvedUrl.contains("/p/", ignoreCase = true)
                val apiResult = runCatching {
                    if (isCatalogUrl) {
                        fetchCatalogProductFromApi(mlItemId, resolvedUrl) ?: fetchFromPublicApi(mlItemId, resolvedUrl)
                    } else {
                        fetchFromPublicApi(mlItemId, resolvedUrl) ?: fetchCatalogProductFromApi(mlItemId, resolvedUrl)
                    }
                }.getOrNull()
                if (apiResult != null) {
                    return@withContext Result.success(apiResult)
                }

                // 3. Fallback: Parse JSON-LD / Preloaded State / OpenGraph from page HTML
                val html = if (htmlCache != null && resolvedUrl.contains("mercadolibre.com", ignoreCase = true)) {
                    htmlCache
                } else {
                    runCatching { fetchHtmlWithFinalUrl(resolvedUrl)?.second }.getOrNull()
                }
                if (!html.isNullOrBlank()) {
                    val parsedHtml = parseFromHtml(mlItemId, resolvedUrl, html)
                    if (parsedHtml != null) {
                        return@withContext Result.success(parsedHtml)
                    }
                }
            }

            // 4. Chromium WebView automatic extraction (bypasses WAF JS challenges & handles meli.la redirects)
            if (webPageExtractor != null) {
                val webTarget = if (resolvedUrl.contains("mercadolibre.com", ignoreCase = true)) {
                    resolvedUrl
                } else {
                    normalizedUrl
                }
                when (val webOutcome = webPageExtractor(webTarget)) {
                    is MlWebViewOutcome.Success -> return@withContext Result.success(webOutcome.imported)
                    is MlWebViewOutcome.NeedsInteraction -> {
                        return@withContext Result.failure(
                            MlBrowserInteractionRequiredException(
                                url = webOutcome.resolvedUrl.ifBlank { webTarget },
                                message = webOutcome.message
                            )
                        )
                    }
                    is MlWebViewOutcome.Failed -> {
                        // Fall through to descriptive fallback failure below
                    }
                }
            }

            val label = mlItemId ?: "el enlace"
            Result.failure(
                IllegalStateException(
                    "Mercado Libre pidió verificación adicional para $label. Toca \"Abrir navegador interno\" o \"Usar captura de pantalla (IA)\"."
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("No se pudo conectar con Mercado Libre: ${e.localizedMessage ?: "error de red"}")
            )
        }
    }

    internal fun normalizeUrl(raw: String): String? = normalizeUrlStatic(raw)

    internal fun extractMlvId(text: String): String? = extractMlvIdStatic(text)

    internal fun extractTitleSlugFromUrl(rawUrl: String): String = extractTitleSlugFromUrlStatic(rawUrl)

    fun extractAllUrls(rawInput: String): List<String> = extractAllUrlsStatic(rawInput)

    fun extractAllPhotoUrls(rawInput: String): List<String> = extractAllPhotoUrlsStatic(rawInput)

    fun buildFallbackImportedFromUrl(rawUrl: String): ImportedMlProduct =
        buildFallbackImportedFromUrlStatic(rawUrl)

    companion object {
        private val ML_TOKEN_REGEX = Regex(
            "(?:https?://)?(?:[a-zA-Z0-9-]+\\.)*(?:mercadolibre\\.com(?:\\.[a-z]{2,3})?|meli\\.la)/[^\\s,;<>\"'()\\[\\]]+",
            RegexOption.IGNORE_CASE
        )
        private val HTTP_URL_REGEX = Regex("https?://[^\\s,;<>\"'()\\[\\]]+", RegexOption.IGNORE_CASE)

        fun normalizeUrlStatic(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val urlMatch = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(trimmed)?.value ?: trimmed
            val cleanEnd = urlMatch.trimEnd('.', ',', ';', ')', ']', '"', '\'')
            val withScheme = if (cleanEnd.startsWith("http://", true) || cleanEnd.startsWith("https://", true)) {
                cleanEnd.replaceFirst("http://", "https://", ignoreCase = true)
            } else {
                "https://$cleanEnd"
            }
            val lower = withScheme.lowercase(Locale.ROOT)
            if (!lower.contains("mercadolibre") &&
                !lower.contains("meli.la") &&
                !lower.contains("mlv")
            ) {
                return null
            }
            return withScheme
        }

        fun extractMlvIdStatic(text: String): String? {
            val match = Regex("MLV-?(\\d{6,14})", RegexOption.IGNORE_CASE).find(text) ?: return null
            return "MLV${match.groupValues[1]}"
        }

        fun extractTitleSlugFromUrlStatic(rawUrl: String): String {
            val match = Regex("MLV-?\\d{6,14}-([^?#]+?)(?:-_JM)?(?:[?#]|$)", RegexOption.IGNORE_CASE)
                .find(rawUrl) ?: return ""
            return match.groupValues[1]
                .replace('-', ' ')
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { c -> c.titlecase(Locale.ROOT) }
                }
        }

        fun extractAllUrlsStatic(rawInput: String): List<String> {
            if (rawInput.isBlank()) return emptyList()
            val results = LinkedHashSet<String>()
            ML_TOKEN_REGEX.findAll(rawInput).forEach { match ->
                val clean = normalizeUrlStatic(match.value)
                if (clean != null) results.add(clean)
            }
            if (results.isEmpty()) {
                rawInput.split(Regex("[\\s,;\\n\\r]+"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { token ->
                        val clean = normalizeUrlStatic(token)
                        if (clean != null) results.add(clean)
                    }
            }
            return results.toList()
        }

        fun extractAllPhotoUrlsStatic(rawInput: String): List<String> {
            if (rawInput.isBlank()) return emptyList()
            val results = LinkedHashSet<String>()
            HTTP_URL_REGEX.findAll(rawInput).forEach { match ->
                val cleanEnd = match.value
                    .trimEnd('.', ',', ';', ')', ']', '}', '"', '\'')
                    .replaceFirst("http://", "https://", ignoreCase = true)
                val afterScheme = cleanEnd.removePrefix("https://")
                if (afterScheme.contains('.') && cleanEnd.length in 10..2000) {
                    results.add(cleanEnd)
                }
            }
            return results.toList()
        }

        fun buildFallbackImportedFromUrlStatic(rawUrl: String): ImportedMlProduct {
            val cleanUrl = normalizeUrlStatic(rawUrl) ?: rawUrl.trim()
            val slugTitle = extractTitleSlugFromUrlStatic(cleanUrl)
            val mlvId = extractMlvIdStatic(cleanUrl)
            return ImportedMlProduct(
                mlItemId = mlvId.orEmpty(),
                mlUrl = cleanUrl,
                title = slugTitle,
                description = "",
                salePriceUsd = null,
                currencyNote = "Completa el precio en USD y fotos.",
                sku = mlvId.orEmpty(),
                vehicleCompatibility = "",
                stock = 1L,
                photoUrls = emptyList()
            )
        }
    }

    private fun extractRedirectTargetFromHtml(html: String): String? {
        val mlUrlRegex = Regex(
            "https://(?:articulo|www|producto)\\.mercadolibre\\.com\\.ve/[^\"'<>\\s]+",
            RegexOption.IGNORE_CASE
        )
        return mlUrlRegex.find(html)?.value?.let { decodeHtmlEntities(it) }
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

    private fun fetchCatalogProductFromApi(catalogId: String, originalUrl: String): ImportedMlProduct? {
        val req = Request.Builder()
            .url("https://api.mercadolibre.com/products/$catalogId")
            .header("Accept", "application/json")
            .header("User-Agent", "RepuestoTrack-Android/1.0")
            .build()

        val json = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            JSONObject(body)
        }

        val title = json.optString("name", "").trim()
        if (title.isEmpty()) return null

        val photos = mutableListOf<String>()
        val pics = json.optJSONArray("pictures") ?: JSONArray()
        for (i in 0 until pics.length()) {
            val pic = pics.optJSONObject(i) ?: continue
            val url = pic.optString("url", "").replaceFirst("http://", "https://")
            if (url.isNotBlank() && url !in photos) photos.add(url)
        }

        val buyBox = json.optJSONObject("buy_box_winner")
        val rawPrice = buyBox?.optDouble("price", -1.0) ?: -1.0
        val currency = buyBox?.optString("currency_id", "USD") ?: "USD"
        val salePriceUsd = if (currency.equals("USD", true) && rawPrice > 0.0) rawPrice else null
        val currencyNote = if (!currency.equals("USD", true) && rawPrice > 0.0) {
            "Precio de catálogo detectado en $currency ($rawPrice). Ajusta en USD."
        } else null

        val shortDesc = json.optJSONObject("short_description")?.optString("content", "")?.trim().orEmpty()
        var brand = ""
        var partNumber = ""
        val attrs = json.optJSONArray("attributes") ?: JSONArray()
        for (i in 0 until attrs.length()) {
            val attr = attrs.optJSONObject(i) ?: continue
            val valName = attr.optString("value_name", "").trim()
            if (valName.isBlank()) continue
            when (attr.optString("id", "")) {
                "BRAND" -> brand = valName
                "PART_NUMBER", "OEM" -> if (partNumber.isBlank()) partNumber = valName
            }
        }

        return ImportedMlProduct(
            mlItemId = catalogId,
            mlUrl = json.optString("permalink", "").ifBlank { originalUrl },
            title = title,
            description = shortDesc,
            salePriceUsd = salePriceUsd,
            currencyNote = currencyNote,
            sku = partNumber.ifBlank { catalogId },
            vehicleCompatibility = brand,
            stock = 1L,
            photoUrls = photos
        )
    }

    private fun fetchHtmlWithFinalUrl(url: String): Pair<String, String>? {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
            .header("Accept-Language", "es-VE,es-419;q=0.9,es;q=0.8,en;q=0.7")
            .header("Referer", "https://www.mercadolibre.com.ve/")
            .header("Upgrade-Insecure-Requests", "1")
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

        // 1. JSON-LD extraction (supports root object, @graph, or JSONArray)
        val ldPattern = Pattern.compile(
            "<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>",
            Pattern.DOTALL or Pattern.CASE_INSENSITIVE
        )
        val ldMatcher = ldPattern.matcher(html)
        while (ldMatcher.find()) {
            val rawJson = ldMatcher.group(1)?.trim() ?: continue
            try {
                val candidates = mutableListOf<JSONObject>()
                if (rawJson.startsWith("[")) {
                    val arr = JSONArray(rawJson)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { candidates.add(it) }
                    }
                } else {
                    val root = JSONObject(rawJson)
                    val graph = root.optJSONArray("@graph")
                    if (graph != null) {
                        for (i in 0 until graph.length()) {
                            graph.optJSONObject(i)?.let { candidates.add(it) }
                        }
                    } else {
                        candidates.add(root)
                    }
                }
                for (obj in candidates) {
                    if (obj.optString("@type").equals("Product", true)) {
                        if (title.isBlank()) title = obj.optString("name", "").trim()
                        if (description.isBlank()) description = obj.optString("description", "").trim()
                        val objSku = obj.optString("sku", "").trim()
                        if (objSku.isNotBlank()) sku = objSku
                        val brandObj = obj.optJSONObject("brand")
                        if (brandObj != null) brand = brandObj.optString("name", "").trim()

                        val offers = obj.optJSONObject("offers") ?: obj.optJSONArray("offers")?.optJSONObject(0)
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

        // 3. Extract price from embedded JSON / Preloaded State if offers missing
        if (salePriceUsd == null) {
            val usdMatch = Regex(
                "\"price\"\\s*:\\s*\\{\"amount\"\\s*:\\s*(\\d+(?:\\.\\d+)?)[^}]*\"currency_id\"\\s*:\\s*\"USD\"",
                RegexOption.IGNORE_CASE
            ).find(html) ?: Regex(
                "\"currency_id\"\\s*:\\s*\"USD\"[^}]*\"price\"\\s*:\\s*(\\d+(?:\\.\\d+)?)",
                RegexOption.IGNORE_CASE
            ).find(html)
            salePriceUsd = usdMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0.0 }
        }

        // 4. Extract high-res mlstatic image URLs embedded in HTML if few photos found
        if (photos.size < 4) {
            val imgRegex = Regex("https://http2\\.mlstatic\\.com/D_NQ_NP_[^\"'\\\\\\s]+\\.(?:jpg|jpeg|webp)")
            imgRegex.findAll(html).forEach { match ->
                val url = upgradeMlThumbnailUrl(match.value)
                if (!url.contains("-T.") && !url.contains("-I.")) {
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
            photoUrls = photos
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
        if (clean.startsWith("https://") && clean !in target) {
            target.add(clean)
        }
    }

    suspend fun searchReferenceData(
        sku: String,
        queries: List<String>
    ): MlMarketLookupResult = withContext(Dispatchers.IO) {
        val candidateQueries = buildList {
            if (sku.isNotBlank()) add(sku.trim())
            queries.forEach { q ->
                val clean = q.trim()
                if (clean.isNotBlank() && clean !in this) add(clean)
            }
        }.take(2)

        if (candidateQueries.isEmpty()) return@withContext MlMarketLookupResult()

        val photos = mutableListOf<String>()
        val usdPrices = mutableListOf<Double>()

        for (query in candidateQueries) {
            if (photos.size >= 6) break
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val req = Request.Builder()
                    .url("https://api.mercadolibre.com/sites/MLV/search?q=$encoded&limit=8")
                    .header("Accept", "application/json")
                    .header("User-Agent", "RepuestoTrack-Android/1.0")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: return@use
                        val root = JSONObject(body)
                        val results = root.optJSONArray("results") ?: JSONArray()
                        for (i in 0 until results.length()) {
                            val item = results.optJSONObject(i) ?: continue
                            val currency = item.optString("currency_id", "")
                            val price = item.optDouble("price", -1.0)
                            if (currency.equals("USD", true) && price > 0.0) {
                                usdPrices.add(price)
                            }
                            val rawThumb = item.optString("thumbnail", "")
                                .replaceFirst("http://", "https://")
                            val highRes = upgradeMlThumbnailUrl(rawThumb)
                            if (highRes.isNotBlank() && highRes !in photos && photos.size < 6) {
                                photos.add(highRes)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Best-effort lookup; fallback below
            }

            if (photos.isEmpty()) {
                try {
                    val slug = query.lowercase(Locale.ROOT)
                        .replace(Regex("[^a-z0-9]+"), "-")
                        .trim('-')
                    if (slug.isNotBlank()) {
                        val html = fetchHtmlWithFinalUrl("https://listado.mercadolibre.com.ve/$slug")?.second
                        if (!html.isNullOrBlank()) {
                            val imgRegex = Regex("https://http2\\.mlstatic\\.com/D_NQ_NP_[^\"'\\\\\\s]+\\.(?:jpg|webp)")
                            imgRegex.findAll(html).forEach { match ->
                                val url = upgradeMlThumbnailUrl(match.value)
                                if (!url.contains("-T.") && url !in photos && photos.size < 6) {
                                    photos.add(url)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Best-effort HTML fallback
                }
            }
        }

        val sortedPrices = usdPrices.sorted()
        val medianPrice = if (sortedPrices.isNotEmpty()) {
            sortedPrices[sortedPrices.size / 2]
        } else null
        val priceNote = if (sortedPrices.isNotEmpty()) {
            val minP = String.format(Locale.US, "$%.2f", sortedPrices.first())
            val maxP = String.format(Locale.US, "$%.2f", sortedPrices.last())
            if (sortedPrices.size == 1) {
                "Referencia actual en Mercado Libre VE: $minP USD (1 publicación)"
            } else {
                "Referencia actual en Mercado Libre VE: $minP - $maxP USD (${sortedPrices.size} publicaciones)"
            }
        } else null

        MlMarketLookupResult(
            photoUrls = photos,
            priceReferenceNote = priceNote,
            medianUsdPrice = medianPrice
        )
    }

    private fun upgradeMlThumbnailUrl(raw: String): String {
        val clean = raw.trim().replaceFirst("http://", "https://")
        if (!clean.startsWith("https://")) return ""
        return clean
            .replace(Regex("-I\\.(jpg|jpeg|webp)$", RegexOption.IGNORE_CASE), "-O.$1")
            .replace(Regex("-V\\.(jpg|jpeg|webp)$", RegexOption.IGNORE_CASE), "-O.$1")
    }
}
