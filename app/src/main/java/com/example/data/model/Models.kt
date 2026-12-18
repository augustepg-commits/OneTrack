package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class SaleChannel(val code: String, val label: String, val shortLabel: String) {
    ML("ML", "Mercado Libre", "ML"),
    FB("FB", "Facebook", "FB"),
    DIRECT("DIRECT", "WhatsApp", "WhatsApp");

    fun commissionRate(): Double = if (this == ML) ML_COMMISSION_RATE else 0.0

    fun effectiveCommissionRate(overrideRate: Double? = null): Double =
        if (this == ML) (overrideRate ?: ML_COMMISSION_RATE).coerceIn(0.0, 1.0) else 0.0

    fun calculateCommissionUsd(
        unitSalePriceUsd: Double,
        quantity: Int,
        commissionRateOverride: Double? = null
    ): Double = (unitSalePriceUsd * quantity) * effectiveCommissionRate(commissionRateOverride)

    fun calculateNetProfitUsd(
        unitCostUsd: Double,
        unitSalePriceUsd: Double,
        quantity: Int,
        commissionRateOverride: Double? = null
    ): Double {
        val grossRevenue = unitSalePriceUsd * quantity
        val commission = grossRevenue * effectiveCommissionRate(commissionRateOverride)
        val totalCost = unitCostUsd * quantity
        return grossRevenue - commission - totalCost
    }

    companion object {
        const val ML_COMMISSION_RATE = 0.16

        fun fromCode(raw: String?): SaleChannel =
            entries.firstOrNull { it.code == raw } ?: DIRECT
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Immutable
@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val sku: String = "",
    val vehicleCompatibility: String = "",
    val warehouseLocation: String = "",
    val costUsd: Double = 0.0,
    val salePriceUsd: Double = 0.0,
    val stock: Long = 0L,
    val lowStockThreshold: Long = 2L,
    val channels: List<String> = emptyList(),
    val photoUrls: List<String> = emptyList(),
    val localPhotoIds: List<String> = emptyList(),
    val collaboratorUids: List<String> = emptyList(),
    val createdByUid: String? = null,
    val updatedByUid: String? = null,
    val mlUrl: String? = null,
    val fbUrl: String? = null,
    val mlItemId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val unitProfitUsd: Double
        get() = salePriceUsd - costUsd

    @get:Exclude
    val marginPercent: Double
        get() = if (salePriceUsd > 0.0) ((salePriceUsd - costUsd) / salePriceUsd) * 100.0 else 0.0

    @get:Exclude
    val isLowStock: Boolean
        get() = stock in 1L..lowStockThreshold

    @get:Exclude
    val isOutOfStock: Boolean
        get() = stock <= 0L

    @get:Exclude
    val hasMl: Boolean
        get() = channels.contains(SaleChannel.ML.code) || !mlUrl.isNullOrBlank()

    @get:Exclude
    val hasFb: Boolean
        get() = channels.contains(SaleChannel.FB.code) || !fbUrl.isNullOrBlank()

    @get:Exclude
    val totalPhotoCount: Int
        get() = photoUrls.size + localPhotoIds.size
}

@Immutable
@Keep
@IgnoreExtraProperties
data class ProductPhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val imageBase64: String = "",
    val orderIndex: Long = 0L,
    val collaboratorUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class SaleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productTitle: String = "",
    val productThumbUrl: String? = null,
    val quantity: Long = 1L,
    val unitCostUsd: Double = 0.0,
    val unitSalePriceUsd: Double = 0.0,
    val totalRevenueUsd: Double = 0.0,
    val totalProfitUsd: Double = 0.0,
    val channel: String = SaleChannel.ML.code,
    val dayKey: String = "",
    val customerNote: String? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val orderGroupId: String? = null,
    @get:PropertyName("isPendingShipment")
    @field:PropertyName("isPendingShipment")
    val isPendingShipment: Boolean = false,
    val wasShipped: Boolean = false,
    @get:PropertyName("isPaid")
    @field:PropertyName("isPaid")
    val isPaid: Boolean = false,
    val shippingCarrier: String? = null,
    val trackingNumber: String? = null,
    val dispatchProofBase64: String? = null,
    val paymentMethod: String? = null,
    val paidAmountUsd: Double? = null,
    val commissionRate: Double? = null,
    val bsRateType: String? = null,
    val bsRateValue: Double? = null,
    @ServerTimestamp val soldAt: Timestamp? = null
) {
    @get:Exclude
    val saleChannel: SaleChannel
        get() = SaleChannel.fromCode(channel)

    @get:Exclude
    val inferredCommissionUsd: Double
        get() {
            if (saleChannel != SaleChannel.ML) return 0.0
            val diff = totalRevenueUsd - (unitCostUsd * quantity) - totalProfitUsd
            return diff.coerceAtLeast(0.0)
        }

    @get:Exclude
    val effectivePaidAmountUsd: Double
        get() = when {
            isPaid -> totalRevenueUsd.coerceAtLeast(0.0)
            paidAmountUsd != null -> paidAmountUsd.coerceIn(0.0, totalRevenueUsd.coerceAtLeast(0.0))
            else -> 0.0
        }

    @get:Exclude
    val isPartiallyPaid: Boolean
        get() = !isPaid &&
            effectivePaidAmountUsd > 0.005 &&
            effectivePaidAmountUsd < totalRevenueUsd - 0.005
}

data class OrderLineEditInput(
    val existingSale: SaleRecord?,
    val product: Product?,
    val quantity: Int,
    val unitSalePriceUsd: Double
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val code: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val collaboratorEmail: String = "",
    val status: String = "PENDING",
    val acceptedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class CollaboratorMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val collaboratorUid: String = "",
    val collaboratorEmail: String = "",
    val collaboratorName: String = "",
    val role: String = "EDITOR",
    val inviteCode: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class JoinedWorkspace(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val inviteCode: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

data class ProductDraft(
    val title: String = "",
    val description: String = "",
    val sku: String = "",
    val vehicleCompatibility: String = "",
    val warehouseLocation: String = "",
    val costUsd: Double = 0.0,
    val salePriceUsd: Double = 0.0,
    val stock: Long = 1L,
    val lowStockThreshold: Long = 2L,
    val channels: List<String> = listOf(SaleChannel.ML.code, SaleChannel.FB.code),
    val photoUrls: List<String> = emptyList(),
    val mlUrl: String? = null,
    val fbUrl: String? = null,
    val mlItemId: String? = null
)

data class ImportedMlProduct(
    val mlItemId: String,
    val mlUrl: String,
    val title: String,
    val description: String,
    val salePriceUsd: Double?,
    val currencyNote: String?,
    val sku: String,
    val vehicleCompatibility: String,
    val stock: Long,
    val photoUrls: List<String>
)

data class MlMarketLookupResult(
    val photoUrls: List<String> = emptyList(),
    val priceReferenceNote: String? = null,
    val medianUsdPrice: Double? = null
)

data class AiLabelSuggestion(
    val whatIsIt: String,
    val suggestedTitle: String,
    val sku: String,
    val brand: String,
    val vehicleCompatibility: String,
    val suggestedPriceUsd: Double,
    val priceRangeNote: String,
    val description: String,
    val searchQueries: List<String> = emptyList(),
    val suggestedPhotoUrls: List<String> = emptyList(),
    val mlPriceReferenceNote: String? = null
)
