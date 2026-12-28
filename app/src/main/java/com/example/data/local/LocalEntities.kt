package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleRecord
import com.google.firebase.Timestamp
import java.util.Date

@Entity(tableName = "local_products")
data class LocalProductEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val sku: String,
    val vehicleCompatibility: String,
    val warehouseLocation: String = "",
    val costUsd: Double,
    val salePriceUsd: Double,
    val stock: Long,
    val lowStockThreshold: Long,
    val channelsJoined: String,
    val photoUrlsJoined: String,
    val localPhotoIdsJoined: String,
    val mlUrl: String?,
    val fbUrl: String?,
    val mlItemId: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Product = Product(
        id = id,
        userId = LOCAL_USER_ID,
        title = title,
        description = description,
        sku = sku,
        vehicleCompatibility = vehicleCompatibility,
        warehouseLocation = warehouseLocation,
        costUsd = costUsd,
        salePriceUsd = salePriceUsd,
        stock = stock,
        lowStockThreshold = lowStockThreshold,
        channels = channelsJoined.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        photoUrls = photoUrlsJoined.split("\n").map { it.trim() }.filter { it.isNotEmpty() },
        localPhotoIds = localPhotoIdsJoined.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        mlUrl = mlUrl,
        fbUrl = fbUrl,
        mlItemId = mlItemId,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )

    companion object {
        const val LOCAL_USER_ID = "local_guest"
    }
}

@Entity(tableName = "local_product_photos")
data class LocalProductPhotoEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val imageBase64: String,
    val orderIndex: Long,
    val createdAtMillis: Long
) {
    fun toDomain(): ProductPhoto = ProductPhoto(
        id = id,
        userId = LocalProductEntity.LOCAL_USER_ID,
        productId = productId,
        imageBase64 = imageBase64,
        orderIndex = orderIndex,
        createdAt = Timestamp(Date(createdAtMillis))
    )
}

@Entity(tableName = "local_sales")
data class LocalSaleEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productTitle: String,
    val productThumbUrl: String?,
    val quantity: Long,
    val unitCostUsd: Double,
    val unitSalePriceUsd: Double,
    val totalRevenueUsd: Double,
    val totalProfitUsd: Double,
    val channel: String,
    val dayKey: String,
    val customerNote: String?,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val orderGroupId: String? = null,
    val isPendingShipment: Boolean = false,
    val wasShipped: Boolean = false,
    val isPaid: Boolean = false,
    val shippingCarrier: String? = null,
    val trackingNumber: String? = null,
    val dispatchProofBase64: String? = null,
    val paymentMethod: String? = null,
    val paidAmountUsd: Double? = null,
    val commissionRate: Double? = null,
    val bsRateType: String? = null,
    val bsRateValue: Double? = null,
    val soldAtMillis: Long
) {
    fun toDomain(): SaleRecord = SaleRecord(
        id = id,
        userId = LocalProductEntity.LOCAL_USER_ID,
        productId = productId,
        productTitle = productTitle,
        productThumbUrl = productThumbUrl,
        quantity = quantity,
        unitCostUsd = unitCostUsd,
        unitSalePriceUsd = unitSalePriceUsd,
        totalRevenueUsd = totalRevenueUsd,
        totalProfitUsd = totalProfitUsd,
        channel = channel,
        dayKey = dayKey,
        customerNote = customerNote,
        customerName = customerName,
        customerPhone = customerPhone,
        orderGroupId = orderGroupId,
        isPendingShipment = isPendingShipment,
        wasShipped = wasShipped,
        isPaid = isPaid,
        shippingCarrier = shippingCarrier,
        trackingNumber = trackingNumber,
        dispatchProofBase64 = dispatchProofBase64,
        paymentMethod = paymentMethod,
        paidAmountUsd = paidAmountUsd,
        commissionRate = commissionRate,
        bsRateType = bsRateType,
        bsRateValue = bsRateValue,
        soldAt = Timestamp(Date(soldAtMillis))
    )
}

@Entity(tableName = "local_documents")
data class LocalBusinessDocumentEntity(
    @PrimaryKey val id: String,
    val type: String,
    val sequenceNumber: Long,
    val docNumber: String,
    val dateText: String,
    val customerName: String,
    val customerAddress: String,
    val customerPhone: String,
    val customerTaxId: String,
    val itemsEncoded: String,
    val discountUsd: Double,
    val totalUsd: Double,
    val note: String,
    val status: String,
    val createdAtMillis: Long
) {
    fun toDomain(): com.example.data.model.BusinessDocumentRecord =
        com.example.data.model.BusinessDocumentRecord(
            id = id,
            userId = LocalProductEntity.LOCAL_USER_ID,
            type = type,
            sequenceNumber = sequenceNumber,
            docNumber = docNumber,
            dateText = dateText,
            customerName = customerName,
            customerAddress = customerAddress,
            customerPhone = customerPhone,
            customerTaxId = customerTaxId,
            itemsEncoded = itemsEncoded,
            discountUsd = discountUsd,
            totalUsd = totalUsd,
            note = note,
            status = status,
            createdAt = Timestamp(Date(createdAtMillis))
        )
}

@Entity(tableName = "local_expenses")
data class LocalExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val amountUsd: Double,
    val dayKey: String,
    val note: String?,
    val createdAtMillis: Long
) {
    fun toDomain(): com.example.data.model.ExpenseRecord =
        com.example.data.model.ExpenseRecord(
            id = id,
            userId = LocalProductEntity.LOCAL_USER_ID,
            title = title,
            category = category,
            amountUsd = amountUsd,
            dayKey = dayKey,
            note = note,
            createdAt = Timestamp(Date(createdAtMillis))
        )
}

@Entity(tableName = "local_business_profile")
data class LocalBusinessProfileEntity(
    @PrimaryKey val id: String = com.example.data.model.BusinessProfile.DOC_ID,
    val companyName: String,
    val taxId: String,
    val phone: String,
    val email: String,
    val socialHandle: String,
    val city: String,
    val defaultQuotationNote: String,
    val defaultDeliveryNote: String,
    val logoBase64: String?,
    val mlCommissionPercent: Double,
    val pagoMovilInfo: String = "",
    val bankAccountInfo: String = "",
    val binanceInfo: String = "",
    val savedMapsUrl: String = "",
    val savedLocationLabel: String = "",
    val updatedAtMillis: Long
) {
    fun toDomain(): com.example.data.model.BusinessProfile =
        com.example.data.model.BusinessProfile(
            userId = LocalProductEntity.LOCAL_USER_ID,
            companyName = companyName,
            taxId = taxId,
            phone = phone,
            email = email,
            socialHandle = socialHandle,
            city = city,
            defaultQuotationNote = defaultQuotationNote,
            defaultDeliveryNote = defaultDeliveryNote,
            logoBase64 = logoBase64,
            mlCommissionPercent = mlCommissionPercent,
            pagoMovilInfo = pagoMovilInfo,
            bankAccountInfo = bankAccountInfo,
            binanceInfo = binanceInfo,
            savedMapsUrl = savedMapsUrl,
            savedLocationLabel = savedLocationLabel,
            updatedAt = Timestamp(Date(updatedAtMillis))
        )
}
