package com.example.data.local

import com.example.data.RepuestoDataSource
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.BusinessProfile
import com.example.data.model.ExpenseRecord
import com.example.data.model.OrderLineEditInput
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalRoomRepuestoRepository(
    private val dao: LocalRepuestoDao
) : RepuestoDataSource {

    override fun observeProducts(workspaceOwnerId: String): Flow<List<Product>> =
        dao.observeProducts()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    override fun observeDocuments(workspaceOwnerId: String): Flow<List<BusinessDocumentRecord>> =
        dao.observeDocuments()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    override suspend fun saveDocument(
        workspaceOwnerId: String,
        document: BusinessDocumentRecord
    ): Result<String> = try {
        val docId = document.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.upsertDocument(
            LocalBusinessDocumentEntity(
                id = docId,
                type = document.type,
                sequenceNumber = document.sequenceNumber.coerceAtLeast(1L),
                docNumber = document.docNumber.trim().take(32),
                dateText = document.dateText.trim().take(80),
                customerName = document.customerName.trim().take(120),
                customerAddress = document.customerAddress.trim().take(240),
                customerPhone = document.customerPhone.trim().take(40),
                customerTaxId = document.customerTaxId.trim().take(40),
                itemsEncoded = document.itemsEncoded.take(40_000),
                discountUsd = document.discountUsd.coerceIn(0.0, 1_000_000.0),
                totalUsd = document.totalUsd.coerceIn(0.0, 100_000_000.0),
                note = document.note.trim().take(1000),
                status = if (document.status == BusinessDocumentRecord.STATUS_CONVERTED) {
                    BusinessDocumentRecord.STATUS_CONVERTED
                } else {
                    BusinessDocumentRecord.STATUS_ACTIVE
                },
                createdAtMillis = document.createdAt?.toDate()?.time ?: now
            )
        )
        Result.success(docId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateDocumentStatus(
        workspaceOwnerId: String,
        documentId: String,
        status: String
    ): Result<Unit> = try {
        if (documentId.isNotBlank()) {
            dao.updateDocumentStatus(documentId, status)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteDocument(
        workspaceOwnerId: String,
        documentId: String
    ): Result<Unit> = try {
        if (documentId.isNotBlank()) {
            dao.deleteDocumentById(documentId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeExpenses(workspaceOwnerId: String): Flow<List<ExpenseRecord>> =
        dao.observeExpenses()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    override suspend fun saveExpense(
        workspaceOwnerId: String,
        expense: ExpenseRecord
    ): Result<String> = try {
        val cleanTitle = expense.title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "Ingresa una descripción para el gasto." }
        require(expense.amountUsd in 0.01..1_000_000.0) { "El monto del gasto debe ser mayor a 0." }
        val id = expense.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.upsertExpense(
            LocalExpenseEntity(
                id = id,
                title = cleanTitle,
                category = expense.category.trim().ifBlank { "Otro" }.take(40),
                amountUsd = expense.amountUsd,
                dayKey = expense.dayKey.takeIf { it.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) }
                    ?: RepuestoRepository.currentVenezuelaDayKey(),
                note = expense.note?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                createdAtMillis = expense.createdAt?.toDate()?.time ?: now
            )
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteExpense(
        workspaceOwnerId: String,
        expenseId: String
    ): Result<Unit> = try {
        if (expenseId.isNotBlank()) {
            dao.deleteExpenseById(expenseId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeBusinessProfile(workspaceOwnerId: String): Flow<BusinessProfile> =
        dao.observeBusinessProfile()
            .map { it?.toDomain() ?: BusinessProfile.DEFAULT }
            .flowOn(Dispatchers.Default)

    override suspend fun saveBusinessProfile(
        workspaceOwnerId: String,
        profile: BusinessProfile
    ): Result<Unit> = try {
        dao.upsertBusinessProfile(
            LocalBusinessProfileEntity(
                id = BusinessProfile.DOC_ID,
                companyName = profile.displayCompanyName.take(120),
                taxId = profile.taxId.trim().take(40),
                phone = profile.phone.trim().take(40),
                email = profile.email.trim().take(120),
                socialHandle = profile.socialHandle.trim().take(60),
                city = profile.displayCity.take(60),
                defaultQuotationNote = profile.defaultQuotationNote.trim().take(500),
                defaultDeliveryNote = profile.defaultDeliveryNote.trim().take(500),
                logoBase64 = profile.logoBase64?.takeIf { it.isNotBlank() && it.length <= 280_000 },
                mlCommissionPercent = profile.mlCommissionPercent.coerceIn(0.0, 100.0),
                pagoMovilInfo = profile.pagoMovilInfo.trim().take(300),
                bankAccountInfo = profile.bankAccountInfo.trim().take(300),
                binanceInfo = profile.binanceInfo.trim().take(300),
                savedMapsUrl = profile.savedMapsUrl.trim().take(500),
                savedLocationLabel = profile.savedLocationLabel.trim().take(80),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun getProductPhotosOnce(
        workspaceOwnerId: String,
        productId: String
    ): Result<List<ProductPhoto>> =
        try {
            val photos = withContext(Dispatchers.IO) {
                dao.getPhotosForProduct(productId).map { it.toDomain() }
            }
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override suspend fun getProductThumbnailOnce(
        workspaceOwnerId: String,
        productId: String,
        preferredPhotoId: String?
    ): Result<ProductPhoto?> =
        try {
            val photo = withContext(Dispatchers.IO) {
                dao.getFirstPhotoForProduct(productId)?.toDomain()
            }
            Result.success(photo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override fun observeSales(workspaceOwnerId: String): Flow<List<SaleRecord>> =
        dao.observeSales()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    override suspend fun saveProduct(
        workspaceOwnerId: String,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newLocalPhotosBase64: List<String>,
        removedLocalPhotoIds: List<String>,
        ownerCollaboratorUids: List<String>
    ): Result<String> = try {
        val cleanTitle = draft.title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "El título del repuesto es obligatorio." }
        require(draft.costUsd in 0.0..1_000_000.0) { "El costo en USD debe ser mayor o igual a 0." }
        require(draft.salePriceUsd in 0.0..1_000_000.0) { "El precio de venta en USD debe ser mayor o igual a 0." }
        require(draft.stock in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }

        val now = System.currentTimeMillis()
        val productId = existingProduct?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val existingCreatedAt = existingProduct?.createdAt?.toDate()?.time ?: now

        val maxLocalAllowed = 6
        val keptIds = existingLocalPhotoIdsToKeep.take(maxLocalAllowed)
        val slotsLeft = (maxLocalAllowed - keptIds.size).coerceAtLeast(0)
        val newPhotos = newLocalPhotosBase64.take(slotsLeft).mapIndexed { index, base64 ->
            LocalProductPhotoEntity(
                id = UUID.randomUUID().toString(),
                productId = productId,
                imageBase64 = base64,
                orderIndex = (keptIds.size + index).toLong(),
                createdAtMillis = now
            )
        }
        val finalLocalIds = (keptIds + newPhotos.map { it.id }).take(maxLocalAllowed)

        val allowedChannels = setOf(SaleChannel.ML.code, SaleChannel.FB.code, SaleChannel.DIRECT.code)
        val cleanChannels = draft.channels.filter { it in allowedChannels }.distinct().take(5)
        val cleanPhotoUrls = draft.photoUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        val entity = LocalProductEntity(
            id = productId,
            title = cleanTitle,
            description = draft.description.trim().take(5000),
            sku = draft.sku.trim().take(60),
            vehicleCompatibility = draft.vehicleCompatibility.trim().take(200),
            warehouseLocation = draft.warehouseLocation.trim().take(120),
            costUsd = draft.costUsd,
            salePriceUsd = draft.salePriceUsd,
            stock = draft.stock,
            lowStockThreshold = draft.lowStockThreshold,
            channelsJoined = cleanChannels.joinToString(","),
            photoUrlsJoined = cleanPhotoUrls.joinToString("\n"),
            localPhotoIdsJoined = finalLocalIds.joinToString(","),
            mlUrl = draft.mlUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
            fbUrl = draft.fbUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
            mlItemId = draft.mlItemId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
            createdAtMillis = existingCreatedAt,
            updatedAtMillis = now
        )

        dao.saveProductWithPhotos(entity, newPhotos, removedLocalPhotoIds.filter { it.isNotBlank() })
        Result.success(productId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun saveProductsBatch(
        workspaceOwnerId: String,
        drafts: List<ProductDraft>,
        ownerCollaboratorUids: List<String>,
        onProgress: ((saved: Int, total: Int) -> Unit)?
    ): Result<List<String>> = try {
        if (drafts.isEmpty()) {
            Result.success(emptyList())
        } else {
            val allowedChannels = setOf(SaleChannel.ML.code, SaleChannel.FB.code, SaleChannel.DIRECT.code)
            val baseTime = System.currentTimeMillis()
            val entities = drafts.mapIndexed { index, draft ->
                val cleanTitle = draft.title.trim().take(160)
                require(cleanTitle.isNotEmpty()) { "Cada publicación debe tener título." }
                require(draft.costUsd in 0.0..1_000_000.0) { "El costo en USD debe ser mayor o igual a 0." }
                require(draft.salePriceUsd in 0.0..1_000_000.0) { "El precio de venta en USD debe ser mayor o igual a 0." }
                require(draft.stock in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }
                val cleanChannels = draft.channels.filter { it in allowedChannels }.distinct().take(5)
                val cleanPhotoUrls = draft.photoUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val stamp = baseTime + index
                LocalProductEntity(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    description = draft.description.trim().take(5000),
                    sku = draft.sku.trim().take(60),
                    vehicleCompatibility = draft.vehicleCompatibility.trim().take(200),
                    warehouseLocation = draft.warehouseLocation.trim().take(120),
                    costUsd = draft.costUsd,
                    salePriceUsd = draft.salePriceUsd,
                    stock = draft.stock,
                    lowStockThreshold = draft.lowStockThreshold,
                    channelsJoined = cleanChannels.joinToString(","),
                    photoUrlsJoined = cleanPhotoUrls.joinToString("\n"),
                    localPhotoIdsJoined = "",
                    mlUrl = draft.mlUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                    fbUrl = draft.fbUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                    mlItemId = draft.mlItemId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
                    createdAtMillis = stamp,
                    updatedAtMillis = stamp
                )
            }
            var idx = 0
            while (idx < entities.size) {
                val end = (idx + 250).coerceAtMost(entities.size)
                dao.upsertProducts(entities.subList(idx, end))
                idx = end
                onProgress?.invoke(idx, entities.size)
            }
            Result.success(entities.map { it.id })
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun adjustStock(
        workspaceOwnerId: String,
        productId: String,
        newStock: Long
    ): Result<Unit> =
        try {
            require(productId.isNotBlank()) { "ID de producto inválido." }
            require(newStock in 0L..1_000_000L) { "El stock debe ser >= 0." }
            dao.updateStock(productId, newStock, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override suspend fun deleteProduct(
        workspaceOwnerId: String,
        productId: String,
        localPhotoIds: List<String>
    ): Result<Unit> = try {
        require(productId.isNotBlank()) { "ID de producto inválido." }
        dao.deleteProductWithPhotos(productId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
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
    ): Result<Unit> = try {
        require(product.id.isNotBlank()) { "Producto inválido." }
        require(quantity in 1..100_000) { "La cantidad vendida debe ser al menos 1." }
        require(finalUnitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }

        val now = System.currentTimeMillis()
        val effectiveRate = if (channel == SaleChannel.ML) {
            (commissionRate ?: SaleChannel.ML_COMMISSION_RATE).coerceIn(0.0, 1.0)
        } else {
            null
        }
        val cleanRateType = bsRateType?.trim()?.uppercase()?.takeIf { it == "EUR" || it == "USDT" }
        val cleanRateValue = bsRateValue?.takeIf { it.isFinite() && it > 0.0 && it <= 10_000_000.0 }
        val totalRevenue = finalUnitSalePriceUsd * quantity
        val totalProfit = channel.calculateNetProfitUsd(
            unitCostUsd = product.costUsd,
            unitSalePriceUsd = finalUnitSalePriceUsd,
            quantity = quantity,
            commissionRateOverride = effectiveRate
        )
        val cleanPaidAmount = if (isPaid) null else paidAmountUsd?.coerceIn(0.0, totalRevenue)
        val saleEntity = LocalSaleEntity(
            id = UUID.randomUUID().toString(),
            productId = product.id,
            productTitle = product.title.take(160),
            productThumbUrl = product.photoUrls.firstOrNull()?.takeIf { it.isNotBlank() },
            quantity = quantity.toLong(),
            unitCostUsd = product.costUsd,
            unitSalePriceUsd = finalUnitSalePriceUsd,
            totalRevenueUsd = totalRevenue,
            totalProfitUsd = totalProfit,
            channel = channel.code,
            dayKey = RepuestoRepository.currentVenezuelaDayKey(),
            customerNote = customerNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            customerName = customerName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            customerPhone = customerPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            orderGroupId = orderGroupId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
            isPendingShipment = isPendingShipment,
            wasShipped = false,
            isPaid = isPaid,
            shippingCarrier = shippingCarrier?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
            trackingNumber = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            paymentMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            paidAmountUsd = cleanPaidAmount,
            commissionRate = effectiveRate,
            bsRateType = if (cleanRateValue != null) cleanRateType else null,
            bsRateValue = if (cleanRateType != null) cleanRateValue else null,
            soldAtMillis = now
        )
        dao.recordSaleAtomic(saleEntity)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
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
    ): Result<Unit> = try {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isNotEmpty()) {
            val effectiveWasShipped = if (isPendingShipment) false else wasShipped
            if (updateShipmentDetails) {
                val cleanCarrier = shippingCarrier?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
                val cleanTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
                dao.updateSalesShipmentMetadata(
                    saleIds = cleanIds,
                    pending = isPendingShipment,
                    wasShipped = effectiveWasShipped,
                    carrier = cleanCarrier,
                    tracking = cleanTracking
                )
                val cleanProof = dispatchProofBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 }
                if (cleanProof != null) {
                    dao.updateSaleDispatchProof(cleanIds.first(), cleanProof)
                }
            } else {
                dao.updateSalesPendingShipment(cleanIds, isPendingShipment, effectiveWasShipped)
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateSalesPaidStatus(
        workspaceOwnerId: String,
        saleIds: List<String>,
        isPaid: Boolean
    ): Result<Unit> = try {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isNotEmpty()) {
            dao.updateSalesPaidStatus(cleanIds, isPaid)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateSalesPaymentDetails(
        workspaceOwnerId: String,
        originalSales: List<SaleRecord>,
        isPaid: Boolean,
        totalPaidAmountUsd: Double?,
        paymentMethod: String?
    ): Result<Unit> = try {
        if (originalSales.isNotEmpty()) {
            val cleanMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val allocations = RepuestoRepository.allocatePaidAmounts(
                lineRevenues = originalSales.map { it.totalRevenueUsd },
                isPaid = isPaid,
                totalPaidAmountUsd = totalPaidAmountUsd
            )
            originalSales.forEachIndexed { index, sale ->
                if (sale.id.isNotBlank()) {
                    dao.updateSalePaymentLine(
                        saleId = sale.id,
                        paid = isPaid,
                        paidAmountUsd = allocations[index],
                        paymentMethod = cleanMethod
                    )
                }
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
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
    ): Result<Unit> = try {
        val effectiveWasShipped = if (isPendingShipment) false else wasShipped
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
        val orderDayKey = originalSales.firstNotNullOfOrNull {
            it.dayKey.takeIf { k -> k.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")) }
        } ?: RepuestoRepository.currentVenezuelaDayKey()
        val now = System.currentTimeMillis()
        val orderSoldAtMillis = originalSales.mapNotNull { it.soldAt?.toDate()?.time }.minOrNull() ?: now

        val oldQtyByProduct = mutableMapOf<String, Long>()
        val titlesByProduct = mutableMapOf<String, String>()
        for (sale in originalSales) {
            if (sale.productId.isNotBlank()) {
                oldQtyByProduct[sale.productId] = (oldQtyByProduct[sale.productId] ?: 0L) + sale.quantity
                titlesByProduct.putIfAbsent(sale.productId, sale.productTitle)
            }
        }

        val newRevenues = updatedItems.map { it.unitSalePriceUsd * it.quantity }
        val allocations = RepuestoRepository.allocatePaidAmounts(
            lineRevenues = newRevenues,
            isPaid = isPaid,
            totalPaidAmountUsd = totalPaidAmountUsd
        )

        val newQtyByProduct = mutableMapOf<String, Long>()
        val upsertedSales = updatedItems.mapIndexed { index, item ->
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

            val unitCost = existing?.unitCostUsd ?: requireNotNull(prod).costUsd
            val totalRevenue = newRevenues[index]
            val totalProfit = channel.calculateNetProfitUsd(
                unitCostUsd = unitCost,
                unitSalePriceUsd = item.unitSalePriceUsd,
                quantity = item.quantity,
                commissionRateOverride = effectiveRate
            )
            LocalSaleEntity(
                id = existing?.id?.takeIf(String::isNotBlank) ?: UUID.randomUUID().toString(),
                productId = productId,
                productTitle = existing?.productTitle ?: requireNotNull(prod).title.trim().take(160),
                productThumbUrl = existing?.productThumbUrl
                    ?: prod?.photoUrls?.firstOrNull()?.takeIf { it.isNotBlank() },
                quantity = item.quantity.toLong(),
                unitCostUsd = unitCost,
                unitSalePriceUsd = item.unitSalePriceUsd,
                totalRevenueUsd = totalRevenue,
                totalProfitUsd = totalProfit,
                channel = channel.code,
                dayKey = existing?.dayKey?.takeIf(String::isNotBlank) ?: orderDayKey,
                customerNote = combinedNote,
                customerName = cleanName,
                customerPhone = cleanPhone,
                orderGroupId = groupId,
                isPendingShipment = isPendingShipment,
                wasShipped = effectiveWasShipped,
                isPaid = isPaid,
                shippingCarrier = cleanCarrier,
                trackingNumber = cleanTracking,
                dispatchProofBase64 = if (index == 0) existingProof else null,
                paymentMethod = cleanMethod,
                paidAmountUsd = allocations[index],
                commissionRate = effectiveRate,
                bsRateType = storedRateType,
                bsRateValue = storedRateValue,
                soldAtMillis = existing?.soldAt?.toDate()?.time ?: orderSoldAtMillis
            )
        }

        val deltas = (oldQtyByProduct.keys + newQtyByProduct.keys).associateWith { pid ->
            (newQtyByProduct[pid] ?: 0L) - (oldQtyByProduct[pid] ?: 0L)
        }
        val keptIds = updatedItems.mapNotNull { it.existingSale?.id?.takeIf(String::isNotBlank) }.toSet()
        val removedIds = originalSales.map { it.id }.filter { it.isNotBlank() && it !in keptIds }

        dao.updateSaleOrderAtomic(
            stockDeltasByProductId = deltas,
            productTitlesById = titlesByProduct,
            removedSaleIds = removedIds,
            upsertedSales = upsertedSales
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun voidSale(workspaceOwnerId: String, sale: SaleRecord): Result<Unit> = try {
        require(sale.id.isNotBlank()) { "Registro de venta inválido." }
        dao.voidSaleAtomic(sale.id, sale.productId, sale.quantity)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
