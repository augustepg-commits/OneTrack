package com.example.data.currency

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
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
    val sourceLabel: String = "",
    val isManual: Boolean = false,
    val savedAtMillis: Long = 0L
)

data class ExchangeRatesSnapshot(
    val euroRate: ExchangeRateQuote? = null,
    val usdtRate: ExchangeRateQuote? = null,
    val fetchedAtMillis: Long = 0L,
    val errorMessage: String? = null,
    val isFromOfflineCache: Boolean = false
) {
    fun quoteFor(type: BsExchangeRateType): ExchangeRateQuote? = when (type) {
        BsExchangeRateType.EURO_OFICIAL -> euroRate
        BsExchangeRateType.USDT_P2P -> usdtRate
    }

    val hasAnyRate: Boolean
        get() = euroRate != null || usdtRate != null
}

/**
 * Fetches and caches live Venezuela exchange rates for Bolívares payments:
 * - Euro oficial: https://ve.dolarapi.com/v1/euros/oficial/ultimo (public, no key required)
 * - USDT P2P: https://criptoya.com/api/binancep2p/USDT/VES/1 (public Binance P2P average, no key),
 *   with automatic fallback to https://ve.dolarapi.com/v1/dolares/paralelo.
 *
 * Persists the last known quotes and any user-entered manual override to SharedPreferences so
 * Bolívares totals remain usable even without internet connectivity.
 */
object VenezuelaExchangeRateService {

    const val EURO_OFICIAL_URL = "https://ve.dolarapi.com/v1/euros/oficial/ultimo"
    const val USDT_BINANCE_P2P_URL = "https://criptoya.com/api/binancep2p/USDT/VES/1"
    const val DOLAR_PARALELO_FALLBACK_URL = "https://ve.dolarapi.com/v1/dolares/paralelo"

    private const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes
    private const val PREFS_NAME = "onestock_exchange_rates_prefs"

    private const val KEY_FETCHED_AT = "fetched_at_ms"
    private const val KEY_EUR_RATE = "eur_rate"
    private const val KEY_EUR_ISO = "eur_iso"
    private const val KEY_EUR_SOURCE = "eur_source"
    private const val KEY_EUR_MANUAL = "eur_manual"
    private const val KEY_EUR_SAVED_AT = "eur_saved_at_ms"

    private const val KEY_USDT_RATE = "usdt_rate"
    private const val KEY_USDT_ISO = "usdt_iso"
    private const val KEY_USDT_SOURCE = "usdt_source"
    private const val KEY_USDT_MANUAL = "usdt_manual"
    private const val KEY_USDT_SAVED_AT = "usdt_saved_at_ms"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var cachedSnapshot: ExchangeRatesSnapshot? = null

    private val _ratesFlow = MutableStateFlow<ExchangeRatesSnapshot?>(null)
    val ratesFlow: StateFlow<ExchangeRatesSnapshot?> = _ratesFlow.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            val restored = loadFromPrefs(sp)
            if (restored != null) {
                cachedSnapshot = restored
                _ratesFlow.value = restored
            }
        }
    }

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

    fun setManualRate(type: BsExchangeRateType, rateBsPerUnit: Double): ExchangeRatesSnapshot? {
        if (rateBsPerUnit.isNaN() || rateBsPerUnit.isInfinite() || rateBsPerUnit <= 0.0) return cachedSnapshot
        val now = System.currentTimeMillis()
        val current = cachedSnapshot ?: ExchangeRatesSnapshot()
        val manualQuote = ExchangeRateQuote(
            type = type,
            rateBsPerUnit = rateBsPerUnit,
            updatedAtIso = null,
            sourceLabel = "Tasa manual",
            isManual = true,
            savedAtMillis = now
        )
        val updated = when (type) {
            BsExchangeRateType.EURO_OFICIAL -> current.copy(euroRate = manualQuote, errorMessage = null)
            BsExchangeRateType.USDT_P2P -> current.copy(usdtRate = manualQuote, errorMessage = null)
        }
        updateSnapshot(updated)
        return updated
    }

    suspend fun clearManualRateAndRefresh(type: BsExchangeRateType): ExchangeRatesSnapshot {
        val current = cachedSnapshot ?: ExchangeRatesSnapshot()
        val cleared = when (type) {
            BsExchangeRateType.EURO_OFICIAL -> current.copy(euroRate = null)
            BsExchangeRateType.USDT_P2P -> current.copy(usdtRate = null)
        }
        updateSnapshot(cleared)
        return fetchRates(forceRefresh = true)
    }

    suspend fun fetchRates(forceRefresh: Boolean = false): ExchangeRatesSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedSnapshot
        if (
            !forceRefresh &&
            cached != null &&
            cached.hasAnyRate &&
            !cached.isFromOfflineCache &&
            (now - cached.fetchedAtMillis) < CACHE_TTL_MS
        ) {
            return@withContext cached
        }

        val keepEuroManual = cached?.euroRate?.takeIf { it.isManual }
        val keepUsdtManual = cached?.usdtRate?.takeIf { it.isManual }

        val (euroFetched, usdtFetched) = coroutineScope {
            val euroDeferred = async {
                if (keepEuroManual != null && !forceRefresh) null else fetchEuroOficial(now)
            }
            val usdtDeferred = async {
                if (keepUsdtManual != null && !forceRefresh) null else fetchUsdtVenezuela(now)
            }
            euroDeferred.await() to usdtDeferred.await()
        }

        val finalEuro = when {
            forceRefresh -> euroFetched ?: cached?.euroRate
            keepEuroManual != null -> keepEuroManual
            else -> euroFetched ?: cached?.euroRate
        }
        val finalUsdt = when {
            forceRefresh -> usdtFetched ?: cached?.usdtRate
            keepUsdtManual != null -> keepUsdtManual
            else -> usdtFetched ?: cached?.usdtRate
        }

        val fetchedAnyLive = euroFetched != null || usdtFetched != null
        val offlineFallback = !fetchedAnyLive && (finalEuro != null || finalUsdt != null)
        val error = if (finalEuro == null && finalUsdt == null) {
            "Sin conexión. Puedes ingresar una tasa manual."
        } else if (offlineFallback) {
            "Sin conexión. Usando última tasa guardada."
        } else {
            null
        }

        val snapshot = ExchangeRatesSnapshot(
            euroRate = finalEuro,
            usdtRate = finalUsdt,
            fetchedAtMillis = if (fetchedAnyLive) now else (cached?.fetchedAtMillis ?: 0L),
            errorMessage = error,
            isFromOfflineCache = offlineFallback
        )
        if (snapshot.hasAnyRate) {
            updateSnapshot(snapshot)
        } else {
            _ratesFlow.value = snapshot
        }
        snapshot
    }

    private fun updateSnapshot(snapshot: ExchangeRatesSnapshot) {
        cachedSnapshot = snapshot
        _ratesFlow.value = snapshot
        prefs?.let { saveToPrefs(it, snapshot) }
    }

    private fun saveToPrefs(sp: SharedPreferences, snapshot: ExchangeRatesSnapshot) {
        sp.edit().apply {
            putLong(KEY_FETCHED_AT, snapshot.fetchedAtMillis)
            writeQuote(this, snapshot.euroRate, KEY_EUR_RATE, KEY_EUR_ISO, KEY_EUR_SOURCE, KEY_EUR_MANUAL, KEY_EUR_SAVED_AT)
            writeQuote(this, snapshot.usdtRate, KEY_USDT_RATE, KEY_USDT_ISO, KEY_USDT_SOURCE, KEY_USDT_MANUAL, KEY_USDT_SAVED_AT)
        }.apply()
    }

    private fun writeQuote(
        editor: SharedPreferences.Editor,
        quote: ExchangeRateQuote?,
        rateKey: String,
        isoKey: String,
        sourceKey: String,
        manualKey: String,
        savedAtKey: String
    ) {
        if (quote == null) {
            editor.remove(rateKey)
            editor.remove(isoKey)
            editor.remove(sourceKey)
            editor.remove(manualKey)
            editor.remove(savedAtKey)
        } else {
            editor.putString(rateKey, quote.rateBsPerUnit.toString())
            editor.putString(isoKey, quote.updatedAtIso)
            editor.putString(sourceKey, quote.sourceLabel)
            editor.putBoolean(manualKey, quote.isManual)
            editor.putLong(savedAtKey, quote.savedAtMillis)
        }
    }

    private fun loadFromPrefs(sp: SharedPreferences): ExchangeRatesSnapshot? {
        val fetchedAt = sp.getLong(KEY_FETCHED_AT, 0L)
        val euro = readQuote(
            sp, BsExchangeRateType.EURO_OFICIAL,
            KEY_EUR_RATE, KEY_EUR_ISO, KEY_EUR_SOURCE, KEY_EUR_MANUAL, KEY_EUR_SAVED_AT
        )
        val usdt = readQuote(
            sp, BsExchangeRateType.USDT_P2P,
            KEY_USDT_RATE, KEY_USDT_ISO, KEY_USDT_SOURCE, KEY_USDT_MANUAL, KEY_USDT_SAVED_AT
        )
        if (euro == null && usdt == null) return null
        return ExchangeRatesSnapshot(
            euroRate = euro,
            usdtRate = usdt,
            fetchedAtMillis = fetchedAt,
            errorMessage = null,
            isFromOfflineCache = true
        )
    }

    private fun readQuote(
        sp: SharedPreferences,
        type: BsExchangeRateType,
        rateKey: String,
        isoKey: String,
        sourceKey: String,
        manualKey: String,
        savedAtKey: String
    ): ExchangeRateQuote? {
        val rate = sp.getString(rateKey, null)?.toDoubleOrNull()
            ?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
            ?: return null
        return ExchangeRateQuote(
            type = type,
            rateBsPerUnit = rate,
            updatedAtIso = sp.getString(isoKey, null)?.takeIf { it.isNotBlank() },
            sourceLabel = sp.getString(sourceKey, null).orEmpty(),
            isManual = sp.getBoolean(manualKey, false),
            savedAtMillis = sp.getLong(savedAtKey, 0L)
        )
    }

    private fun fetchEuroOficial(now: Long): ExchangeRateQuote? {
        val body = httpGet(EURO_OFICIAL_URL) ?: return null
        return parseEuroJson(body)?.copy(savedAtMillis = now)
    }

    private fun fetchUsdtVenezuela(now: Long): ExchangeRateQuote? {
        val criptoYaBody = httpGet(USDT_BINANCE_P2P_URL)
        val primary = criptoYaBody?.let { parseCriptoYaUsdtJson(it)?.copy(savedAtMillis = now) }
        if (primary != null) return primary

        val fallbackBody = httpGet(DOLAR_PARALELO_FALLBACK_URL) ?: return null
        return parseDolarApiParaleloJson(fallbackBody)?.copy(savedAtMillis = now)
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

    fun parseEuroJson(rawJson: String): ExchangeRateQuote? {
        val obj = SimpleJsonObjectParser.parseObject(rawJson) ?: return null
        val rate = obj.getPositiveDouble("promedio") ?: return null
        return ExchangeRateQuote(
            type = BsExchangeRateType.EURO_OFICIAL,
            rateBsPerUnit = rate,
            updatedAtIso = obj.getNonBlankString("fechaActualizacion"),
            sourceLabel = "DolarApi · Euro oficial"
        )
    }

    fun parseCriptoYaUsdtJson(rawJson: String): ExchangeRateQuote? {
        val obj = SimpleJsonObjectParser.parseObject(rawJson) ?: return null
        val ask = obj.getPositiveDouble("totalAsk") ?: obj.getPositiveDouble("ask")
        val bid = obj.getPositiveDouble("totalBid") ?: obj.getPositiveDouble("bid")
        val rate = when {
            ask != null && bid != null -> (ask + bid) / 2.0
            ask != null -> ask
            bid != null -> bid
            else -> return null
        }
        val ts = obj.getLong("time") ?: 0L
        return ExchangeRateQuote(
            type = BsExchangeRateType.USDT_P2P,
            rateBsPerUnit = rate,
            updatedAtIso = if (ts > 0L) ts.toString() else null,
            sourceLabel = "Binance P2P · USDT/VES"
        )
    }

    fun parseDolarApiParaleloJson(rawJson: String): ExchangeRateQuote? {
        val obj = SimpleJsonObjectParser.parseObject(rawJson) ?: return null
        val rate = obj.getPositiveDouble("promedio") ?: return null
        return ExchangeRateQuote(
            type = BsExchangeRateType.USDT_P2P,
            rateBsPerUnit = rate,
            updatedAtIso = obj.getNonBlankString("fechaActualizacion"),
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

    fun formatSavedTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun parseRateInput(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = if (trimmed.contains(',') && trimmed.contains('.')) {
            // If comma comes after dot, treat dot as thousands separator (e.g. 1.080,50)
            if (trimmed.lastIndexOf(',') > trimmed.lastIndexOf('.')) {
                trimmed.replace(".", "").replace(',', '.')
            } else {
                trimmed.replace(",", "")
            }
        } else {
            trimmed.replace(',', '.')
        }
        return normalized.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
    }
}

/**
 * Pure-Kotlin JSON parser for API objects so parsing works identically on Android runtime
 * and plain JVM unit tests (avoiding Android stub org.json errors and brittle regex matching).
 */
private class SimpleJsonObjectParser(private val src: String) {
    private var idx = 0

    companion object {
        fun parseObject(raw: String): Map<String, Any?>? = runCatching {
            val parser = SimpleJsonObjectParser(raw)
            parser.skipWhitespace()
            val result = parser.readObject() ?: return@runCatching null
            parser.skipWhitespace()
            if (parser.idx != parser.src.length) null else result
        }.getOrNull()
    }

    private fun skipWhitespace() {
        while (idx < src.length && src[idx].isWhitespace()) idx++
    }

    private fun readObject(): Map<String, Any?>? {
        if (idx >= src.length || src[idx] != '{') return null
        idx++
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (idx < src.length && src[idx] == '}') {
            idx++
            return map
        }
        while (idx < src.length) {
            skipWhitespace()
            val key = readString() ?: return null
            skipWhitespace()
            if (idx >= src.length || src[idx] != ':') return null
            idx++
            skipWhitespace()
            val value = readValue()
            map[key] = value
            skipWhitespace()
            if (idx >= src.length) return null
            when (src[idx]) {
                ',' -> idx++
                '}' -> {
                    idx++
                    return map
                }
                else -> return null
            }
        }
        return null
    }

    private fun readArray(): List<Any?> {
        idx++ // skip '['
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (idx < src.length && src[idx] == ']') {
            idx++
            return list
        }
        while (idx < src.length) {
            skipWhitespace()
            list.add(readValue())
            skipWhitespace()
            if (idx >= src.length) throw IllegalStateException("Unterminated array")
            when (src[idx]) {
                ',' -> idx++
                ']' -> {
                    idx++
                    return list
                }
                else -> throw IllegalStateException("Invalid array separator")
            }
        }
        throw IllegalStateException("Unterminated array")
    }

    private fun readValue(): Any? {
        if (idx >= src.length) throw IllegalStateException("Unexpected EOF")
        return when (src[idx]) {
            '"' -> readString() ?: throw IllegalStateException("Invalid string")
            '{' -> readObject() ?: throw IllegalStateException("Invalid object")
            '[' -> readArray()
            't' -> consumeLiteral("true", true)
            'f' -> consumeLiteral("false", false)
            'n' -> consumeLiteral("null", null)
            '-', in '0'..'9' -> readNumber()
            else -> throw IllegalStateException("Unexpected token")
        }
    }

    private fun consumeLiteral(literal: String, value: Any?): Any? {
        if (src.startsWith(literal, idx)) {
            idx += literal.length
            return value
        }
        throw IllegalStateException("Invalid literal")
    }

    private fun readString(): String? {
        if (idx >= src.length || src[idx] != '"') return null
        idx++
        val sb = StringBuilder()
        while (idx < src.length) {
            val ch = src[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) return null
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 > src.length) return null
                            val hex = src.substring(idx, idx + 4)
                            sb.append(hex.toInt(16).toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        return null
    }

    private fun readNumber(): Double {
        val start = idx
        if (src[idx] == '-') idx++
        while (idx < src.length && src[idx].isDigit()) idx++
        if (idx < src.length && src[idx] == '.') {
            idx++
            while (idx < src.length && src[idx].isDigit()) idx++
        }
        if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
            idx++
            if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
            while (idx < src.length && src[idx].isDigit()) idx++
        }
        return src.substring(start, idx).toDouble()
    }
}

private fun Map<String, Any?>.getPositiveDouble(key: String): Double? {
    val raw = this[key] as? Number ?: return null
    val d = raw.toDouble()
    return d.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
}

private fun Map<String, Any?>.getLong(key: String): Long? {
    val raw = this[key] as? Number ?: return null
    return raw.toLong()
}

private fun Map<String, Any?>.getNonBlankString(key: String): String? {
    val s = this[key] as? String ?: return null
    return s.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
}
