package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.RepuestoDataSource
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.BusinessProfile
import com.example.data.model.CollaboratorMember
import com.example.data.model.ExpenseRecord
import com.example.data.model.JoinedWorkspace
import com.example.data.model.OrderLineEditInput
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
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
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

        // Emit local SQLite cache immediately so 1,000+ products render fast on cold start
        val cachedSnap = runCatching { query.get(Source.CACHE).await() }.getOrNull()
        if (cachedSnap != null && !cachedSnap.isEmpty) {
            val cachedList = withContext(Dispatchers.Default) {
                val parsed = cachedSnap.documents.mapNotNull { it.toProductFast() }
                if (isOwner) parsed else parsed.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            if (cachedList.isNotEmpty()) {
                emit(cachedList)
            }
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { it.toProductFast() }
                    if (isOwner) list else list.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .flowOn(Dispatchers.Default)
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

    private fun DocumentSnapshot.toProductFast(): Product? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return Product(
            id = id,
            userId = getString("userId").orEmpty(),
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            sku = getString("sku").orEmpty(),
            vehicleCompatibility = getString("vehicleCompatibility").orEmpty(),
            warehouseLocation = getString("warehouseLocation").orEmpty(),
            costUsd = (get("costUsd") as? Number)?.toDouble() ?: 0.0,
            salePriceUsd = (get("salePriceUsd") as? Number)?.toDouble() ?: 0.0,
            stock = (get("stock") as? Number)?.toLong() ?: 0L,
            lowStockThreshold = (get("lowStockThreshold") as? Number)?.toLong() ?: 2L,
            channels = (get("channels") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            photoUrls = (get("photoUrls") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            localPhotoIds = (get("localPhotoIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            collaboratorUids = (get("collaboratorUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            createdByUid = getString("createdByUid"),
            updatedByUid = getString("updatedByUid"),
            mlUrl = getString("mlUrl"),
            fbUrl = getString("fbUrl"),
            mlItemId = getString("mlItemId"),
            createdAt = getTimestamp("createdAt", est),
            updatedAt = getTimestamp("updatedAt", est)
        )
    }

    private fun DocumentSnapshot.toSaleRecordFast(): SaleRecord? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return SaleRecord(
            id = id,
            userId = getString("userId").orEmpty(),
            productId = getString("productId").orEmpty(),
            productTitle = getString("productTitle").orEmpty(),
            productThumbUrl = getString("productThumbUrl"),
            quantity = (get("quantity") as? Number)?.toLong() ?: 1L,
            unitCostUsd = (get("unitCostUsd") as? Number)?.toDouble() ?: 0.0,
            unitSalePriceUsd = (get("unitSalePriceUsd") as? Number)?.toDouble() ?: 0.0,
            totalRevenueUsd = (get("totalRevenueUsd") as? Number)?.toDouble() ?: 0.0,
            totalProfitUsd = (get("totalProfitUsd") as? Number)?.toDouble() ?: 0.0,
            channel = getString("channel") ?: SaleChannel.ML.code,
            dayKey = getString("dayKey").orEmpty(),
            customerNote = getString("customerNote"),
            customerName = getString("customerName"),
            customerPhone = getString("customerPhone"),
            orderGroupId = getString("orderGroupId"),
            isPendingShipment = getBoolean("isPendingShipment") ?: false,
            wasShipped = getBoolean("wasShipped") ?: false,
            isPaid = getBoolean("isPaid") ?: false,
            shippingCarrier = getString("shippingCarrier"),
            trackingNumber = getString("trackingNumber"),
            dispatchProofBase64 = getString("dispatchProofBase64"),
            paymentMethod = getString("paymentMethod"),
            paidAmountUsd = (get("paidAmountUsd") as? Number)?.toDouble(),
            commissionRate = (get("commissionRate") as? Number)?.toDouble(),
            bsRateType = getString("bsRateType"),
            bsRateValue = (get("bsRateValue") as? Number)?.toDouble(),
            soldAt = getTimestamp("soldAt", est)
        )
    }

    private fun DocumentSnapshot.toProductPhotoFast(): ProductPhoto? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return ProductPhoto(
            id = id,
            userId = getString("userId").orEmpty(),
            productId = getString("productId").orEmpty(),
            imageBase64 = getString("imageBase64").orEmpty(),
            orderIndex = (get("orderIndex") as? Number)?.toLong() ?: 0L,
            collaboratorUids = (get("collaboratorUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            createdAt = getTimestamp("createdAt", est)
        )
    }

    private fun DocumentSnapshot.toBusinessDocumentRecordFast(): BusinessDocumentRecord? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return BusinessDocumentRecord(
            id = id,
            userId = getString("userId").orEmpty(),
            type = getString("type") ?: BusinessDocumentRecord.TYPE_QUOTATION,
            sequenceNumber = (get("sequenceNumber") as? Number)?.toLong() ?: 1L,
            docNumber = getString("docNumber").orEmpty(),
            dateText = getString("dateText").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            customerAddress = getString("customerAddress").orEmpty(),
            customerPhone = getString("customerPhone").orEmpty(),
            customerTaxId = getString("customerTaxId").orEmpty(),
            itemsEncoded = getString("itemsEncoded").orEmpty(),
            discountUsd = (get("discountUsd") as? Number)?.toDouble() ?: 0.0,
            totalUsd = (get("totalUsd") as? Number)?.toDouble() ?: 0.0,
            note = getString("note").orEmpty(),
            status = getString("status") ?: BusinessDocumentRecord.STATUS_ACTIVE,
            createdAt = getTimestamp("createdAt", est)
        )
    }

    private fun DocumentSnapshot.toExpenseRecordFast(): ExpenseRecord? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return ExpenseRecord(
            id = id,
            userId = getString("userId").orEmpty(),
            title = getString("title").orEmpty(),
            category = getString("category") ?: "Otro",
            amountUsd = (get("amountUsd") as? Number)?.toDouble() ?: 0.0,
            dayKey = getString("dayKey").orEmpty(),
            note = getString("note"),
            createdAt = getTimestamp("createdAt", est)
        )
    }

    private fun DocumentSnapshot.toBusinessProfileFast(): BusinessProfile {
        if (!exists()) return BusinessProfile.DEFAULT
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return BusinessProfile(
            userId = getString("userId").orEmpty(),
            companyName = getString("companyName") ?: BusinessProfile.DEFAULT_COMPANY_NAME,
            taxId = getString("taxId") ?: BusinessProfile.DEFAULT_TAX_ID,
            phone = getString("phone") ?: BusinessProfile.DEFAULT_PHONE,
            email = getString("email") ?: BusinessProfile.DEFAULT_EMAIL,
            socialHandle = getString("socialHandle") ?: BusinessProfile.DEFAULT_SOCIAL_HANDLE,
            city = getString("city") ?: BusinessProfile.DEFAULT_CITY,
            defaultQuotationNote = getString("defaultQuotationNote") ?: BusinessProfile.DEFAULT_QUOTATION_NOTE,
            defaultDeliveryNote = getString("defaultDeliveryNote") ?: BusinessProfile.DEFAULT_DELIVERY_NOTE,
            logoBase64 = getString("logoBase64"),
            mlCommissionPercent = (get("mlCommissionPercent") as? Number)?.toDouble()
                ?: BusinessProfile.DEFAULT_ML_COMMISSION_PERCENT,
            pagoMovilInfo = getString("pagoMovilInfo") ?: BusinessProfile.DEFAULT_PAGO_MOVIL,
            bankAccountInfo = getString("bankAccountInfo") ?: BusinessProfile.DEFAULT_BANK_ACCOUNT,
            binanceInfo = getString("binanceInfo") ?: BusinessProfile.DEFAULT_BINANCE,
            savedMapsUrl = getString("savedMapsUrl") ?: BusinessProfile.DEFAULT_SAVED_MAPS_URL,
            savedLocationLabel = getString("savedLocationLabel") ?: BusinessProfile.DEFAULT_SAVED_LOCATION_LABEL,
            updatedAt = getTimestamp("updatedAt", est)
        )
    }

    private fun DocumentSnapshot.toCollaboratorMemberFast(): CollaboratorMember? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return CollaboratorMember(
            id = id,
            ownerUid = getString("ownerUid").orEmpty(),
            collaboratorUid = getString("collaboratorUid").orEmpty(),
            collaboratorEmail = getString("collaboratorEmail").orEmpty(),
            collaboratorName = getString("collaboratorName").orEmpty(),
            role = getString("role") ?: "EDITOR",
            inviteCode = getString("inviteCode").orEmpty(),
            joinedAt = getTimestamp("joinedAt", est)
        )
    }

    private fun DocumentSnapshot.toWorkspaceInviteFast(): WorkspaceInvite? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return WorkspaceInvite(
            code = id,
            ownerUid = getString("ownerUid").orEmpty(),
            ownerName = getString("ownerName").orEmpty(),
            ownerEmail = getString("ownerEmail").orEmpty(),
            collaboratorEmail = getString("collaboratorEmail").orEmpty(),
            status = getString("status") ?: "PENDING",
            acceptedByUid = getString("acceptedByUid"),
            createdAt = getTimestamp("createdAt", est)
        )
    }

    private fun DocumentSnapshot.toJoinedWorkspaceFast(): JoinedWorkspace? {
        if (!exists()) return null
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return JoinedWorkspace(
            id = id,
            ownerUid = getString("ownerUid").orEmpty(),
            ownerName = getString("ownerName").orEmpty(),
            ownerEmail = getString("ownerEmail").orEmpty(),
            inviteCode = getString("inviteCode").orEmpty(),
            joinedAt = getTimestamp("joinedAt", est)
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
            val photos = withContext(Dispatchers.Default) {
                snap.documents.mapNotNull { it.toProductPhotoFast() }.let { list ->
                    if (isOwner) list else list.sortedBy { it.orderIndex }
                }
            }
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun getProductThumbnailOnce(
        workspaceOwnerId: String,
        productId: String,
        preferredPhotoId: String?
    ): Result<ProductPhoto?> {
        val path = "users/$workspaceOwnerId/products/$productId/photos"
        return try {
            val signedInUid = requireSignedInUid()
            val isOwner = signedInUid == workspaceOwnerId
            val photosRef = db.collection("users").document(workspaceOwnerId)
                .collection("products").document(productId)
                .collection("photos")
            val cleanPreferred = preferredPhotoId?.trim()?.takeIf { it.isNotEmpty() && !it.contains('/') }
            if (cleanPreferred != null) {
                val docSnap = photosRef.document(cleanPreferred).get().await()
                if (docSnap.exists()) {
                    val photo = withContext(Dispatchers.Default) {
                        docSnap.toProductPhotoFast()
                    }
                    if (photo != null) return Result.success(photo)
                }
            }
            val snap = if (isOwner) {
                photosRef.orderBy("orderIndex", Query.Direction.ASCENDING).limit(1).get().await()
            } else {
                photosRef.whereArrayContains("collaboratorUids", signedInUid).limit(1).get().await()
            }
            val photo = withContext(Dispatchers.Default) {
                snap.documents.firstOrNull()?.toProductPhotoFast()
            }
            Result.success(photo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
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
                    snapshot.documents.mapNotNull { doc -> doc.toSaleRecordFast() }
                }
                .flowOn(Dispatchers.Default)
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

    override fun observeDocuments(workspaceOwnerId: String): Flow<List<BusinessDocumentRecord>> = flow {
        val uid = requireOwnerUid(workspaceOwnerId)
        val path = "users/$uid/documents"
        emitAll(
            db.collection("users").document(uid).collection("documents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toBusinessDocumentRecordFast()
                    }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        (firestoreError ?: error as? Exception)?.let {
                            handleFirestoreError(it, OperationType.LIST, path)
                        }
                    }
                    throw error
                }
        )
    }

    override suspend fun saveDocument(
        workspaceOwnerId: String,
        document: BusinessDocumentRecord
    ): Result<String> {
        val path = "users/$workspaceOwnerId/documents"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val col = db.collection("users").document(uid).collection("documents")
            val isUpdate = document.id.isNotBlank()
            val ref = if (isUpdate) col.document(document.id) else col.document()
            val cleanType = if (document.type == BusinessDocumentRecord.TYPE_DELIVERY_NOTE) {
                BusinessDocumentRecord.TYPE_DELIVERY_NOTE
            } else {
                BusinessDocumentRecord.TYPE_QUOTATION
            }
            val cleanStatus = if (document.status == BusinessDocumentRecord.STATUS_CONVERTED) {
                BusinessDocumentRecord.STATUS_CONVERTED
            } else {
                BusinessDocumentRecord.STATUS_ACTIVE
            }
            val seq = document.sequenceNumber.coerceIn(1L, 10_000_000L)
            val docNum = document.docNumber.trim()
                .ifBlank { BusinessDocumentRecord.formatDocNumber(cleanType, seq) }
                .take(32)
            val payload = mapOf(
                "userId" to uid,
                "type" to cleanType,
                "sequenceNumber" to seq,
                "docNumber" to docNum,
                "dateText" to document.dateText.trim().take(80),
                "customerName" to document.customerName.trim().take(120),
                "customerAddress" to document.customerAddress.trim().take(240),
                "customerPhone" to document.customerPhone.trim().take(40),
                "customerTaxId" to document.customerTaxId.trim().take(40),
                "itemsEncoded" to document.itemsEncoded.take(40_000),
                "discountUsd" to document.discountUsd.coerceIn(0.0, 1_000_000.0),
                "totalUsd" to document.totalUsd.coerceIn(0.0, 100_000_000.0),
                "note" to document.note.trim().take(1000),
                "status" to cleanStatus,
                "createdAt" to (document.createdAt ?: FieldValue.serverTimestamp())
            )
            if (isUpdate) {
                ref.update(
                    mapOf(
                        "status" to cleanStatus,
                        "dateText" to document.dateText.trim().take(80),
                        "customerName" to document.customerName.trim().take(120),
                        "customerAddress" to document.customerAddress.trim().take(240),
                        "customerPhone" to document.customerPhone.trim().take(40),
                        "customerTaxId" to document.customerTaxId.trim().take(40),
                        "itemsEncoded" to document.itemsEncoded.take(40_000),
                        "discountUsd" to document.discountUsd.coerceIn(0.0, 1_000_000.0),
                        "totalUsd" to document.totalUsd.coerceIn(0.0, 100_000_000.0),
                        "note" to document.note.trim().take(1000)
                    )
                ).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateDocumentStatus(
        workspaceOwnerId: String,
        documentId: String,
        status: String
    ): Result<Unit> {
        val path = "users/$workspaceOwnerId/documents/$documentId"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            if (documentId.isNotBlank()) {
                val cleanStatus = if (status == BusinessDocumentRecord.STATUS_CONVERTED) {
                    BusinessDocumentRecord.STATUS_CONVERTED
                } else {
                    BusinessDocumentRecord.STATUS_ACTIVE
                }
                db.collection("users").document(uid).collection("documents")
                    .document(documentId)
                    .update("status", cleanStatus)
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteDocument(
        workspaceOwnerId: String,
        documentId: String
    ): Result<Unit> {
        val path = "users/$workspaceOwnerId/documents/$documentId"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            if (documentId.isNotBlank()) {
                db.collection("users").document(uid).collection("documents")
                    .document(documentId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeExpenses(workspaceOwnerId: String): Flow<List<ExpenseRecord>> = flow {
        val uid = requireOwnerUid(workspaceOwnerId)
        val path = "users/$uid/expenses"
        emitAll(
            db.collection("users").document(uid).collection("expenses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toExpenseRecordFast()
                    }.sortedByDescending { it.dayKey }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        (firestoreError ?: error as? Exception)?.let {
                            handleFirestoreError(it, OperationType.LIST, path)
                        }
                    }
                    throw error
                }
        )
    }

    override suspend fun saveExpense(
        workspaceOwnerId: String,
        expense: ExpenseRecord
    ): Result<String> {
        val path = "users/$workspaceOwnerId/expenses"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val cleanTitle = expense.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Ingresa una descripción para el gasto." }
            require(expense.amountUsd in 0.01..1_000_000.0) { "El monto del gasto debe ser mayor a 0." }
            val cleanDayKey = expense.dayKey
                .takeIf { it.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) }
                ?: currentVenezuelaDayKey()
            val cleanCategory = expense.category.trim().ifBlank { "Otro" }.take(40)
            val cleanNote = expense.note?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val col = db.collection("users").document(uid).collection("expenses")
            val ref = if (expense.id.isNotBlank()) col.document(expense.id) else col.document()
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to cleanCategory,
                "amountUsd" to expense.amountUsd,
                "dayKey" to cleanDayKey,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(
        workspaceOwnerId: String,
        expenseId: String
    ): Result<Unit> {
        val path = "users/$workspaceOwnerId/expenses/$expenseId"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            if (expenseId.isNotBlank()) {
                db.collection("users").document(uid).collection("expenses")
                    .document(expenseId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeBusinessProfile(workspaceOwnerId: String): Flow<BusinessProfile> = flow {
        val uid = requireOwnerUid(workspaceOwnerId)
        val path = "users/$uid/settings/${BusinessProfile.DOC_ID}"
        emitAll(
            db.collection("users").document(uid)
                .collection("settings").document(BusinessProfile.DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        BusinessProfile.DEFAULT
                    } else {
                        snapshot.toBusinessProfileFast()
                    }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        (firestoreError ?: error as? Exception)?.let {
                            handleFirestoreError(it, OperationType.GET, path)
                        }
                    }
                    emit(BusinessProfile.DEFAULT)
                }
        )
    }

    override suspend fun saveBusinessProfile(
        workspaceOwnerId: String,
        profile: BusinessProfile
    ): Result<Unit> {
        val path = "users/$workspaceOwnerId/settings/${BusinessProfile.DOC_ID}"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val payload = mapOf(
                "userId" to uid,
                "companyName" to profile.displayCompanyName.take(120),
                "taxId" to profile.taxId.trim().take(40),
                "phone" to profile.phone.trim().take(40),
                "email" to profile.email.trim().take(120),
                "socialHandle" to profile.socialHandle.trim().take(60),
                "city" to profile.displayCity.take(60),
                "defaultQuotationNote" to profile.defaultQuotationNote.trim().take(500),
                "defaultDeliveryNote" to profile.defaultDeliveryNote.trim().take(500),
                "logoBase64" to profile.logoBase64?.takeIf { it.isNotBlank() && it.length <= 280_000 },
                "mlCommissionPercent" to profile.mlCommissionPercent.coerceIn(0.0, 100.0),
                "pagoMovilInfo" to profile.pagoMovilInfo.trim().take(300),
                "bankAccountInfo" to profile.bankAccountInfo.trim().take(300),
                "binanceInfo" to profile.binanceInfo.trim().take(300),
                "savedMapsUrl" to profile.savedMapsUrl.trim().take(500),
                "savedLocationLabel" to profile.savedLocationLabel.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid)
                .collection("settings").document(BusinessProfile.DOC_ID)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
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
        orderGroupId: String?,
        isPaid: Boolean,
        shippingCarrier: String?,
        trackingNumber: String?,
        paymentMethod: String?,
        paidAmountUsd: Double?,
        commissionRate: Double?,
        bsRateType: String?,
        bsRateValue: Double?
    ): Result<Unit> {
        val salePath = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            require(product.id.isNotBlank()) { "Producto inválido." }
            require(quantity in 1..100_000) { "La cantidad vendida debe ser al menos 1." }
            require(finalUnitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }

            val prodRef = db.collection("users").document(uid).collection("products").document(product.id)
            val saleRef = db.collection("users").document(uid).collection("sales").document()

            val effectiveRate = if (channel == SaleChannel.ML) {
                (commissionRate ?: SaleChannel.ML_COMMISSION_RATE).coerceIn(0.0, 1.0)
            } else {
                null
            }
            val totalRevenue = finalUnitSalePriceUsd * quantity
            val totalProfit = channel.calculateNetProfitUsd(
                unitCostUsd = product.costUsd,
                unitSalePriceUsd = finalUnitSalePriceUsd,
                quantity = quantity,
                commissionRateOverride = effectiveRate
            )
            val dayKey = currentVenezuelaDayKey()
            val cleanNote = customerNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val cleanCustomerName = customerName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
            val cleanCustomerPhone = customerPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val cleanOrderGroupId = orderGroupId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            val thumbUrl = product.photoUrls.firstOrNull()?.takeIf { it.isNotBlank() }?.take(800)
            val cleanCarrier = shippingCarrier?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
            val cleanTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            val cleanMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val cleanPaidAmount = if (isPaid) null else paidAmountUsd?.coerceIn(0.0, totalRevenue)
            val cleanRateType = bsRateType?.trim()?.uppercase()?.takeIf { it == "EUR" || it == "USDT" }
            val cleanRateValue = bsRateValue?.takeIf { it.isFinite() && it > 0.0 && it <= 10_000_000.0 }
            val storedRateType = if (cleanRateValue != null) cleanRateType else null
            val storedRateValue = if (cleanRateType != null) cleanRateValue else null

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
                "wasShipped" to false,
                "isPaid" to isPaid,
                "shippingCarrier" to cleanCarrier,
                "trackingNumber" to cleanTracking,
                "paymentMethod" to cleanMethod,
                "paidAmountUsd" to cleanPaidAmount,
                "commissionRate" to effectiveRate,
                "bsRateType" to storedRateType,
                "bsRateValue" to storedRateValue,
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
        isPendingShipment: Boolean,
        wasShipped: Boolean,
        shippingCarrier: String?,
        trackingNumber: String?,
        dispatchProofBase64: String?,
        updateShipmentDetails: Boolean
    ): Result<Unit> {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val effectiveWasShipped = if (isPendingShipment) false else wasShipped
        val path = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val salesCol = db.collection("users").document(uid).collection("sales")
            val cleanCarrier = shippingCarrier?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
            val cleanTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            val cleanProof = dispatchProofBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 }
            val updates = cleanIds.mapIndexed { index, id ->
                val map = mutableMapOf<String, Any>(
                    "isPendingShipment" to isPendingShipment,
                    "wasShipped" to effectiveWasShipped
                )
                if (updateShipmentDetails) {
                    map["shippingCarrier"] = cleanCarrier ?: FieldValue.delete()
                    map["trackingNumber"] = cleanTracking ?: FieldValue.delete()
                    if (index == 0 && cleanProof != null) {
                        map["dispatchProofBase64"] = cleanProof
                    }
                }
                salesCol.document(id) to map.toMap()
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

    override suspend fun updateSalesPaidStatus(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPaid: Boolean
    ): Result<Unit> {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val path = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val salesCol = db.collection("users").document(uid).collection("sales")
            val updates = cleanIds.map { id ->
                salesCol.document(id) to mapOf<String, Any>(
                    "isPaid" to isPaid,
                    "paidAmountUsd" to FieldValue.delete()
                )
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

    override suspend fun updateSalesPaymentDetails(
        workspaceOwnerId: String,
        originalSales: List<SaleRecord>,
        isPaid: Boolean,
        totalPaidAmountUsd: Double?,
        paymentMethod: String?
    ): Result<Unit> {
        if (originalSales.isEmpty()) return Result.success(Unit)
        val path = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            val salesCol = db.collection("users").document(uid).collection("sales")
            val cleanMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val allocations = allocatePaidAmounts(
                lineRevenues = originalSales.map { it.totalRevenueUsd },
                isPaid = isPaid,
                totalPaidAmountUsd = totalPaidAmountUsd
            )
            val updates = originalSales.mapIndexedNotNull { index, sale ->
                if (sale.id.isBlank()) return@mapIndexedNotNull null
                val map = mutableMapOf<String, Any>(
                    "isPaid" to isPaid,
                    "paidAmountUsd" to (allocations[index] ?: FieldValue.delete())
                )
                if (cleanMethod != null) {
                    map["paymentMethod"] = cleanMethod
                }
                salesCol.document(sale.id) to map.toMap()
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

    override suspend fun updateSaleOrder(
        workspaceOwnerId: String,
        originalSales: List<SaleRecord>,
        updatedItems: List<OrderLineEditInput>,
        channel: SaleChannel,
        customerName: String?,
        customerPhone: String?,
        extraNote: String?,
        isPaid: Boolean,
        isPendingShipment: Boolean,
        wasShipped: Boolean,
        shippingCarrier: String?,
        trackingNumber: String?,
        paymentMethod: String?,
        totalPaidAmountUsd: Double?,
        commissionRate: Double?,
        bsRateType: String?,
        bsRateValue: Double?
    ): Result<Unit> {
        val effectiveWasShipped = if (isPendingShipment) false else wasShipped
        val path = "users/$workspaceOwnerId/sales"
        return try {
            val uid = requireOwnerUid(workspaceOwnerId)
            require(originalSales.isNotEmpty()) { "No se encontró el pedido a modificar." }
            require(updatedItems.isNotEmpty()) { "El pedido debe tener al menos un artículo." }

            val cleanName = customerName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
            val cleanPhone = customerPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val combinedNote = extraNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val cleanCarrier = shippingCarrier?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
            val cleanTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            val cleanMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val cleanRateType = bsRateType?.trim()?.uppercase()?.takeIf { it == "EUR" || it == "USDT" }
            val cleanRateValue = bsRateValue?.takeIf { it.isFinite() && it > 0.0 && it <= 10_000_000.0 }
            val storedRateType = if (cleanRateValue != null) cleanRateType else null
            val storedRateValue = if (cleanRateType != null) cleanRateValue else null
            val existingProof = originalSales.firstNotNullOfOrNull { it.dispatchProofBase64?.takeIf(String::isNotBlank) }
            val effectiveRate = if (channel == SaleChannel.ML) {
                (commissionRate ?: SaleChannel.ML_COMMISSION_RATE).coerceIn(0.0, 1.0)
            } else {
                null
            }

            val groupId = (originalSales.firstNotNullOfOrNull {
                it.orderGroupId?.trim()?.takeIf { s -> s.isNotEmpty() }
            } ?: originalSales.first().id).take(64)
            require(groupId.isNotBlank()) { "Identificador de pedido inválido." }

            val orderDayKey = originalSales.firstNotNullOfOrNull {
                it.dayKey.takeIf { k -> k.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) }
            } ?: currentVenezuelaDayKey()
            val orderSoldAt = originalSales.mapNotNull { it.soldAt }.minByOrNull { it.seconds }
                ?: FieldValue.serverTimestamp()

            val oldQtyByProduct = mutableMapOf<String, Long>()
            val titlesByProduct = mutableMapOf<String, String>()
            for (sale in originalSales) {
                if (sale.productId.isNotBlank()) {
                    oldQtyByProduct[sale.productId] = (oldQtyByProduct[sale.productId] ?: 0L) + sale.quantity
                    titlesByProduct.putIfAbsent(sale.productId, sale.productTitle)
                }
            }

            val newQtyByProduct = mutableMapOf<String, Long>()
            for (item in updatedItems) {
                require(item.quantity in 1..100_000) { "La cantidad debe ser al menos 1." }
                require(item.unitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }
                val existing = item.existingSale
                val prod = item.product
                val productId = existing?.productId ?: prod?.id.orEmpty()
                require(productId.isNotBlank()) { "Producto inválido en el pedido." }
                if (existing == null) {
                    require(prod != null && prod.title.trim().isNotEmpty()) { "Cada artículo nuevo debe tener un producto válido." }
                    titlesByProduct.putIfAbsent(productId, prod.title)
                }
                newQtyByProduct[productId] = (newQtyByProduct[productId] ?: 0L) + item.quantity.toLong()
            }

            val newRevenues = updatedItems.map { (it.unitSalePriceUsd * it.quantity).coerceIn(0.0, 100_000_000.0) }
            val allocations = allocatePaidAmounts(
                lineRevenues = newRevenues,
                isPaid = isPaid,
                totalPaidAmountUsd = totalPaidAmountUsd
            )

            val affectedProductIds = (oldQtyByProduct.keys + newQtyByProduct.keys)
                .filter { pid -> (newQtyByProduct[pid] ?: 0L) != (oldQtyByProduct[pid] ?: 0L) }
                .sorted()

            val keptExistingIds = updatedItems.mapNotNull { it.existingSale?.id?.takeIf(String::isNotBlank) }.toSet()
            val removedSales = originalSales.filter { it.id.isNotBlank() && it.id !in keptExistingIds }

            val userDoc = db.collection("users").document(uid)
            val productsCol = userDoc.collection("products")
            val salesCol = userDoc.collection("sales")

            db.runTransaction { transaction ->
                val resolvedStocks = mutableMapOf<DocumentReference, Long>()
                for (productId in affectedProductIds) {
                    val delta = (newQtyByProduct[productId] ?: 0L) - (oldQtyByProduct[productId] ?: 0L)
                    val prodRef = productsCol.document(productId)
                    val snap = transaction.get(prodRef)
                    if (!snap.exists()) {
                        if (delta > 0L) {
                            val label = titlesByProduct[productId] ?: "repuesto"
                            throw IllegalStateException("El repuesto \"$label\" ya no existe en el inventario.")
                        }
                        continue
                    }
                    val currentStock = snap.getLong("stock") ?: 0L
                    val nextStock = currentStock - delta
                    if (nextStock < 0L) {
                        val title = snap.getString("title") ?: titlesByProduct[productId] ?: "repuesto"
                        throw IllegalStateException("Stock insuficiente para \"$title\" (disponible: $currentStock).")
                    }
                    resolvedStocks[prodRef] = nextStock
                }

                for ((prodRef, nextStock) in resolvedStocks) {
                    transaction.update(
                        prodRef,
                        mapOf(
                            "stock" to nextStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                for (removed in removedSales) {
                    transaction.delete(salesCol.document(removed.id))
                }

                updatedItems.forEachIndexed { index, item ->
                    val existing = item.existingSale
                    val totalRevenue = newRevenues[index]
                    val proofForLine = if (index == 0) existingProof else null
                    val paidForLine = allocations[index]
                    if (existing != null && existing.id.isNotBlank()) {
                        val totalProfit = channel.calculateNetProfitUsd(
                            unitCostUsd = existing.unitCostUsd,
                            unitSalePriceUsd = item.unitSalePriceUsd,
                            quantity = item.quantity,
                            commissionRateOverride = effectiveRate
                        ).coerceIn(-100_000_000.0, 100_000_000.0)

                        val updateMap = mutableMapOf<String, Any>(
                            "quantity" to item.quantity,
                            "unitSalePriceUsd" to item.unitSalePriceUsd,
                            "totalRevenueUsd" to totalRevenue,
                            "totalProfitUsd" to totalProfit,
                            "channel" to channel.code,
                            "orderGroupId" to groupId,
                            "isPendingShipment" to isPendingShipment,
                            "wasShipped" to effectiveWasShipped,
                            "isPaid" to isPaid,
                            "customerName" to (cleanName ?: FieldValue.delete()),
                            "customerPhone" to (cleanPhone ?: FieldValue.delete()),
                            "customerNote" to (combinedNote ?: FieldValue.delete()),
                            "shippingCarrier" to (cleanCarrier ?: FieldValue.delete()),
                            "trackingNumber" to (cleanTracking ?: FieldValue.delete()),
                            "paymentMethod" to (cleanMethod ?: FieldValue.delete()),
                            "paidAmountUsd" to (paidForLine ?: FieldValue.delete()),
                            "commissionRate" to (effectiveRate ?: FieldValue.delete()),
                            "bsRateType" to (storedRateType ?: FieldValue.delete()),
                            "bsRateValue" to (storedRateValue ?: FieldValue.delete()),
                            "dispatchProofBase64" to (proofForLine ?: FieldValue.delete())
                        )
                        transaction.update(salesCol.document(existing.id), updateMap)
                    } else {
                        val prod = requireNotNull(item.product)
                        val totalProfit = channel.calculateNetProfitUsd(
                            unitCostUsd = prod.costUsd,
                            unitSalePriceUsd = item.unitSalePriceUsd,
                            quantity = item.quantity,
                            commissionRateOverride = effectiveRate
                        ).coerceIn(-100_000_000.0, 100_000_000.0)
                        val thumbUrl = prod.photoUrls.firstOrNull()?.takeIf { it.isNotBlank() }?.take(800)
                        val newSaleRef = salesCol.document()
                        val createMap = mapOf(
                            "userId" to uid,
                            "productId" to prod.id,
                            "productTitle" to prod.title.trim().take(160),
                            "productThumbUrl" to thumbUrl,
                            "quantity" to item.quantity,
                            "unitCostUsd" to prod.costUsd.coerceIn(0.0, 1_000_000.0),
                            "unitSalePriceUsd" to item.unitSalePriceUsd,
                            "totalRevenueUsd" to totalRevenue,
                            "totalProfitUsd" to totalProfit,
                            "channel" to channel.code,
                            "dayKey" to orderDayKey,
                            "customerNote" to combinedNote,
                            "customerName" to cleanName,
                            "customerPhone" to cleanPhone,
                            "orderGroupId" to groupId,
                            "isPendingShipment" to isPendingShipment,
                            "wasShipped" to effectiveWasShipped,
                            "isPaid" to isPaid,
                            "shippingCarrier" to cleanCarrier,
                            "trackingNumber" to cleanTracking,
                            "dispatchProofBase64" to proofForLine,
                            "paymentMethod" to cleanMethod,
                            "paidAmountUsd" to paidForLine,
                            "commissionRate" to effectiveRate,
                            "bsRateType" to storedRateType,
                            "bsRateValue" to storedRateValue,
                            "soldAt" to orderSoldAt
                        ).filterValues { it != null }
                        transaction.set(newSaleRef, createMap)
                    }
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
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
                    snapshot.documents.mapNotNull { it.toCollaboratorMemberFast() }
                        .sortedByDescending { it.joinedAt?.toDate()?.time ?: 0L }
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
                    snapshot.documents.mapNotNull { it.toWorkspaceInviteFast() }
                        .filter { it.status == "PENDING" }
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
                    snapshot.documents.mapNotNull { it.toWorkspaceInviteFast() }
                        .filter { it.status == "PENDING" && it.ownerUid != signedInUid }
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
                    snapshot.documents.mapNotNull { it.toJoinedWorkspaceFast() }
                        .sortedByDescending { it.joinedAt?.toDate()?.time ?: 0L }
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
            val cleanOwnerEmail = ownerEmail.trim().lowercase(Locale.US).ifBlank { "propietario@onestock.app" }.take(160)
            require(cleanCollabEmail != cleanOwnerEmail) {
                "No puedes invitarte a ti mismo."
            }
            val cleanOwnerName = ownerName.trim().ifBlank {
                cleanOwnerEmail.substringBefore("@").ifBlank { "Catálogo OneStock" }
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
            val invite = inviteSnap.toWorkspaceInviteFast()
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
                val currentCollabs = (doc.get("collaboratorUids") as? List<*>)
                    ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                val localPhotoIds = (doc.get("localPhotoIds") as? List<*>)
                    ?.mapNotNull { it as? String } ?: emptyList()
                if (currentCollabs != targetSet) {
                    pendingUpdates.add(
                        doc.reference to mapOf(
                            "collaboratorUids" to targetUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (localPhotoIds.isNotEmpty()) {
                    val photosSnap = doc.reference.collection("photos").get().await()
                    for (photoDoc in photosSnap.documents) {
                        val photoCollabs = (photoDoc.get("collaboratorUids") as? List<*>)
                            ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                        if (photoCollabs != targetSet) {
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

        fun allocatePaidAmounts(
            lineRevenues: List<Double>,
            isPaid: Boolean,
            totalPaidAmountUsd: Double?
        ): List<Double?> {
            if (lineRevenues.isEmpty()) return emptyList()
            if (isPaid || totalPaidAmountUsd == null) return List(lineRevenues.size) { null }
            val totalRevenue = lineRevenues.sumOf { it.coerceAtLeast(0.0) }
            val targetPaid = totalPaidAmountUsd.coerceIn(0.0, totalRevenue)
            if (targetPaid <= 0.0001 || totalRevenue <= 0.0001) return List(lineRevenues.size) { null }
            var remaining = targetPaid
            return lineRevenues.mapIndexed { idx, rev ->
                val safeRev = rev.coerceAtLeast(0.0)
                val share = if (idx == lineRevenues.lastIndex) {
                    remaining.coerceIn(0.0, safeRev)
                } else {
                    val raw = kotlin.math.round((targetPaid * (safeRev / totalRevenue)) * 100.0) / 100.0
                    raw.coerceIn(0.0, minOf(safeRev, remaining))
                }
                remaining = (remaining - share).coerceAtLeast(0.0)
                share
            }
        }
    }
}
