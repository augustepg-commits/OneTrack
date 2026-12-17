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
        soldAt = Timestamp(Date(soldAtMillis))
    )
}
