package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.RepuestoDataSource
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class RepuestoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : RepuestoDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a la base de datos.")
        check(uid == expectedUserId) { "La sesión cambió; operación bloqueada entre cuentas." }
        return uid
    }

    override fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products"
        emitAll(
            db.collection("users").document(uid).collection("products")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProduct(userId: String, productId: String): Flow<Product?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products/$productId"
        emitAll(
            db.collection("users").document(uid).collection("products").document(productId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Product::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProductPhotos(userId: String, productId: String): Flow<List<ProductPhoto>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products/$productId/photos"
        emitAll(
            db.collection("users").document(uid)
                .collection("products").document(productId)
                .collection("photos")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductPhoto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun getProductPhotosOnce(userId: String, productId: String): Result<List<ProductPhoto>> {
        val path = "users/$userId/products/$productId/photos"
        return try {
            val uid = requireUserId(userId)
            val snap = db.collection("users").document(uid)
                .collection("products").document(productId)
                .collection("photos")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .get()
                .await()
            val photos = snap.toObjects(
                ProductPhoto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override fun observeSales(userId: String): Flow<List<SaleRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/sales"
        emitAll(
            db.collection("users").document(uid).collection("sales")
                .orderBy("soldAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SaleRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveProduct(
        userId: String,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newLocalPhotosBase64: List<String>,
        removedLocalPhotoIds: List<String>
    ): Result<String> {
        var docPath = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = draft.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "El título del repuesto es obligatorio." }
            val cleanDescription = draft.description.trim().take(5000)
            val cleanSku = draft.sku.trim().take(60)
            val cleanVehicle = draft.vehicleCompatibility.trim().take(200)
            require(draft.costUsd in 0.0..1_000_000.0) { "El costo en USD debe ser mayor o igual a 0." }
            require(draft.salePriceUsd in 0.0..1_000_000.0) { "El precio de venta en USD debe ser mayor o igual a 0." }
            require(draft.stock in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }
            require(draft.lowStockThreshold in 0L..1_000L) { "Alerta de stock inválida." }

            val allowedChannels = setOf(SaleChannel.ML.code, SaleChannel.FB.code, SaleChannel.DIRECT.code)
            val cleanChannels = draft.channels.filter { it in allowedChannels }.distinct().take(5)
            val cleanPhotoUrls = draft.photoUrls.map { it.trim() }.filter { it.isNotEmpty() && it.length <= 800 }.take(10)

            val maxLocalAllowed = 6
            val keptIds = existingLocalPhotoIdsToKeep.take(maxLocalAllowed)
            val slotsLeft = (maxLocalAllowed - keptIds.size).coerceAtLeast(0)
            val photosToUpload = newLocalPhotosBase64.take(slotsLeft)

            val productsCollection = db.collection("users").document(uid).collection("products")
            val productRef = if (existingProduct != null && existingProduct.id.isNotBlank()) {
                productsCollection.document(existingProduct.id)
            } else {
                productsCollection.document()
            }
            docPath = productRef.path

            val photosCollection = productRef.collection("photos")
            val newPhotoEntries = photosToUpload.mapIndexed { index, base64 ->
                val photoRef = photosCollection.document()
                photoRef to mapOf(
                    "userId" to uid,
                    "productId" to productRef.id,
                    "imageBase64" to base64,
                    "orderIndex" to (keptIds.size + index),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            }
            val finalLocalIds = (keptIds + newPhotoEntries.map { it.first.id }).take(maxLocalAllowed)

            val cleanMlUrl = draft.mlUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
            val cleanFbUrl = draft.fbUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
            val cleanMlItemId = draft.mlItemId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)

            val batch = db.batch()

            if (existingProduct == null) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDescription,
                    "sku" to cleanSku,
                    "vehicleCompatibility" to cleanVehicle,
                    "costUsd" to draft.costUsd,
                    "salePriceUsd" to draft.salePriceUsd,
                    "stock" to draft.stock,
                    "lowStockThreshold" to draft.lowStockThreshold,
                    "channels" to cleanChannels,
                    "photoUrls" to cleanPhotoUrls,
                    "localPhotoIds" to finalLocalIds,
                    "mlUrl" to cleanMlUrl,
                    "fbUrl" to cleanFbUrl,
                    "mlItemId" to cleanMlItemId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(productRef, createPayload)
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "description" to cleanDescription,
                    "sku" to cleanSku,
                    "vehicleCompatibility" to cleanVehicle,
                    "costUsd" to draft.costUsd,
                    "salePriceUsd" to draft.salePriceUsd,
                    "stock" to draft.stock,
                    "lowStockThreshold" to draft.lowStockThreshold,
                    "channels" to cleanChannels,
                    "photoUrls" to cleanPhotoUrls,
                    "localPhotoIds" to finalLocalIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updatePayload["mlUrl"] = cleanMlUrl ?: FieldValue.delete()
                updatePayload["fbUrl"] = cleanFbUrl ?: FieldValue.delete()
                updatePayload["mlItemId"] = cleanMlItemId ?: FieldValue.delete()
                batch.update(productRef, updatePayload)
            }

            for ((photoRef, photoPayload) in newPhotoEntries) {
                batch.set(photoRef, photoPayload)
            }
            for (removedId in removedLocalPhotoIds) {
                if (removedId.isNotBlank()) {
                    batch.delete(photosCollection.document(removedId))
                }
            }

            batch.commit().await()
            Result.success(productRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingProduct == null) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    override suspend fun adjustStock(userId: String, productId: String, newStock: Long): Result<Unit> {
        val docPath = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "ID de producto inválido." }
            require(newStock in 0L..1_000_000L) { "El stock debe ser >= 0." }
            db.collection("users").document(uid)
                .collection("products").document(productId)
                .update(
                    mapOf(
                        "stock" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(userId: String, productId: String, localPhotoIds: List<String>): Result<Unit> {
        val docPath = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "ID de producto inválido." }
            val prodRef = db.collection("users").document(uid).collection("products").document(productId)
            val batch = db.batch()
            for (photoId in localPhotoIds) {
                if (photoId.isNotBlank()) {
                    batch.delete(prodRef.collection("photos").document(photoId))
                }
            }
            batch.delete(prodRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun recordSale(
        userId: String,
        product: Product,
        quantity: Int,
        finalUnitSalePriceUsd: Double,
        channel: SaleChannel,
        customerNote: String?
    ): Result<Unit> {
        val salePath = "users/$userId/sales"
        return try {
            val uid = requireUserId(userId)
            require(product.id.isNotBlank()) { "Producto inválido." }
            require(quantity in 1..100_000) { "La cantidad vendida debe ser al menos 1." }
            require(finalUnitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }

            val prodRef = db.collection("users").document(uid).collection("products").document(product.id)
            val saleRef = db.collection("users").document(uid).collection("sales").document()

            val totalRevenue = finalUnitSalePriceUsd * quantity
            val totalProfit = (finalUnitSalePriceUsd - product.costUsd) * quantity
            val dayKey = currentVenezuelaDayKey()
            val cleanNote = customerNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val thumbUrl = product.photoUrls.firstOrNull()?.takeIf { it.isNotBlank() }?.take(800)

            val salePayload = mapOf(
                "userId" to uid,
                "productId" to product.id,
                "productTitle" to product.title.take(160),
                "productThumbUrl" to thumbUrl,
                "quantity" to quantity,
                "unitCostUsd" to product.costUsd,
                "unitSalePriceUsd" to finalUnitSalePriceUsd,
                "totalRevenueUsd" to totalRevenue,
                "totalProfitUsd" to totalProfit,
                "channel" to channel.code,
                "dayKey" to dayKey,
                "customerNote" to cleanNote,
                "soldAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.runTransaction { transaction ->
                val prodSnap = transaction.get(prodRef)
                if (!prodSnap.exists()) {
                    throw IllegalStateException("El repuesto ya no existe en el inventario.")
                }
                val currentStock = prodSnap.getLong("stock") ?: 0L
                if (currentStock < quantity) {
                    throw IllegalStateException("Stock insuficiente (disponible: $currentStock).")
                }
                val newStock = currentStock - quantity
                transaction.update(
                    prodRef,
                    mapOf(
                        "stock" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.set(saleRef, salePayload)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, salePath)
            Result.failure(e)
        }
    }

    override suspend fun voidSale(userId: String, sale: SaleRecord): Result<Unit> {
        val salePath = "users/$userId/sales/${sale.id}"
        return try {
            val uid = requireUserId(userId)
            require(sale.id.isNotBlank()) { "Registro de venta inválido." }
            val saleRef = db.collection("users").document(uid).collection("sales").document(sale.id)
            val prodRef = db.collection("users").document(uid).collection("products").document(sale.productId)

            db.runTransaction { transaction ->
                val prodSnap = transaction.get(prodRef)
                if (prodSnap.exists()) {
                    val currentStock = prodSnap.getLong("stock") ?: 0L
                    transaction.update(
                        prodRef,
                        mapOf(
                            "stock" to (currentStock + sale.quantity),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                transaction.delete(saleRef)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, salePath)
            Result.failure(e)
        }
    }

    companion object {
        fun currentVenezuelaDayKey(date: Date = Date()): String {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            formatter.timeZone = TimeZone.getTimeZone("America/Caracas")
            return formatter.format(date)
        }
    }
}
