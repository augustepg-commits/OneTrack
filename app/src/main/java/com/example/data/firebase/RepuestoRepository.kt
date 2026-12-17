package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.RepuestoDataSource
import com.example.data.model.CollaboratorMember
import com.example.data.model.JoinedWorkspace
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.WorkspaceInvite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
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

    private fun requireSignedInUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a la base de datos.")
    }

    private fun requireOwnerUid(workspaceOwnerId: String): String {
        val uid = requireSignedInUid()
        check(uid == workspaceOwnerId) { "Esta acción solo está disponible para el propietario del catálogo." }
        return uid
    }

    override fun observeProducts(workspaceOwnerId: String): Flow<List<Product>> = flow {
        val signedInUid = requireSignedInUid()
        val path = "users/$workspaceOwnerId/products"
        val isOwner = signedInUid == workspaceOwnerId
        val query = if (isOwner) {
            db.collection("users").document(workspaceOwnerId).collection("products")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
        } else {
            db.collection("users").document(workspaceOwnerId).collection("products")
                .whereArrayContains("collaboratorUids", signedInUid)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (isOwner) list else list.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == signedInUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun getProductPhotosOnce(
        workspaceOwnerId: String,
        productId: String
    ): Result<List<ProductPhoto>> {
        val path = "users/$workspaceOwnerId/products/$productId/photos"
        return try {
            val signedInUid = requireSignedInUid()
            val isOwner = signedInUid == workspaceOwnerId
            val photosRef = db.collection("users").document(workspaceOwnerId)
                .collection("products").document(productId)
                .collection("photos")
            val snap = if (isOwner) {
                photosRef.orderBy("orderIndex", Query.Direction.ASCENDING).get().await()
            } else {
                photosRef.whereArrayContains("collaboratorUids", signedInUid).get().await()
            }
            val photos = snap.toObjects(
                ProductPhoto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).let { list ->
                if (isOwner) list else list.sortedBy { it.orderIndex }
            }
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override fun observeSales(workspaceOwnerId: String): Flow<List<SaleRecord>> = flow {
        val uid = requireOwnerUid(workspaceOwnerId)
        val path = "users/$uid/sales"
        emitAll(
            db.collection("users").document(uid).collection("sales")
                .orderBy("soldAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            SaleRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(
                            isPendingShipment = doc.getBoolean("isPendingShipment") ?: false
                        )
                    }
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
        workspaceOwnerId: String,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newLocalPhotosBase64: List<String>,
        removedLocalPhotoIds: List<String>,
        ownerCollaboratorUids: List<String>
    ): Result<String> {
        var docPath = "users/$workspaceOwnerId/products"
        return try {
            val signedInUid = requireSignedInUid()
            val isOwner = signedInUid == workspaceOwnerId
            val cleanTitle = draft.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "El título del repuesto es obligatorio." }
            val cleanDescription = draft.description.trim().take(5000)
            val cleanSku = draft.sku.trim().take(60)
            val cleanVehicle = draft.vehicleCompatibility.trim().take(200)
            val cleanWarehouseLocation = draft.warehouseLocation.trim().takeIf { it.isNotEmpty() }?.take(120)
            require(draft.costUsd in 0.0..1_000_000.0) { "El costo en USD debe ser mayor o igual a 0." }
            require(draft.salePriceUsd in 0.0..1_000_000.0) { "El precio de venta en USD debe ser mayor o igual a 0." }
            require(draft.stock in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }
            require(draft.lowStockThreshold in 0L..1_000L) { "Alerta de stock inválida." }

            val allowedChannels = setOf(SaleChannel.ML.code, SaleChannel.FB.code, SaleChannel.DIRECT.code)
            val cleanChannels = draft.channels.filter { it in allowedChannels }.distinct().take(5)
            val cleanPhotoUrls = draft.photoUrls.map { it.trim() }.filter { it.isNotEmpty() && it.length <= 2000 }.distinct()

            val maxLocalAllowed = 6
            val keptIds = existingLocalPhotoIdsToKeep.take(maxLocalAllowed)
            val slotsLeft = (maxLocalAllowed - keptIds.size).coerceAtLeast(0)
            val photosToUpload = newLocalPhotosBase64.take(slotsLeft)

            val productsCollection = db.collection("users").document(workspaceOwnerId).collection("products")
            val productRef = if (existingProduct != null && existingProduct.id.isNotBlank()) {
                productsCollection.document(existingProduct.id)
            } else {
                productsCollection.document()
            }
            docPath = productRef.path

            val photoCollabUids = if (isOwner) {
                ownerCollaboratorUids.distinct().take(10)
            } else {
                listOf(signedInUid)
            }

            val photosCollection = productRef.collection("photos")
            val newPhotoEntries = photosToUpload.mapIndexed { index, base64 ->
                val photoRef = photosCollection.document()
                photoRef to mapOf(
                    "userId" to workspaceOwnerId,
                    "productId" to productRef.id,
                    "imageBase64" to base64,
                    "orderIndex" to (keptIds.size + index),
                    "collaboratorUids" to photoCollabUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            }
            val finalLocalIds = (keptIds + newPhotoEntries.map { it.first.id }).take(maxLocalAllowed)

            val cleanMlUrl = draft.mlUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
            val cleanFbUrl = draft.fbUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
            val cleanMlItemId = draft.mlItemId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)

            val batch = db.batch()

            if (existingProduct == null) {
                val productCollabUids = if (isOwner) {
                    ownerCollaboratorUids.distinct().take(10)
                } else {
                    listOf(signedInUid)
                }
                val createPayload = mapOf(
                    "userId" to workspaceOwnerId,
                    "title" to cleanTitle,
                    "description" to cleanDescription,
                    "sku" to cleanSku,
                    "vehicleCompatibility" to cleanVehicle,
                    "warehouseLocation" to cleanWarehouseLocation,
                    "costUsd" to draft.costUsd,
                    "salePriceUsd" to draft.salePriceUsd,
                    "stock" to draft.stock,
                    "lowStockThreshold" to draft.lowStockThreshold,
                    "channels" to cleanChannels,
                    "photoUrls" to cleanPhotoUrls,
                    "localPhotoIds" to finalLocalIds,
                    "collaboratorUids" to productCollabUids,
                    "createdByUid" to signedInUid,
                    "updatedByUid" to signedInUid,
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
                    "updatedByUid" to signedInUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isOwner) {
                    updatePayload["collaboratorUids"] = ownerCollaboratorUids.distinct().take(10)
                }
                updatePayload["warehouseLocation"] = cleanWarehouseLocation ?: FieldValue.delete()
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

    override suspend fun saveProductsBatch(
        workspaceOwnerId: String,
        drafts: List<ProductDraft>,
        ownerCollaboratorUids: List<String>,
        onProgress: ((saved: Int, total: Int) -> Unit)?
    ): Result<List<String>> {
        if (drafts.isEmpty()) return Result.success(emptyList())
        val path = "users/$workspaceOwnerId/products"
        return try {
            val signedInUid = requireSignedInUid()
            val isOwner = signedInUid == workspaceOwnerId
            val allowedChannels = setOf(SaleChannel.ML.code, SaleChannel.FB.code, SaleChannel.DIRECT.code)
            val productCollabUids = if (isOwner) {
                ownerCollaboratorUids.distinct().take(10)
            } else {
                listOf(signedInUid)
            }
            val productsCollection = db.collection("users").document(workspaceOwnerId).collection("products")
            val entries = drafts.map { draft ->
                val cleanTitle = draft.title.trim().take(160)
                require(cleanTitle.isNotEmpty()) { "Cada publicación debe tener título." }
                val cleanDescription = draft.description.trim().take(5000)
                val cleanSku = draft.sku.trim().take(60)
                val cleanVehicle = draft.vehicleCompatibility.trim().take(200)
                val cleanWarehouseLocation = draft.warehouseLocation.trim().takeIf { it.isNotEmpty() }?.take(120)
                require(draft.costUsd in 0.0..1_000_000.0) { "El costo en USD de \"$cleanTitle\" debe ser mayor o igual a 0." }
                require(draft.salePriceUsd in 0.0..1_000_000.0) { "El precio de venta en USD de \"$cleanTitle\" debe ser mayor o igual a 0." }
                require(draft.stock in 0L..1_000_000L) { "El stock de \"$cleanTitle\" debe ser mayor o igual a 0." }
                require(draft.lowStockThreshold in 0L..1_000L) { "Alerta de stock inválida." }

                val cleanChannels = draft.channels.filter { it in allowedChannels }.distinct().take(5)
                val cleanPhotoUrls = draft.photoUrls.map { it.trim() }.filter { it.isNotEmpty() && it.length <= 2000 }.distinct()
                val cleanMlUrl = draft.mlUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
                val cleanFbUrl = draft.fbUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)
                val cleanMlItemId = draft.mlItemId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)

                val docRef = productsCollection.document()
                val payload = mapOf(
                    "userId" to workspaceOwnerId,
                    "title" to cleanTitle,
                    "description" to cleanDescription,
                    "sku" to cleanSku,
                    "vehicleCompatibility" to cleanVehicle,
                    "warehouseLocation" to cleanWarehouseLocation,
                    "costUsd" to draft.costUsd,
                    "salePriceUsd" to draft.salePriceUsd,
                    "stock" to draft.stock,
                    "lowStockThreshold" to draft.lowStockThreshold,
                    "channels" to cleanChannels,
                    "photoUrls" to cleanPhotoUrls,
                    "localPhotoIds" to emptyList<String>(),
                    "collaboratorUids" to productCollabUids,
                    "createdByUid" to signedInUid,
                    "updatedByUid" to signedInUid,
                    "mlUrl" to cleanMlUrl,
                    "fbUrl" to cleanFbUrl,
                    "mlItemId" to cleanMlItemId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef to payload
            }

            val createdIds = mutableListOf<String>()
            var idx = 0
            while (idx < entries.size) {
                val end = (idx + 350).coerceAtMost(entries.size)
                val batch: WriteBatch = db.batch()
                for (i in idx until end) {
                    val (ref, payload) = entries[i]
                    batch.set(ref, payload)
                    createdIds.add(ref.id)
                }
                batch.commit().await()
                idx = end
                onProgress?.invoke(idx, entries.size)
            }
            Result.success(createdIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun adjustStock(
        workspaceOwnerId: String,
        productId: String,
        newStock: Long
    ): Result<Unit> {
        val docPath = "users/$workspaceOwnerId/products/$productId"
        return try {
            val signedInUid = requireSignedInUid()
            require(productId.isNotBlank()) { "ID de producto inválido." }
            require(newStock in 0L..1_000_000L) { "El stock debe ser >= 0." }
            db.collection("users").document(workspaceOwnerId)
                .collection("products").document(productId)
                .update(
                    mapOf(
                        "stock" to newStock,
                        "updatedByUid" to signedInUid,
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

    override suspend fun deleteProduct(
        workspaceOwnerId: String,
        productId: String,
        localPhotoIds: List<String>
    ): Result<Unit> {
        val docPath = "users/$workspaceOwnerId/products/$productId"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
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
        workspaceOwnerId: String,
        product: Product,
        quantity: Int,
        finalUnitSalePriceUsd: Double,
        channel: SaleChannel,
        customerNote: String?,
        customerName: String?,
        customerPhone: String?,
        isPendingShipment: Boolean,
        orderGroupId: String?
    ): Result<Unit> {
        val salePath = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            require(product.id.isNotBlank()) { "Producto inválido." }
            require(quantity in 1..100_000) { "La cantidad vendida debe ser al menos 1." }
            require(finalUnitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }

            val prodRef = db.collection("users").document(uid).collection("products").document(product.id)
            val saleRef = db.collection("users").document(uid).collection("sales").document()

            val totalRevenue = finalUnitSalePriceUsd * quantity
            val totalProfit = channel.calculateNetProfitUsd(
                unitCostUsd = product.costUsd,
                unitSalePriceUsd = finalUnitSalePriceUsd,
                quantity = quantity
            )
            val dayKey = currentVenezuelaDayKey()
            val cleanNote = customerNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val cleanCustomerName = customerName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
            val cleanCustomerPhone = customerPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val cleanOrderGroupId = orderGroupId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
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
                "customerName" to cleanCustomerName,
                "customerPhone" to cleanCustomerPhone,
                "orderGroupId" to cleanOrderGroupId,
                "isPendingShipment" to isPendingShipment,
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

    override suspend fun updateSalesPendingShipment(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPendingShipment: Boolean
    ): Result<Unit> {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val path = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val salesCol = db.collection("users").document(uid).collection("sales")
            val updates = cleanIds.map { id ->
                salesCol.document(id) to mapOf<String, Any>("isPendingShipment" to isPendingShipment)
            }
            commitChunkedUpdates(updates)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun voidSale(workspaceOwnerId: String, sale: SaleRecord): Result<Unit> {
        val salePath = "users/$workspaceOwnerId/sales/${sale.id}"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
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

    // --- Collaborator & Workspace Sharing ---

    fun observeMyCollaborators(ownerUid: String): Flow<List<CollaboratorMember>> = flow {
        val uid = requireOwnerUid(ownerUid)
        val path = "users/$uid/collaborators"
        emitAll(
            db.collection("users").document(uid).collection("collaborators")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CollaboratorMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.joinedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeSentInvites(ownerUid: String): Flow<List<WorkspaceInvite>> = flow {
        val uid = requireOwnerUid(ownerUid)
        val path = "workspace_invites"
        emitAll(
            db.collection("workspace_invites")
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observePendingInvitesForMe(userEmail: String?): Flow<List<WorkspaceInvite>> = flow {
        val signedInUid = requireSignedInUid()
        val emailLower = userEmail?.trim()?.lowercase(Locale.US)
        if (emailLower.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspace_invites"
        emitAll(
            db.collection("workspace_invites")
                .whereEqualTo("collaboratorEmail", emailLower)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" && it.ownerUid != signedInUid }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == signedInUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeJoinedWorkspaces(myUid: String): Flow<List<JoinedWorkspace>> = flow {
        val uid = requireOwnerUid(myUid)
        val path = "users/$uid/joined_workspaces"
        emitAll(
            db.collection("users").document(uid).collection("joined_workspaces")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JoinedWorkspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.joinedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createCollaboratorInvite(
        ownerName: String,
        ownerEmail: String,
        collaboratorEmailRaw: String
    ): Result<WorkspaceInvite> {
        val path = "workspace_invites"
        return try {
            val uid = requireSignedInUid()
            val cleanCollabEmail = collaboratorEmailRaw.trim().lowercase(Locale.US)
            require(cleanCollabEmail.contains("@") && cleanCollabEmail.contains(".") && cleanCollabEmail.length in 5..160) {
                "Ingresa un correo de Google válido para tu colaborador."
            }
            val cleanOwnerEmail = ownerEmail.trim().lowercase(Locale.US).ifBlank { "propietario@repuestotrack.app" }.take(160)
            require(cleanCollabEmail != cleanOwnerEmail) {
                "No puedes invitarte a ti mismo."
            }
            val cleanOwnerName = ownerName.trim().ifBlank {
                cleanOwnerEmail.substringBefore("@").ifBlank { "Catálogo RepuestoTrack" }
            }.take(120)

            val code = generateInviteCode()
            val payload = mapOf(
                "ownerUid" to uid,
                "ownerName" to cleanOwnerName,
                "ownerEmail" to cleanOwnerEmail,
                "collaboratorEmail" to cleanCollabEmail,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspace_invites").document(code).set(payload).await()
            Result.success(
                WorkspaceInvite(
                    code = code,
                    ownerUid = uid,
                    ownerName = cleanOwnerName,
                    ownerEmail = cleanOwnerEmail,
                    collaboratorEmail = cleanCollabEmail,
                    status = "PENDING"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(inviteCode: String): Result<Unit> {
        val cleanCode = inviteCode.trim().uppercase(Locale.US)
        val path = "workspace_invites/$cleanCode"
        return try {
            requireSignedInUid()
            require(cleanCode.isNotBlank()) { "Código de invitación inválido." }
            db.collection("workspace_invites").document(cleanCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvite(
        inviteCodeRaw: String,
        myDisplayName: String?,
        myEmail: String?
    ): Result<JoinedWorkspace> {
        val cleanCode = inviteCodeRaw.trim().uppercase(Locale.US)
        val path = "workspace_invites/$cleanCode"
        return try {
            val myUid = requireSignedInUid()
            val user = auth.currentUser
            val cleanMyEmail = (myEmail ?: user?.email)?.trim()?.lowercase(Locale.US)
                ?: throw IllegalStateException("Tu cuenta Google no tiene correo verificado.")
            if (user != null && !user.isEmailVerified) {
                throw IllegalStateException("Tu correo de Google debe estar verificado para aceptar invitaciones.")
            }
            require(cleanCode.length in 6..32) { "El código de invitación es inválido." }

            val inviteSnap = db.collection("workspace_invites").document(cleanCode).get().await()
            if (!inviteSnap.exists()) {
                throw IllegalStateException("No se encontró la invitación o no está asignada a tu correo ($cleanMyEmail).")
            }
            val invite = inviteSnap.toObject(WorkspaceInvite::class.java)
                ?: throw IllegalStateException("Invitación inválida.")
            require(invite.status == "PENDING") { "Esta invitación ya fue utilizada o expiró." }
            require(invite.ownerUid != myUid) { "Ya eres el propietario de este inventario." }
            require(invite.collaboratorEmail == cleanMyEmail) {
                "Esta invitación pertenece a ${invite.collaboratorEmail}."
            }

            val cleanName = myDisplayName?.trim()?.takeIf { it.isNotBlank() }?.take(120)
                ?: cleanMyEmail.substringBefore("@").take(120)

            val collabRef = db.collection("users").document(invite.ownerUid)
                .collection("collaborators").document(myUid)
            val inviteRef = db.collection("workspace_invites").document(cleanCode)
            val joinedRef = db.collection("users").document(myUid)
                .collection("joined_workspaces").document(invite.ownerUid)

            val batch = db.batch()
            batch.set(
                collabRef,
                mapOf(
                    "ownerUid" to invite.ownerUid,
                    "collaboratorUid" to myUid,
                    "collaboratorEmail" to cleanMyEmail,
                    "collaboratorName" to cleanName,
                    "role" to "EDITOR",
                    "inviteCode" to cleanCode,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                inviteRef,
                mapOf(
                    "status" to "ACCEPTED",
                    "acceptedByUid" to myUid
                )
            )
            batch.set(
                joinedRef,
                mapOf(
                    "ownerUid" to invite.ownerUid,
                    "ownerName" to invite.ownerName,
                    "ownerEmail" to invite.ownerEmail,
                    "inviteCode" to cleanCode,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                JoinedWorkspace(
                    id = invite.ownerUid,
                    ownerUid = invite.ownerUid,
                    ownerName = invite.ownerName,
                    ownerEmail = invite.ownerEmail,
                    inviteCode = cleanCode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCollaborator(
        ownerUid: String,
        collaboratorUid: String,
        remainingCollabUids: List<String>
    ): Result<Unit> {
        val path = "users/$ownerUid/collaborators/$collaboratorUid"
        return try {
            val uid = requireOwnerUid(ownerUid)
            db.collection("users").document(uid)
                .collection("collaborators").document(collaboratorUid)
                .delete()
                .await()
            syncCollaboratorUidsToOwnerInventory(uid, remainingCollabUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveJoinedWorkspace(ownerUid: String): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada."))
        val path = "users/$myUid/joined_workspaces/$ownerUid"
        return try {
            runCatching {
                db.collection("users").document(ownerUid)
                    .collection("collaborators").document(myUid)
                    .delete()
                    .await()
            }
            db.collection("users").document(myUid)
                .collection("joined_workspaces").document(ownerUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncCollaboratorUidsToOwnerInventory(
        ownerUid: String,
        activeCollabUids: List<String>
    ): Result<Int> {
        val path = "users/$ownerUid/products"
        return try {
            val uid = requireOwnerUid(ownerUid)
            val targetUids = activeCollabUids.distinct().take(10)
            val targetSet = targetUids.toSet()

            val productsSnap = db.collection("users").document(uid).collection("products").get().await()
            val pendingUpdates = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

            for (doc in productsSnap.documents) {
                val product = doc.toObject(Product::class.java) ?: continue
                if (product.collaboratorUids.toSet() != targetSet) {
                    pendingUpdates.add(
                        doc.reference to mapOf(
                            "collaboratorUids" to targetUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (product.localPhotoIds.isNotEmpty()) {
                    val photosSnap = doc.reference.collection("photos").get().await()
                    for (photoDoc in photosSnap.documents) {
                        val photo = photoDoc.toObject(ProductPhoto::class.java) ?: continue
                        if (photo.collaboratorUids.toSet() != targetSet) {
                            pendingUpdates.add(
                                photoDoc.reference to mapOf("collaboratorUids" to targetUids)
                            )
                        }
                    }
                }
            }

            if (pendingUpdates.isNotEmpty()) {
                commitChunkedUpdates(pendingUpdates)
            }
            Result.success(pendingUpdates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun commitChunkedUpdates(updates: List<Pair<DocumentReference, Map<String, Any>>>) {
        var idx = 0
        while (idx < updates.size) {
            val end = (idx + 400).coerceAtMost(updates.size)
            val batch: WriteBatch = db.batch()
            for (i in idx until end) {
                val (ref, payload) = updates[i]
                batch.update(ref, payload)
            }
            batch.commit().await()
            idx = end
        }
    }

    companion object {
        private val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val secureRandom = SecureRandom()

        fun generateInviteCode(): String {
            val suffix = buildString {
                repeat(6) {
                    append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
                }
            }
            return "RT-$suffix"
        }

        fun currentVenezuelaDayKey(date: Date = Date()): String {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            formatter.timeZone = TimeZone.getTimeZone("America/Caracas")
            return formatter.format(date)
        }
    }
}
