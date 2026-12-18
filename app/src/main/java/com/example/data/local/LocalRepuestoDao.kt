package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalRepuestoDao {
    @Query("SELECT * FROM local_products ORDER BY updatedAtMillis DESC")
    fun observeProducts(): Flow<List<LocalProductEntity>>

    @Query("SELECT * FROM local_products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): LocalProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: LocalProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<LocalProductEntity>)

    @Query("UPDATE local_products SET stock = :newStock, updatedAtMillis = :updatedAtMillis WHERE id = :productId")
    suspend fun updateStock(productId: String, newStock: Long, updatedAtMillis: Long)

    @Query("DELETE FROM local_products WHERE id = :productId")
    suspend fun deleteProductById(productId: String)

    @Query("SELECT * FROM local_product_photos WHERE productId = :productId ORDER BY orderIndex ASC")
    suspend fun getPhotosForProduct(productId: String): List<LocalProductPhotoEntity>

    @Query("SELECT * FROM local_product_photos WHERE productId = :productId ORDER BY orderIndex ASC LIMIT 1")
    suspend fun getFirstPhotoForProduct(productId: String): LocalProductPhotoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(photos: List<LocalProductPhotoEntity>)

    @Query("DELETE FROM local_product_photos WHERE id IN (:ids)")
    suspend fun deletePhotosByIds(ids: List<String>)

    @Query("DELETE FROM local_product_photos WHERE productId = :productId")
    suspend fun deletePhotosByProductId(productId: String)

    @Query("SELECT * FROM local_sales ORDER BY soldAtMillis DESC")
    fun observeSales(): Flow<List<LocalSaleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: LocalSaleEntity)

    @Query("DELETE FROM local_sales WHERE id = :saleId")
    suspend fun deleteSaleById(saleId: String)

    @Query("UPDATE local_sales SET isPendingShipment = :pending, wasShipped = :wasShipped WHERE id IN (:saleIds)")
    suspend fun updateSalesPendingShipment(saleIds: List<String>, pending: Boolean, wasShipped: Boolean)

    @Query("UPDATE local_sales SET isPendingShipment = :pending, wasShipped = :wasShipped, shippingCarrier = :carrier, trackingNumber = :tracking WHERE id IN (:saleIds)")
    suspend fun updateSalesShipmentMetadata(
        saleIds: List<String>,
        pending: Boolean,
        wasShipped: Boolean,
        carrier: String?,
        tracking: String?
    )

    @Query("UPDATE local_sales SET dispatchProofBase64 = :proofBase64 WHERE id = :saleId")
    suspend fun updateSaleDispatchProof(saleId: String, proofBase64: String?)

    @Query("UPDATE local_sales SET isPaid = :paid, paidAmountUsd = NULL WHERE id IN (:saleIds)")
    suspend fun updateSalesPaidStatus(saleIds: List<String>, paid: Boolean)

    @Query("UPDATE local_sales SET isPaid = :paid, paidAmountUsd = :paidAmountUsd, paymentMethod = COALESCE(:paymentMethod, paymentMethod) WHERE id = :saleId")
    suspend fun updateSalePaymentLine(
        saleId: String,
        paid: Boolean,
        paidAmountUsd: Double?,
        paymentMethod: String?
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(sales: List<LocalSaleEntity>)

    @Query("SELECT * FROM local_documents ORDER BY createdAtMillis DESC")
    fun observeDocuments(): Flow<List<LocalBusinessDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: LocalBusinessDocumentEntity)

    @Query("UPDATE local_documents SET status = :status WHERE id = :documentId")
    suspend fun updateDocumentStatus(documentId: String, status: String)

    @Query("DELETE FROM local_documents WHERE id = :documentId")
    suspend fun deleteDocumentById(documentId: String)

    @Query("SELECT * FROM local_expenses ORDER BY dayKey DESC, createdAtMillis DESC")
    fun observeExpenses(): Flow<List<LocalExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: LocalExpenseEntity)

    @Query("DELETE FROM local_expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: String)

    @Query("SELECT * FROM local_business_profile WHERE id = 'business_profile' LIMIT 1")
    fun observeBusinessProfile(): Flow<LocalBusinessProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusinessProfile(profile: LocalBusinessProfileEntity)

    @Transaction
    suspend fun saveProductWithPhotos(
        product: LocalProductEntity,
        newPhotos: List<LocalProductPhotoEntity>,
        removedPhotoIds: List<String>
    ) {
        upsertProduct(product)
        if (newPhotos.isNotEmpty()) insertPhotos(newPhotos)
        if (removedPhotoIds.isNotEmpty()) deletePhotosByIds(removedPhotoIds)
    }

    @Transaction
    suspend fun deleteProductWithPhotos(productId: String) {
        deletePhotosByProductId(productId)
        deleteProductById(productId)
    }

    @Transaction
    suspend fun recordSaleAtomic(sale: LocalSaleEntity) {
        val product = getProductById(sale.productId)
            ?: throw IllegalStateException("El repuesto ya no existe en el inventario.")
        if (product.stock < sale.quantity) {
            throw IllegalStateException("Stock insuficiente (disponible: ${product.stock}).")
        }
        updateStock(product.id, product.stock - sale.quantity, sale.soldAtMillis)
        insertSale(sale)
    }

    @Transaction
    suspend fun voidSaleAtomic(saleId: String, productId: String, quantity: Long) {
        val product = getProductById(productId)
        if (product != null) {
            updateStock(product.id, product.stock + quantity, System.currentTimeMillis())
        }
        deleteSaleById(saleId)
    }

    @Transaction
    suspend fun updateSaleOrderAtomic(
        stockDeltasByProductId: Map<String, Long>,
        productTitlesById: Map<String, String>,
        removedSaleIds: List<String>,
        upsertedSales: List<LocalSaleEntity>
    ) {
        val now = System.currentTimeMillis()
        val resolvedStocks = mutableMapOf<String, Long>()
        for ((productId, delta) in stockDeltasByProductId) {
            if (delta == 0L) continue
            val product = getProductById(productId)
            if (product == null) {
                if (delta > 0L) {
                    val label = productTitlesById[productId] ?: "repuesto"
                    throw IllegalStateException("El repuesto \"$label\" ya no existe en el inventario.")
                }
                continue
            }
            val nextStock = product.stock - delta
            if (nextStock < 0L) {
                throw IllegalStateException("Stock insuficiente para \"${product.title}\" (disponible: ${product.stock}).")
            }
            resolvedStocks[productId] = nextStock
        }
        for ((productId, nextStock) in resolvedStocks) {
            updateStock(productId, nextStock, now)
        }
        for (removedId in removedSaleIds) {
            deleteSaleById(removedId)
        }
        if (upsertedSales.isNotEmpty()) {
            insertSales(upsertedSales)
        }
    }
}
