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

    @Query("UPDATE local_sales SET isPendingShipment = :pending WHERE id IN (:saleIds)")
    suspend fun updateSalesPendingShipment(saleIds: List<String>, pending: Boolean)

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
}
