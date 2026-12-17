package com.example.data

import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import kotlinx.coroutines.flow.Flow

interface RepuestoDataSource {
    fun observeProducts(workspaceOwnerId: String): Flow<List<Product>>
    suspend fun getProductPhotosOnce(workspaceOwnerId: String, productId: String): Result<List<ProductPhoto>>
    fun observeSales(workspaceOwnerId: String): Flow<List<SaleRecord>>

    suspend fun saveProduct(
        workspaceOwnerId: String,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newLocalPhotosBase64: List<String>,
        removedLocalPhotoIds: List<String>,
        ownerCollaboratorUids: List<String> = emptyList()
    ): Result<String>

    suspend fun saveProductsBatch(
        workspaceOwnerId: String,
        drafts: List<ProductDraft>,
        ownerCollaboratorUids: List<String> = emptyList(),
        onProgress: ((saved: Int, total: Int) -> Unit)? = null
    ): Result<List<String>>

    suspend fun adjustStock(workspaceOwnerId: String, productId: String, newStock: Long): Result<Unit>
    suspend fun deleteProduct(workspaceOwnerId: String, productId: String, localPhotoIds: List<String>): Result<Unit>

    suspend fun recordSale(
        workspaceOwnerId: String,
        product: Product,
        quantity: Int,
        finalUnitSalePriceUsd: Double,
        channel: SaleChannel,
        customerNote: String?,
        customerName: String? = null,
        customerPhone: String? = null,
        isPendingShipment: Boolean = false,
        orderGroupId: String? = null
    ): Result<Unit>

    suspend fun updateSalesPendingShipment(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPendingShipment: Boolean
    ): Result<Unit>

    suspend fun voidSale(workspaceOwnerId: String, sale: SaleRecord): Result<Unit>
}
