package com.example.data.local

import com.example.data.RepuestoDataSource
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocalRoomRepuestoRepository(
    private val dao: LocalRepuestoDao
) : RepuestoDataSource {

    override fun observeProducts(workspaceOwnerId: String): Flow<List<Product>> =
        dao.observeProducts().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getProductPhotosOnce(
        workspaceOwnerId: String,
        productId: String
    ): Result<List<ProductPhoto>> =
        try {
            val photos = dao.getPhotosForProduct(productId).map { it.toDomain() }
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override fun observeSales(workspaceOwnerId: String): Flow<List<SaleRecord>> =
        dao.observeSales().map { entities -> entities.map { it.toDomain() } }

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
        orderGroupId: String?
    ): Result<Unit> = try {
        require(product.id.isNotBlank()) { "Producto inválido." }
        require(quantity in 1..100_000) { "La cantidad vendida debe ser al menos 1." }
        require(finalUnitSalePriceUsd in 0.0..1_000_000.0) { "El precio de venta USD es inválido." }

        val now = System.currentTimeMillis()
        val totalRevenue = finalUnitSalePriceUsd * quantity
        val totalProfit = channel.calculateNetProfitUsd(
            unitCostUsd = product.costUsd,
            unitSalePriceUsd = finalUnitSalePriceUsd,
            quantity = quantity
        )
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
        isPendingShipment: Boolean
    ): Result<Unit> = try {
        val cleanIds = saleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isNotEmpty()) {
            dao.updateSalesPendingShipment(cleanIds, isPendingShipment)
        }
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
