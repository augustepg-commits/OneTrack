package com.example.data

import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.BusinessProfile
import com.example.data.model.ExpenseRecord
import com.example.data.model.OrderLineEditInput
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import kotlinx.coroutines.flow.Flow

interface RepuestoDataSource {
    fun observeProducts(workspaceOwnerId: String): Flow<List<Product>>
    suspend fun getProductPhotosOnce(workspaceOwnerId: String, productId: String): Result<List<ProductPhoto>>
    suspend fun getProductThumbnailOnce(
        workspaceOwnerId: String,
        productId: String,
        preferredPhotoId: String? = null
    ): Result<ProductPhoto?>
    fun observeSales(workspaceOwnerId: String): Flow<List<SaleRecord>>

    fun observeDocuments(workspaceOwnerId: String): Flow<List<BusinessDocumentRecord>>
    suspend fun saveDocument(workspaceOwnerId: String, document: BusinessDocumentRecord): Result<String>
    suspend fun updateDocumentStatus(workspaceOwnerId: String, documentId: String, status: String): Result<Unit>
    suspend fun deleteDocument(workspaceOwnerId: String, documentId: String): Result<Unit>

    fun observeExpenses(workspaceOwnerId: String): Flow<List<ExpenseRecord>>
    suspend fun saveExpense(workspaceOwnerId: String, expense: ExpenseRecord): Result<String>
    suspend fun deleteExpense(workspaceOwnerId: String, expenseId: String): Result<Unit>

    fun observeBusinessProfile(workspaceOwnerId: String): Flow<BusinessProfile>
    suspend fun saveBusinessProfile(workspaceOwnerId: String, profile: BusinessProfile): Result<Unit>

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
        orderGroupId: String? = null,
        isPaid: Boolean = false,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        paymentMethod: String? = null,
        paidAmountUsd: Double? = null,
        commissionRate: Double? = null,
        bsRateType: String? = null,
        bsRateValue: Double? = null
    ): Result<Unit>

    suspend fun updateSalesPendingShipment(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPendingShipment: Boolean,
        wasShipped: Boolean = !isPendingShipment,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        dispatchProofBase64: String? = null,
        updateShipmentDetails: Boolean = false
    ): Result<Unit>

    suspend fun updateSalesPaidStatus(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPaid: Boolean
    ): Result<Unit>

    suspend fun updateSalesPaymentDetails(
        workspaceOwnerId: String,
        originalSales: List<SaleRecord>,
        isPaid: Boolean,
        totalPaidAmountUsd: Double?,
        paymentMethod: String?
    ): Result<Unit>

    suspend fun updateSaleOrder(
        workspaceOwnerId: String,
        originalSales: List<SaleRecord>,
        updatedItems: List<OrderLineEditInput>,
        channel: SaleChannel,
        customerName: String?,
        customerPhone: String?,
        extraNote: String?,
        isPaid: Boolean,
        isPendingShipment: Boolean,
        wasShipped: Boolean = if (isPendingShipment) false else originalSales.any { it.wasShipped },
        shippingCarrier: String? = originalSales.firstNotNullOfOrNull { it.shippingCarrier },
        trackingNumber: String? = originalSales.firstNotNullOfOrNull { it.trackingNumber },
        paymentMethod: String? = originalSales.firstNotNullOfOrNull { it.paymentMethod },
        totalPaidAmountUsd: Double? = null,
        commissionRate: Double? = originalSales.firstNotNullOfOrNull { it.commissionRate },
        bsRateType: String? = originalSales.firstNotNullOfOrNull { it.bsRateType },
        bsRateValue: Double? = originalSales.firstNotNullOfOrNull { it.bsRateValue }
    ): Result<Unit>

    suspend fun voidSale(workspaceOwnerId: String, sale: SaleRecord): Result<Unit>
}
