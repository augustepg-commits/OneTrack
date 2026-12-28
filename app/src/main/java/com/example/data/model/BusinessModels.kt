package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

val SHIPPING_CARRIERS = listOf(
    "MRW",
    "Zoom",
    "Tealca",
    "Domesa",
    "Entrega personal"
)

val PAYMENT_METHODS = listOf(
    "Pago Móvil",
    "Transferencia",
    "Binance",
    "Efectivo",
    "Otro"
)

val EXPENSE_CATEGORIES = listOf(
    "Envío",
    "Embalaje",
    "Alquiler",
    "Comisión",
    "Otro"
)

@Immutable
@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    val userId: String = "",
    val companyName: String = DEFAULT_COMPANY_NAME,
    val taxId: String = DEFAULT_TAX_ID,
    val phone: String = DEFAULT_PHONE,
    val email: String = DEFAULT_EMAIL,
    val socialHandle: String = DEFAULT_SOCIAL_HANDLE,
    val city: String = DEFAULT_CITY,
    val defaultQuotationNote: String = DEFAULT_QUOTATION_NOTE,
    val defaultDeliveryNote: String = DEFAULT_DELIVERY_NOTE,
    val logoBase64: String? = null,
    val mlCommissionPercent: Double = DEFAULT_ML_COMMISSION_PERCENT,
    val pagoMovilInfo: String = DEFAULT_PAGO_MOVIL,
    val bankAccountInfo: String = DEFAULT_BANK_ACCOUNT,
    val binanceInfo: String = DEFAULT_BINANCE,
    val savedMapsUrl: String = DEFAULT_SAVED_MAPS_URL,
    val savedLocationLabel: String = DEFAULT_SAVED_LOCATION_LABEL,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val mlCommissionRate: Double
        get() = (mlCommissionPercent / 100.0).coerceIn(0.0, 1.0)

    @get:Exclude
    val displayCompanyName: String
        get() = companyName.trim().ifBlank { DEFAULT_COMPANY_NAME }

    @get:Exclude
    val displayCity: String
        get() = city.trim().ifBlank { DEFAULT_CITY }

    @get:Exclude
    val hasAnyPaymentInfo: Boolean
        get() = pagoMovilInfo.isNotBlank() || bankAccountInfo.isNotBlank() || binanceInfo.isNotBlank()

    /**
     * Formats configured payment instructions for customer-facing messages.
     * If [preferredMethod] matches one of the configured accounts, that account is returned first;
     * otherwise all configured accounts are included.
     */
    fun formatPaymentInfoForMessage(preferredMethod: String? = null): String {
        val pm = pagoMovilInfo.trim()
        val bank = bankAccountInfo.trim()
        val bin = binanceInfo.trim()
        if (pm.isEmpty() && bank.isEmpty() && bin.isEmpty()) return ""

        val methodKey = preferredMethod?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val matched = when {
            (methodKey.contains("móvil") || methodKey.contains("movil")) && pm.isNotEmpty() ->
                listOf("• Pago Móvil:\n$pm")
            (methodKey.contains("transferencia") || methodKey.contains("banco") || methodKey.contains("bancaria")) && bank.isNotEmpty() ->
                listOf("• Cuenta Bancaria:\n$bank")
            methodKey.contains("binance") && bin.isNotEmpty() ->
                listOf("• Binance:\n$bin")
            methodKey == "efectivo" || methodKey == "zelle" -> emptyList()
            else -> emptyList()
        }
        if (matched.isNotEmpty()) return matched.joinToString("\n")
        if (methodKey == "efectivo" || methodKey == "zelle") return ""

        return buildList {
            if (pm.isNotEmpty()) add("• Pago Móvil:\n$pm")
            if (bank.isNotEmpty()) add("• Cuenta Bancaria:\n$bank")
            if (bin.isNotEmpty()) add("• Binance:\n$bin")
        }.joinToString("\n")
    }

    companion object {
        const val DOC_ID = "business_profile"
        const val DEFAULT_COMPANY_NAME = "Mi Negocio"
        const val DEFAULT_TAX_ID = ""
        const val DEFAULT_PHONE = ""
        const val DEFAULT_EMAIL = ""
        const val DEFAULT_SOCIAL_HANDLE = ""
        const val DEFAULT_CITY = ""
        const val DEFAULT_QUOTATION_NOTE = "La cotización es válida por 7 días."
        const val DEFAULT_DELIVERY_NOTE = ""
        const val DEFAULT_ML_COMMISSION_PERCENT = 16.0
        const val DEFAULT_PAGO_MOVIL = ""
        const val DEFAULT_BANK_ACCOUNT = ""
        const val DEFAULT_BINANCE = ""
        const val DEFAULT_SAVED_MAPS_URL = ""
        const val DEFAULT_SAVED_LOCATION_LABEL = ""

        val DEFAULT = BusinessProfile()
    }
}

@Immutable
data class DocumentLineSnapshot(
    val description: String,
    val quantity: Int,
    val unitPriceUsd: Double
) {
    val lineTotalUsd: Double
        get() = quantity.coerceAtLeast(0) * unitPriceUsd.coerceAtLeast(0.0)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class BusinessDocumentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TYPE_QUOTATION,
    val sequenceNumber: Long = 1L,
    val docNumber: String = "",
    val dateText: String = "",
    val customerName: String = "",
    val customerAddress: String = "",
    val customerPhone: String = "",
    val customerTaxId: String = "",
    val itemsEncoded: String = "",
    val discountUsd: Double = 0.0,
    val totalUsd: Double = 0.0,
    val note: String = "",
    val status: String = STATUS_ACTIVE,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    @get:Exclude
    val isQuotation: Boolean
        get() = type == TYPE_QUOTATION

    @get:Exclude
    val isConverted: Boolean
        get() = status == STATUS_CONVERTED

    @get:Exclude
    val decodedItems: List<DocumentLineSnapshot>
        get() = DocumentLineCodec.decode(itemsEncoded)

    companion object {
        const val TYPE_QUOTATION = "QUOTATION"
        const val TYPE_DELIVERY_NOTE = "DELIVERY_NOTE"
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_CONVERTED = "CONVERTED"

        fun formatDocNumber(type: String, sequenceNumber: Long): String {
            val prefix = if (type == TYPE_DELIVERY_NOTE) "NE" else "COT"
            val seq = sequenceNumber.coerceAtLeast(1L)
            return String.format(Locale.US, "%s-%04d", prefix, seq)
        }
    }
}

object DocumentLineCodec {
    fun encode(items: List<DocumentLineSnapshot>): String {
        if (items.isEmpty()) return ""
        return items.joinToString("\n") { item ->
            val desc = escape(item.description.trim())
            val qty = item.quantity.coerceAtLeast(0)
            val price = String.format(Locale.US, "%.4f", item.unitPriceUsd.coerceAtLeast(0.0))
            "$desc\t$qty\t$price"
        }
    }

    fun decode(encoded: String): List<DocumentLineSnapshot> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split("\n").mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split("\t")
            if (parts.size < 3) return@mapNotNull null
            val desc = unescape(parts[0]).trim()
            val qty = parts[1].toIntOrNull()?.coerceAtLeast(1) ?: return@mapNotNull null
            val price = parts[2].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            if (desc.isEmpty()) return@mapNotNull null
            DocumentLineSnapshot(description = desc, quantity = qty, unitPriceUsd = price)
        }
    }

    private fun escape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(raw: String): String = buildString(raw.length) {
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    '\\' -> append('\\')
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> {
                        append(ch)
                        append(raw[i + 1])
                    }
                }
                i += 2
            } else {
                append(ch)
                i++
            }
        }
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Otro",
    val amountUsd: Double = 0.0,
    val dayKey: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
data class CustomerSummary(
    val key: String,
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val taxId: String? = null,
    val ordersCount: Int = 0,
    val totalSpentUsd: Double = 0.0,
    val pendingBalanceUsd: Double = 0.0,
    val unpaidOrdersCount: Int = 0,
    val lastOrderAtMillis: Long = 0L,
    val documentsCount: Int = 0
)

@Immutable
data class ProductProfitRank(
    val productId: String,
    val productTitle: String,
    val unitsSold: Long,
    val revenueUsd: Double,
    val profitUsd: Double
)

@Immutable
data class StagnantProductInfo(
    val product: Product,
    val stock: Long,
    val capitalUsd: Double,
    val daysSinceLastSale: Int?
)
