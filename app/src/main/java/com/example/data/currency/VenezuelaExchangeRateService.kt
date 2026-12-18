package com.example.data.currency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class BsExchangeRateType(
    val code: String,
    val label: String,
    val shortLabel: String
) {
    EURO_OFICIAL("EUR", "Euro oficial", "Euro"),
    USDT_P2P("USDT", "USDT P2P", "USDT")
}

data class ExchangeRateQuote(
    val type: BsExchangeRateType,
    val rateBsPerUnit: Double,
    val updatedAtIso: String? = null,
    val sourceLabel: String = ""
)

data class ExchangeRatesSnapshot(
    val euroRate: ExchangeRateQuote? = null,
    val usdtRate: ExchangeRateQuote? = null,
    val fetchedAtMillis: Long = 0L,
    val errorMessage: String? = null
) {
    fun quoteFor(type: BsExchangeRateType): ExchangeRateQuote? = when (type) {
        BsExchangeRateType.EURO_OFICIAL -> euroRate
        BsExchangeRateType.USDT_P2P -> usdtRate
    }

    val hasAnyRate: Boolean
        get() = euroRate != null || usdtRate != null
}

/**
 * Fetches live Venezuela exchange rates for Bolívares payments:
 * - Euro oficial: https://ve.dolarapi.com/v1/euros/oficial/ultimo (public, no key required)
 * - USDT P2P: https://criptoya.com/api/binancep2p/USDT/VES/1 (public Binance P2P average, no key),
 *   with automatic fallback to https://ve.dolarapi.com/v1/dolares/paralelo.
 *
 * Note: https://cotizave.com/api-p2p-venezuela is a web info page whose REST API requires a
 * personal X-API-Key, so public zero-key feeds are used directly for instant mobile quotes.
 */
object VenezuelaExchangeRateService {

    const val EURO_OFICIAL_URL = "https://ve.dolarapi.com/v1/euros/oficial/ultimo"
    const val USDT_BINANCE_P2P_URL = "https://criptoya.com/api/binancep2p/USDT/VES/1"
    const val DOLAR_PARALELO_FALLBACK_URL = "https://ve.dolarapi.com/v1/dolares/paralelo"

    private const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedSnapshot: ExchangeRatesSnapshot? = null

    fun isBolivaresPaymentMethod(method: String?): Boolean {
        val clean = method?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isEmpty()) return false
        return clean.contains("móvil") ||
            clean.contains("movil") ||
            clean.contains("transferencia") ||
            clean.contains("bancaria") ||
            clean.contains("banco")
    }

    fun getCached(): ExchangeRatesSnapshot? = cachedSnapshot

    suspend fun fetchRates(forceRefresh: Boolean = false): ExchangeRatesSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedSnapshot
        if (!forceRefresh && cached != null && cached.hasAnyRate && (now - cached.fetchedAtMillis) < CACHE_TTL_MS) {
            return@withContext cached
        }

        val (euro, usdt) = coroutineScope {
            val euroDeferred = async { fetchEuroOficial() }
            val usdtDeferred = async { fetchUsdtVenezuela() }
            euroDeferred.await() to usdtDeferred.await()
        }

        val error = if (euro == null && usdt == null) {
            "No se pudieron consultar las tasas. Revisa tu conexión."
        } else {
            null
        }

        val snapshot = ExchangeRatesSnapshot(
            euroRate = euro ?: cached?.euroRate,
            usdtRate = usdt ?: cached?.usdtRate,
            fetchedAtMillis = if (euro != null || usdt != null) now else (cached?.fetchedAtMillis ?: 0L),
            errorMessage = error
        )
        if (snapshot.hasAnyRate) {
            cachedSnapshot = snapshot
        }
        snapshot
    }

    private fun fetchEuroOficial(): ExchangeRateQuote? {
        val body = httpGet(EURO_OFICIAL_URL) ?: return null
        return parseEuroJson(body)
    }

    private fun fetchUsdtVenezuela(): ExchangeRateQuote? {
        val criptoYaBody = httpGet(USDT_BINANCE_P2P_URL)
        val primary = criptoYaBody?.let { parseCriptoYaUsdtJson(it) }
        if (primary != null) return primary

        val fallbackBody = httpGet(DOLAR_PARALELO_FALLBACK_URL) ?: return null
        return parseDolarApiParaleloJson(fallbackBody)
    }

    private fun httpGet(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "OneStock-Android/1.1")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun isFlatJsonObject(rawJson: String): Boolean {
        val trimmed = rawJson.trim()
        return trimmed.startsWith("{") && trimmed.endsWith("}")
    }

    private fun extractJsonDouble(rawJson: String, key: String): Double? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)""")
        return regex.find(rawJson)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractJsonString(rawJson: String, key: String): String? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"([^"]*)"""")
        return regex.find(rawJson)?.groupValues?.get(1)?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun extractJsonLong(rawJson: String, key: String): Long? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+)""")
        return regex.find(rawJson)?.groupValues?.get(1)?.toLongOrNull()
    }

    fun parseEuroJson(rawJson: String): ExchangeRateQuote? {
        if (!isFlatJsonObject(rawJson)) return null
        val rate = extractJsonDouble(rawJson, "promedio") ?: return null
        if (rate.isNaN() || rate <= 0.0) return null
        return ExchangeRateQuote(
            type = BsExchangeRateType.EURO_OFICIAL,
            rateBsPerUnit = rate,
            updatedAtIso = extractJsonString(rawJson, "fechaActualizacion"),
            sourceLabel = "DolarApi · Euro oficial"
        )
    }

    fun parseCriptoYaUsdtJson(rawJson: String): ExchangeRateQuote? {
        if (!isFlatJsonObject(rawJson)) return null
        val ask = extractJsonDouble(rawJson, "totalAsk") ?: extractJsonDouble(rawJson, "ask")
        val bid = extractJsonDouble(rawJson, "totalBid") ?: extractJsonDouble(rawJson, "bid")
        val rate = when {
            ask != null && ask > 0.0 && bid != null && bid > 0.0 -> (ask + bid) / 2.0
            ask != null && ask > 0.0 -> ask
            bid != null && bid > 0.0 -> bid
            else -> return null
        }
        val ts = extractJsonLong(rawJson, "time") ?: 0L
        return ExchangeRateQuote(
            type = BsExchangeRateType.USDT_P2P,
            rateBsPerUnit = rate,
            updatedAtIso = if (ts > 0L) ts.toString() else null,
            sourceLabel = "Binance P2P · USDT/VES"
        )
    }

    fun parseDolarApiParaleloJson(rawJson: String): ExchangeRateQuote? {
        if (!isFlatJsonObject(rawJson)) return null
        val rate = extractJsonDouble(rawJson, "promedio") ?: return null
        if (rate.isNaN() || rate <= 0.0) return null
        return ExchangeRateQuote(
            type = BsExchangeRateType.USDT_P2P,
            rateBsPerUnit = rate,
            updatedAtIso = extractJsonString(rawJson, "fechaActualizacion"),
            sourceLabel = "DolarApi · Paralelo"
        )
    }

    fun formatBs(amountBs: Double): String {
        val safe = if (amountBs.isNaN() || amountBs.isInfinite()) 0.0 else amountBs.coerceAtLeast(0.0)
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = DecimalFormat("#,##0.00", symbols)
        return "Bs. ${df.format(safe)}"
    }

    fun formatRate(rateBsPerUnit: Double): String = formatBs(rateBsPerUnit)
}
