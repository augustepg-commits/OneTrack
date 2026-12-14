package com.example.data

import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import kotlinx.coroutines.flow.Flow

interface RepuestoDataSource {
    fun observeProducts(userId: String): Flow<List<Product>>
    suspend fun getProductPhotosOnce(userId: String, productId: String): Result<List<ProductPhoto>>
    fun observeSales(userId: String): Flow<List<SaleRecord>>

    suspend fun saveProduct(
        userId: String,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newLocalPhotosBase64: List<String>,
        removedLocalPhotoIds: List<String>
    ): Result<String>

    suspend fun adjustStock(userId: String, productId: String, newStock: Long): Result<Unit>
    suspend fun deleteProduct(userId: String, productId: String, localPhotoIds: List<String>): Result<Unit>

    suspend fun recordSale(
        userId: String,
        product: Product,
        quantity: Int,
        finalUnitSalePriceUsd: Double,
        channel: SaleChannel,
        customerNote: String?
    ): Result<Unit>

    suspend fun voidSale(userId: String, sale: SaleRecord): Result<Unit>
}
