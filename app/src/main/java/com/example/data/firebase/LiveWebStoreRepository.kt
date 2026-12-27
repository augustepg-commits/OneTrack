package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.BusinessProfile
import com.example.data.model.LiveStoreSlugHelper
import com.example.data.model.Product
import com.example.data.model.WebOrderRecord
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class LiveWebStoreRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
) {
    private fun storeDoc(storeSlug: String) =
        firestore.collection(COLLECTION_PUBLIC_CATALOGS).document(storeSlug)

    private fun itemsCollection(storeSlug: String) =
        storeDoc(storeSlug).collection(SUBCOLLECTION_ITEMS)

    private fun webOrdersCollection(storeSlug: String) =
        storeDoc(storeSlug).collection(SUBCOLLECTION_WEB_ORDERS)

    suspend fun upsertStoreConfig(
        storeSlug: String,
        ownerUid: String,
        profile: BusinessProfile,
        enabled: Boolean,
        storeNameOverride: String? = null
    ): Result<Unit> {
        if (!LiveStoreSlugHelper.isValidSlug(storeSlug)) {
            return Result.failure(IllegalArgumentException("Identificador de tienda inválido."))
        }
        if (ownerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Inicia sesión para publicar tu tienda."))
        }
        return try {
            val docRef = storeDoc(storeSlug)
            val existing = docRef.get().await()
            val safeName = (storeNameOverride?.trim().takeUnless { it.isNullOrBlank() }
                ?: profile.displayCompanyName)
                .take(120)
                .ifBlank { "Catálogo en vivo" }
            val safePhone = profile.phone.trim().take(40)
            val safeCity = profile.city.trim().take(60)
            val safeLogo = profile.logoBase64?.trim()
                ?.takeIf { it.isNotEmpty() && it.length <= MAX_LOGO_BASE64_CHARS }

            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "storeName" to safeName,
                    "phone" to safePhone,
                    "city" to safeCity,
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeLogo != null) {
                    updates["logoBase64"] = safeLogo
                }
                docRef.update(updates).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "ownerUid" to ownerUid,
                    "storeName" to safeName,
                    "phone" to safePhone,
                    "city" to safeCity,
                    "enabled" to enabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeLogo != null) {
                    payload["logoBase64"] = safeLogo
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Publishes sanitized product listings (no costUsd, no warehouseLocation, no collaboratorUids)
     * to /public_catalogs/{storeSlug}/items and deletes stale or out-of-stock remote items.
     */
    suspend fun syncCatalogItems(
        storeSlug: String,
        ownerUid: String,
        products: List<Product>,
        localThumbnails: Map<String, String>
    ): Result<Int> {
        if (!LiveStoreSlugHelper.isValidSlug(storeSlug)) {
            return Result.failure(IllegalArgumentException("Identificador de tienda inválido."))
        }
        if (ownerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Inicia sesión para sincronizar."))
        }
        return try {
            val col = itemsCollection(storeSlug)
            val existingSnap = col.whereEqualTo("ownerUid", ownerUid).get().await()
            val existingById = existingSnap.documents.associateBy { it.id }

            val activeProducts = products
                .asSequence()
                .filter { it.id.isNotBlank() && it.title.isNotBlank() && it.stock > 0L }
                .filter { Regex("^[A-Za-z0-9_-]{1,128}$").matches(it.id) }
                .toList()
            val activeIds = activeProducts.map { it.id }.toSet()
            val staleIds = existingById.keys - activeIds

            val ops = mutableListOf<BatchOp>()

            for (product in activeProducts) {
                val remotePhotoUrl = product.photoUrls
                    .asSequence()
                    .map { it.trim() }
                    .firstOrNull {
                        it.length <= 2000 && it.startsWith("https://")
                    }
                val thumb = localThumbnails[product.id]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it.length <= MAX_THUMB_BASE64_CHARS }
                val remoteMlUrl = product.mlUrl
                    ?.trim()
                    ?.takeIf {
                        it.length <= 600 && it.startsWith("https://")
                    }

                val cleanTitle = product.title.trim().take(160)
                val cleanDescription = product.description.trim().take(2000)
                val cleanSku = product.sku.trim().take(60)
                val cleanVehicle = product.vehicleCompatibility.trim().take(200)
                val cleanPrice = product.salePriceUsd.coerceIn(0.0, 1_000_000.0)
                val cleanStock = product.stock.coerceIn(0L, 1_000_000L)

                val existingDoc = existingById[product.id]
                val unchanged = existingDoc != null &&
                    existingDoc.getString("ownerUid") == ownerUid &&
                    existingDoc.getString("title") == cleanTitle &&
                    existingDoc.getString("description") == cleanDescription &&
                    existingDoc.getString("sku") == cleanSku &&
                    existingDoc.getString("vehicleCompatibility") == cleanVehicle &&
                    (existingDoc.getDouble("salePriceUsd") ?: existingDoc.getLong("salePriceUsd")?.toDouble()) == cleanPrice &&
                    existingDoc.getLong("stock") == cleanStock &&
                    existingDoc.getString("photoUrl") == remotePhotoUrl &&
                    existingDoc.getString("mlUrl") == remoteMlUrl &&
                    existingDoc.getString("thumbBase64") == thumb

                if (unchanged) continue

                val data = hashMapOf<String, Any>(
                    "ownerUid" to ownerUid,
                    "title" to cleanTitle,
                    "description" to cleanDescription,
                    "sku" to cleanSku,
                    "vehicleCompatibility" to cleanVehicle,
                    "salePriceUsd" to cleanPrice,
                    "stock" to cleanStock,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (remotePhotoUrl != null) {
                    data["photoUrl"] = remotePhotoUrl
                }
                if (remoteMlUrl != null) {
                    data["mlUrl"] = remoteMlUrl
                }
                if (thumb != null) {
                    data["thumbBase64"] = thumb
                }
                ops.add(BatchOp.Set(col.document(product.id), data))
            }

            for (staleId in staleIds) {
                ops.add(BatchOp.Delete(col.document(staleId)))
            }

            // Firestore limits WriteBatch to 500 ops; chunk safely at 400.
            for (chunk in ops.chunked(BATCH_CHUNK_SIZE)) {
                val batch = firestore.batch()
                for (op in chunk) {
                    when (op) {
                        is BatchOp.Set -> batch.set(op.ref, op.data)
                        is BatchOp.Delete -> batch.delete(op.ref)
                    }
                }
                batch.commit().await()
            }

            Result.success(activeProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeWebOrders(
        storeSlug: String,
        ownerUid: String
    ): Flow<List<WebOrderRecord>> = callbackFlow {
        if (!LiveStoreSlugHelper.isValidSlug(storeSlug) || ownerUid.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = webOrdersCollection(storeSlug)
            .whereEqualTo("ownerUid", ownerUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val orders = snapshot?.documents
                    ?.mapNotNull { doc -> doc.toWebOrderRecordFast() }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(orders)
            }

        awaitClose { registration.remove() }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toWebOrderRecordFast(): WebOrderRecord? {
        if (!exists()) return null
        val rawItems = get("items") as? List<*> ?: emptyList<Any>()
        val items = rawItems.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            com.example.data.model.WebOrderItem(
                productId = map["productId"] as? String ?: "",
                title = map["title"] as? String ?: "",
                quantity = (map["quantity"] as? Number)?.toLong() ?: 1L,
                unitPriceUsd = (map["unitPriceUsd"] as? Number)?.toDouble() ?: 0.0
            )
        }
        return WebOrderRecord(
            id = id,
            ownerUid = getString("ownerUid") ?: "",
            storeSlug = getString("storeSlug") ?: "",
            customerName = getString("customerName") ?: "",
            customerPhone = getString("customerPhone") ?: "",
            customerNote = getString("customerNote") ?: "",
            items = items,
            itemsSummary = getString("itemsSummary") ?: "",
            estimatedTotalUsd = (get("estimatedTotalUsd") as? Number)?.toDouble() ?: 0.0,
            status = getString("status") ?: WebOrderRecord.STATUS_NEW,
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    suspend fun updateWebOrderStatus(
        storeSlug: String,
        orderId: String,
        newStatus: String
    ): Result<Unit> {
        if (newStatus !in ALLOWED_ORDER_STATUSES) {
            return Result.failure(IllegalArgumentException("Estado inválido."))
        }
        return try {
            webOrdersCollection(storeSlug)
                .document(orderId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteWebOrder(
        storeSlug: String,
        orderId: String
    ): Result<Unit> {
        return try {
            webOrdersCollection(storeSlug)
                .document(orderId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private sealed interface BatchOp {
        data class Set(
            val ref: com.google.firebase.firestore.DocumentReference,
            val data: Map<String, Any>
        ) : BatchOp

        data class Delete(
            val ref: com.google.firebase.firestore.DocumentReference
        ) : BatchOp
    }

    companion object {
        const val COLLECTION_PUBLIC_CATALOGS = "public_catalogs"
        const val SUBCOLLECTION_ITEMS = "items"
        const val SUBCOLLECTION_WEB_ORDERS = "web_orders"
        private const val BATCH_CHUNK_SIZE = 400
        private const val MAX_LOGO_BASE64_CHARS = 280_000
        private const val MAX_THUMB_BASE64_CHARS = 250_000
        private val ALLOWED_ORDER_STATUSES = setOf(
            WebOrderRecord.STATUS_NEW,
            WebOrderRecord.STATUS_CONFIRMED,
            WebOrderRecord.STATUS_CONVERTED,
            WebOrderRecord.STATUS_CANCELLED
        )
    }
}
