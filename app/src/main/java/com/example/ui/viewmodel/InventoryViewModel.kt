package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RepuestoDataSource
import com.example.data.ai.PartLabelAiAnalyzer
import com.example.data.importer.MercadoLibreImporter
import com.example.data.model.AiLabelSuggestion
import com.example.data.model.ImportedMlProduct
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CatalogFilter(val label: String) {
    ALL("Todos"),
    IN_STOCK("Disponibles"),
    LOW_STOCK("Stock bajo"),
    OUT_OF_STOCK("Agotados")
}

data class CatalogSummary(
    val totalProducts: Int = 0,
    val totalUnits: Long = 0L,
    val totalCostValueUsd: Double = 0.0,
    val totalSaleValueUsd: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0
)

sealed interface MlImportState {
    data object Idle : MlImportState
    data object Loading : MlImportState
    data class Success(val result: ImportedMlProduct) : MlImportState
    data class Error(val message: String) : MlImportState
}

sealed interface AiScanState {
    data object Idle : AiScanState
    data class Loading(val capturedUri: Uri) : AiScanState
    data class Success(val suggestion: AiLabelSuggestion, val capturedUri: Uri) : AiScanState
    data class Error(val message: String, val capturedUri: Uri? = null) : AiScanState
}

class InventoryViewModel(
    private val repository: RepuestoDataSource,
    private val mlImporter: MercadoLibreImporter,
    val currentUserId: String,
    private val labelAnalyzer: PartLabelAiAnalyzer = PartLabelAiAnalyzer()
) : ViewModel() {

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing products", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "No se pudo cargar el inventario."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(CatalogFilter.ALL)
    val selectedFilter: StateFlow<CatalogFilter> = _selectedFilter.asStateFlow()

    val filteredProducts: StateFlow<List<Product>> = combine(
        productsState,
        _searchQuery,
        _selectedFilter
    ) { state, query, filter ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim().lowercase()
        items.filter { product ->
            val matchesQuery = q.isEmpty() ||
                product.title.lowercase().contains(q) ||
                product.sku.lowercase().contains(q) ||
                product.vehicleCompatibility.lowercase().contains(q) ||
                product.description.lowercase().contains(q)

            val matchesFilter = when (filter) {
                CatalogFilter.ALL -> true
                CatalogFilter.IN_STOCK -> product.stock > 0L
                CatalogFilter.LOW_STOCK -> product.isLowStock
                CatalogFilter.OUT_OF_STOCK -> product.isOutOfStock
            }
            matchesQuery && matchesFilter
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val catalogSummary: StateFlow<CatalogSummary> = productsState.map { state ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        CatalogSummary(
            totalProducts = items.size,
            totalUnits = items.sumOf { it.stock.coerceAtLeast(0L) },
            totalCostValueUsd = items.sumOf { it.costUsd * it.stock.coerceAtLeast(0L) },
            totalSaleValueUsd = items.sumOf { it.salePriceUsd * it.stock.coerceAtLeast(0L) },
            lowStockCount = items.count { it.isLowStock },
            outOfStockCount = items.count { it.isOutOfStock }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CatalogSummary()
    )

    // Cache of local Base64 photos keyed by productId for grid thumbnails and detail screens
    private val _localPhotosByProduct = MutableStateFlow<Map<String, List<ProductPhoto>>>(emptyMap())
    val localPhotosByProduct: StateFlow<Map<String, List<ProductPhoto>>> = _localPhotosByProduct.asStateFlow()

    private val fetchingPhotoIds = mutableSetOf<String>()

    private val _importState = MutableStateFlow<MlImportState>(MlImportState.Idle)
    val importState: StateFlow<MlImportState> = _importState.asStateFlow()

    private val _aiScanState = MutableStateFlow<AiScanState>(AiScanState.Idle)
    val aiScanState: StateFlow<AiScanState> = _aiScanState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: CatalogFilter) {
        _selectedFilter.value = filter
    }

    fun ensureLocalPhotosLoaded(product: Product) {
        if (product.id.isBlank() || product.localPhotoIds.isEmpty()) return
        val cached = _localPhotosByProduct.value[product.id]
        val cachedIds = cached?.map { it.id }?.toSet() ?: emptySet()
        if (cached != null && product.localPhotoIds.all { it in cachedIds }) return
        if (!fetchingPhotoIds.add(product.id)) return

        viewModelScope.launch {
            try {
                val res = repository.getProductPhotosOnce(currentUserId, product.id)
                res.onSuccess { photos ->
                    _localPhotosByProduct.update { map ->
                        map + (product.id to photos)
                    }
                }
            } finally {
                fetchingPhotoIds.remove(product.id)
            }
        }
    }

    fun importFromMercadoLibre(url: String) {
        viewModelScope.launch {
            _importState.value = MlImportState.Loading
            val result = mlImporter.importFromUrl(url)
            _importState.value = result.fold(
                onSuccess = { MlImportState.Success(it) },
                onFailure = { MlImportState.Error(it.message ?: "No se pudo importar la publicación.") }
            )
        }
    }

    fun resetImportState() {
        _importState.value = MlImportState.Idle
    }

    fun analyzeLabelPhoto(context: Context, imageUri: Uri) {
        viewModelScope.launch {
            _aiScanState.value = AiScanState.Loading(imageUri)
            var bitmap: android.graphics.Bitmap? = null
            try {
                bitmap = ShareListingHelper.decodeUprightBitmapFromUri(context, imageUri, maxSide = 1280)
                if (bitmap == null) {
                    _aiScanState.value = AiScanState.Error(
                        message = "No se pudo leer la foto capturada. Intenta tomarla nuevamente.",
                        capturedUri = imageUri
                    )
                    return@launch
                }

                val aiResult = labelAnalyzer.analyzeLabelBitmap(bitmap)
                val marketLookup = mlImporter.searchReferenceData(
                    sku = aiResult.sku,
                    queries = aiResult.searchQueries
                )
                val finalPrice = if (aiResult.suggestedPriceUsd > 0.0) {
                    aiResult.suggestedPriceUsd
                } else {
                    marketLookup.medianUsdPrice ?: 0.0
                }
                val enriched = aiResult.copy(
                    suggestedPriceUsd = finalPrice,
                    suggestedPhotoUrls = marketLookup.photoUrls,
                    mlPriceReferenceNote = marketLookup.priceReferenceNote
                )
                _aiScanState.value = AiScanState.Success(enriched, imageUri)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI label analysis timed out", e)
                _aiScanState.value = AiScanState.Error(
                    message = "El análisis de IA tardó demasiado. Verifica tu conexión e inténtalo de nuevo.",
                    capturedUri = imageUri
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI label analysis failed", e)
                _aiScanState.value = AiScanState.Error(
                    message = e.localizedMessage ?: "No se pudo analizar la etiqueta con IA.",
                    capturedUri = imageUri
                )
            } finally {
                bitmap?.recycle()
            }
        }
    }

    fun resetAiScanState() {
        _aiScanState.value = AiScanState.Idle
    }

    fun saveProduct(
        context: Context,
        existingProduct: Product?,
        draft: ProductDraft,
        existingLocalPhotoIdsToKeep: List<String>,
        newPickedUris: List<Uri>,
        removedLocalPhotoIds: List<String>,
        onSuccess: (String) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val compressedBase64List = newPickedUris.mapNotNull { uri ->
                    ShareListingHelper.compressUriToBase64(context, uri)
                }
                val result = repository.saveProduct(
                    userId = currentUserId,
                    existingProduct = existingProduct,
                    draft = draft,
                    existingLocalPhotoIdsToKeep = existingLocalPhotoIdsToKeep,
                    newLocalPhotosBase64 = compressedBase64List,
                    removedLocalPhotoIds = removedLocalPhotoIds
                )
                result.fold(
                    onSuccess = { savedId ->
                        // Force refresh cached photos for this product
                        _localPhotosByProduct.update { it - savedId }
                        _snackbarEvents.tryEmit(
                            if (existingProduct == null) "Repuesto guardado en tu inventario."
                            else "Repuesto actualizado."
                        )
                        onSuccess(savedId)
                    },
                    onFailure = { err ->
                        _snackbarEvents.tryEmit(err.message ?: "Error al guardar el repuesto.")
                    }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun adjustStock(product: Product, delta: Long) {
        val nextStock = (product.stock + delta).coerceAtLeast(0L)
        if (nextStock == product.stock) return
        viewModelScope.launch {
            repository.adjustStock(currentUserId, product.id, nextStock).onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "No se pudo actualizar el stock.")
            }
        }
    }

    fun deleteProduct(product: Product, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                repository.deleteProduct(currentUserId, product.id, product.localPhotoIds).fold(
                    onSuccess = {
                        _localPhotosByProduct.update { it - product.id }
                        _snackbarEvents.tryEmit("Repuesto eliminado.")
                        onDeleted()
                    },
                    onFailure = { err ->
                        _snackbarEvents.tryEmit(err.message ?: "No se pudo eliminar el repuesto.")
                    }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun recordSale(
        product: Product,
        quantity: Int,
        finalUnitPriceUsd: Double,
        channel: SaleChannel,
        customerNote: String?,
        onSold: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                repository.recordSale(
                    userId = currentUserId,
                    product = product,
                    quantity = quantity,
                    finalUnitSalePriceUsd = finalUnitPriceUsd,
                    channel = channel,
                    customerNote = customerNote
                ).fold(
                    onSuccess = {
                        val profit = (finalUnitPriceUsd - product.costUsd) * quantity
                        _snackbarEvents.tryEmit(
                            "Venta registrada: +${ShareListingHelper.formatUsd(profit)} USD de ganancia"
                        )
                        onSold()
                    },
                    onFailure = { err ->
                        _snackbarEvents.tryEmit(err.message ?: "No se pudo registrar la venta.")
                    }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun shareProduct(
        context: Context,
        product: Product,
        selectedRemoteUrls: List<String> = product.photoUrls,
        selectedLocalIds: List<String> = product.localPhotoIds,
        includeLinks: Boolean = false
    ) {
        if (_isSharing.value) return
        viewModelScope.launch {
            _isSharing.value = true
            try {
                val localPhotos = if (selectedLocalIds.isNotEmpty()) {
                    _localPhotosByProduct.value[product.id]
                        ?: repository.getProductPhotosOnce(currentUserId, product.id).getOrDefault(emptyList())
                            .also { fetched ->
                                _localPhotosByProduct.update { it + (product.id to fetched) }
                            }
                } else {
                    emptyList()
                }

                ShareListingHelper.shareListingWithCustomer(
                    context = context,
                    product = product,
                    localPhotos = localPhotos,
                    selectedRemoteUrls = selectedRemoteUrls,
                    selectedLocalPhotoIds = selectedLocalIds,
                    includeLinks = includeLinks
                ).onFailure {
                    _snackbarEvents.tryEmit("No se pudo abrir el menú para compartir.")
                }
            } finally {
                _isSharing.value = false
            }
        }
    }

    fun copyListingText(context: Context, product: Product, includeLinks: Boolean = false) {
        ShareListingHelper.copyListingToClipboard(context, product, includeLinks)
        _snackbarEvents.tryEmit("Ficha copiada al portapapeles.")
    }

    private companion object {
        const val TAG = "InventoryVM"
    }
}
