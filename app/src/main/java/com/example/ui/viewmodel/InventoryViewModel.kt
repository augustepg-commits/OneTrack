package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RepuestoDataSource
import com.example.data.ai.GeminiDeveloperApiClient
import com.example.data.ai.PartLabelAiAnalyzer
import com.example.data.ai.PhotoStudioProcessor
import com.example.data.ai.UserGeminiKeyStore
import com.example.data.importer.CatalogFileImporter
import com.example.data.importer.MercadoLibreImporter
import com.example.data.importer.MlBrowserInteractionRequiredException
import com.example.data.importer.MlWebViewExtractor
import com.example.data.importer.MlWebViewOutcome
import com.example.data.model.AiLabelSuggestion
import com.example.data.model.ImportedMlProduct
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.UiState
import com.example.data.share.PortableCatalogGenerator
import com.example.data.share.ShareListingHelper
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID

enum class CatalogFilter(val label: String) {
    ALL("Todos"),
    IN_STOCK("Disponibles"),
    LOW_STOCK("Stock bajo"),
    LAST_UNIT("Última unidad"),
    OUT_OF_STOCK("Agotados")
}

enum class CatalogTypeFilter(val label: String) {
    ALL("Todos"),
    MERCADO_LIBRE("Mercado Libre"),
    FACEBOOK("Facebook"),
    DIRECT("Directo / Manual"),
    WITH_LOCATION("Con ubicación"),
    WITHOUT_LOCATION("Sin ubicación"),
    WITH_PHOTOS("Con fotos"),
    WITHOUT_PHOTOS("Sin fotos")
}

enum class CatalogQuantityFilter(val label: String) {
    ANY("Todas"),
    ONE_TO_FIVE("1 a 5 uds"),
    SIX_TO_TWENTY("6 a 20 uds"),
    OVER_TWENTY("Más de 20 uds"),
    ZERO("0 uds")
}

enum class CatalogSortOrder(val label: String) {
    RECENT("Más recientes"),
    STOCK_DESC("Mayor cantidad"),
    STOCK_ASC("Menor cantidad"),
    PRICE_DESC("Mayor precio"),
    PRICE_ASC("Menor precio"),
    SOLD_DESC("Más unidades vendidas"),
    SOLD_ASC("Menos unidades vendidas"),
    TITLE_ASC("Nombre A-Z")
}

data class CatalogFilterState(
    val availability: CatalogFilter = CatalogFilter.ALL,
    val type: CatalogTypeFilter = CatalogTypeFilter.ALL,
    val quantity: CatalogQuantityFilter = CatalogQuantityFilter.ANY,
    val sortOrder: CatalogSortOrder = CatalogSortOrder.RECENT
) {
    val activeCount: Int
        get() = listOf(
            availability != CatalogFilter.ALL,
            type != CatalogTypeFilter.ALL,
            quantity != CatalogQuantityFilter.ANY,
            sortOrder != CatalogSortOrder.RECENT
        ).count { it }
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
    data class Loading(val isScreenshot: Boolean = false) : MlImportState
    data class Success(val result: ImportedMlProduct, val croppedPhotoUri: Uri? = null) : MlImportState
    data class Challenge(val url: String, val message: String) : MlImportState
    data class Error(val message: String, val fallbackUrl: String? = null) : MlImportState
}

sealed interface PhotoStudioState {
    data object Idle : PhotoStudioState
    data class Processing(val isAiMode: Boolean) : PhotoStudioState
    data class Success(val enhancedUri: Uri, val usedAi: Boolean) : PhotoStudioState
    data class Error(val message: String) : PhotoStudioState
}

sealed interface GeminiKeyUiState {
    data object Idle : GeminiKeyUiState
    data object Validating : GeminiKeyUiState
    data class Saved(val message: String) : GeminiKeyUiState
    data class Error(val message: String) : GeminiKeyUiState
}

enum class BatchItemStatus {
    PENDING,
    EXTRACTING,
    READY,
    NEEDS_BROWSER,
    FAILED
}

data class BatchPublicationItem(
    val id: String = UUID.randomUUID().toString(),
    val sourceUrl: String = "",
    val status: BatchItemStatus = BatchItemStatus.READY,
    val statusNote: String? = null,
    val title: String = "",
    val description: String = "",
    val sku: String = "",
    val vehicleCompatibility: String = "",
    val warehouseLocation: String = "",
    val costUsdText: String = "",
    val salePriceUsdText: String = "",
    val stockText: String = "1",
    val lowStockThresholdText: String = "2",
    val photoUrls: List<String> = emptyList(),
    val mlUrl: String? = null,
    val mlItemId: String? = null,
    val isSelected: Boolean = true
)

data class BatchImportUiState(
    val items: List<BatchPublicationItem> = emptyList(),
    val isExtracting: Boolean = false,
    val extractedCount: Int = 0,
    val extractTotalCount: Int = 0,
    val isSavingBatch: Boolean = false,
    val savedCount: Int = 0,
    val saveTotalCount: Int = 0
)

class InventoryViewModel(
    private val repository: RepuestoDataSource,
    private val mlImporter: MercadoLibreImporter,
    val signedInUserId: String,
    val workspaceOwnerId: String = signedInUserId,
    private val ownerCollaboratorUidsProvider: () -> List<String> = { emptyList() },
    appContext: Context? = null,
    private val devApiClient: GeminiDeveloperApiClient = GeminiDeveloperApiClient(),
    labelAnalyzerOverride: PartLabelAiAnalyzer? = null,
    photoStudioProcessorOverride: PhotoStudioProcessor? = null
) : ViewModel() {

    val isOwnerWorkspace: Boolean = signedInUserId == workspaceOwnerId

    private val appCtx: Context? = appContext?.applicationContext

    @Volatile
    private var activeUserGeminiKey: String? = appContext?.let {
        UserGeminiKeyStore.getApiKey(it, signedInUserId)
    }

    private val labelAnalyzer: PartLabelAiAnalyzer = labelAnalyzerOverride
        ?: PartLabelAiAnalyzer(
            userApiKeyProvider = { activeUserGeminiKey },
            devApiClient = devApiClient
        )

    private val photoStudioProcessor: PhotoStudioProcessor = photoStudioProcessorOverride
        ?: PhotoStudioProcessor(
            userApiKeyProvider = { activeUserGeminiKey },
            devApiClient = devApiClient
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(workspaceOwnerId)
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

    private val _filterState = MutableStateFlow(CatalogFilterState())
    val filterState: StateFlow<CatalogFilterState> = _filterState.asStateFlow()

    private val _soldUnitsByProduct = MutableStateFlow<Map<String, Long>>(emptyMap())

    val filteredProducts: StateFlow<List<Product>> = combine(
        productsState,
        _searchQuery,
        _filterState,
        _soldUnitsByProduct
    ) { state, query, filter, soldUnits ->
        val items = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val q = query.trim()
        if (q.isEmpty() && filter.activeCount == 0) return@combine items
        val filtered = items.filter { product ->
            val matchesQuery = q.isEmpty() ||
                product.title.contains(q, ignoreCase = true) ||
                product.sku.contains(q, ignoreCase = true) ||
                product.warehouseLocation.contains(q, ignoreCase = true) ||
                product.vehicleCompatibility.contains(q, ignoreCase = true) ||
                product.description.contains(q, ignoreCase = true)

            val matchesAvailability = when (filter.availability) {
                CatalogFilter.ALL -> true
                CatalogFilter.IN_STOCK -> product.stock > 0L
                CatalogFilter.LOW_STOCK -> product.isLowStock
                CatalogFilter.LAST_UNIT -> product.stock == 1L
                CatalogFilter.OUT_OF_STOCK -> product.isOutOfStock
            }

            val matchesType = when (filter.type) {
                CatalogTypeFilter.ALL -> true
                CatalogTypeFilter.MERCADO_LIBRE -> product.hasMl
                CatalogTypeFilter.FACEBOOK -> product.hasFb
                CatalogTypeFilter.DIRECT -> !product.hasMl && !product.hasFb
                CatalogTypeFilter.WITH_LOCATION -> product.warehouseLocation.isNotBlank()
                CatalogTypeFilter.WITHOUT_LOCATION -> product.warehouseLocation.isBlank()
                CatalogTypeFilter.WITH_PHOTOS -> product.totalPhotoCount > 0
                CatalogTypeFilter.WITHOUT_PHOTOS -> product.totalPhotoCount == 0
            }

            val matchesQuantity = when (filter.quantity) {
                CatalogQuantityFilter.ANY -> true
                CatalogQuantityFilter.ONE_TO_FIVE -> product.stock in 1L..5L
                CatalogQuantityFilter.SIX_TO_TWENTY -> product.stock in 6L..20L
                CatalogQuantityFilter.OVER_TWENTY -> product.stock > 20L
                CatalogQuantityFilter.ZERO -> product.stock <= 0L
            }

            matchesQuery && matchesAvailability && matchesType && matchesQuantity
        }

        when (filter.sortOrder) {
            CatalogSortOrder.RECENT -> filtered
            CatalogSortOrder.STOCK_DESC -> filtered.sortedByDescending { it.stock }
            CatalogSortOrder.STOCK_ASC -> filtered.sortedBy { it.stock }
            CatalogSortOrder.PRICE_DESC -> filtered.sortedByDescending { it.salePriceUsd }
            CatalogSortOrder.PRICE_ASC -> filtered.sortedBy { it.salePriceUsd }
            CatalogSortOrder.SOLD_DESC -> filtered.sortedByDescending { soldUnits[it.id] ?: 0L }
            CatalogSortOrder.SOLD_ASC -> filtered.sortedBy { soldUnits[it.id] ?: 0L }
            CatalogSortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val catalogSummary: StateFlow<CatalogSummary> = productsState.map { state ->
        val items = (state as? UiState.Success)?.data ?: return@map CatalogSummary()
        var totalUnits = 0L
        var totalCost = 0.0
        var totalSale = 0.0
        var lowCount = 0
        var outCount = 0
        for (item in items) {
            val qty = item.stock.coerceAtLeast(0L)
            totalUnits += qty
            totalCost += item.costUsd * qty
            totalSale += item.salePriceUsd * qty
            if (item.isLowStock) lowCount++
            if (item.isOutOfStock) outCount++
        }
        CatalogSummary(
            totalProducts = items.size,
            totalUnits = totalUnits,
            totalCostValueUsd = totalCost,
            totalSaleValueUsd = totalSale,
            lowStockCount = lowCount,
            outOfStockCount = outCount
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CatalogSummary()
        )

    // Cache of full local Base64 photos keyed by productId for detail, edit, and export screens
    private val _localPhotosByProduct = MutableStateFlow<Map<String, List<ProductPhoto>>>(emptyMap())
    val localPhotosByProduct: StateFlow<Map<String, List<ProductPhoto>>> = _localPhotosByProduct.asStateFlow()

    // Per-key Compose snapshot map of ONLY the first thumbnail Base64 so loading one card's
    // thumbnail invalidates only that card's thumbnail slot instead of recomposing the whole screen.
    private val _localThumbnails = mutableStateMapOf<String, String>()
    val localThumbnails: Map<String, String> get() = _localThumbnails

    private val fetchingPhotoIds = mutableSetOf<String>()
    private val fetchingThumbnailIds = mutableSetOf<String>()
    private val missingThumbnailIds = mutableSetOf<String>()
    private val thumbnailFetchSemaphore = Semaphore(4)

    private val _importState = MutableStateFlow<MlImportState>(MlImportState.Idle)
    val importState: StateFlow<MlImportState> = _importState.asStateFlow()

    private val _photoStudioState = MutableStateFlow<PhotoStudioState>(PhotoStudioState.Idle)
    val photoStudioState: StateFlow<PhotoStudioState> = _photoStudioState.asStateFlow()

    private val _maskedUserGeminiKey = MutableStateFlow(UserGeminiKeyStore.maskKey(activeUserGeminiKey))
    val maskedUserGeminiKey: StateFlow<String?> = _maskedUserGeminiKey.asStateFlow()

    private val _geminiKeyUiState = MutableStateFlow<GeminiKeyUiState>(GeminiKeyUiState.Idle)
    val geminiKeyUiState: StateFlow<GeminiKeyUiState> = _geminiKeyUiState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _batchState = MutableStateFlow(BatchImportUiState())
    val batchState: StateFlow<BatchImportUiState> = _batchState.asStateFlow()
    private var batchExtractionJob: Job? = null

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun verifyAndSaveGeminiKey(context: Context, rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            _geminiKeyUiState.value = GeminiKeyUiState.Error("Pega tu clave API de Google AI Studio.")
            return
        }
        viewModelScope.launch {
            _geminiKeyUiState.value = GeminiKeyUiState.Validating
            try {
                val res = devApiClient.validateApiKey(cleaned)
                UserGeminiKeyStore.saveApiKey(context, signedInUserId, cleaned)
                activeUserGeminiKey = cleaned
                _maskedUserGeminiKey.value = UserGeminiKeyStore.maskKey(cleaned)
                val imgNote = if (res.imageModel != null) {
                    " y edición Studio (${res.imageModel})"
                } else {
                    ""
                }
                _geminiKeyUiState.value = GeminiKeyUiState.Saved(
                    "Clave verificada y activa (${res.textModel}$imgNote)."
                )
                _snackbarEvents.tryEmit("Gemini conectado con la clave de tu cuenta.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini key validation failed", e)
                _geminiKeyUiState.value = GeminiKeyUiState.Error(
                    e.message ?: "No se pudo verificar la clave con Google AI Studio."
                )
            }
        }
    }

    fun clearUserGeminiKey(context: Context) {
        UserGeminiKeyStore.clearApiKey(context, signedInUserId)
        activeUserGeminiKey = null
        _maskedUserGeminiKey.value = null
        _geminiKeyUiState.value = GeminiKeyUiState.Idle
        _snackbarEvents.tryEmit("Se quitó tu clave personal; ahora usa Firebase por defecto.")
    }

    fun resetGeminiKeyUiState() {
        _geminiKeyUiState.value = GeminiKeyUiState.Idle
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: CatalogFilter) {
        _filterState.update { it.copy(availability = filter) }
    }

    fun updateFilterState(newState: CatalogFilterState) {
        _filterState.value = newState
    }

    fun resetFilters() {
        _filterState.value = CatalogFilterState()
    }

    fun updateSoldUnitsByProduct(counts: Map<String, Long>) {
        if (!isOwnerWorkspace) return
        _soldUnitsByProduct.value = counts
    }

    fun ensureLocalThumbnailLoaded(product: Product) {
        val productId = product.id
        if (productId.isBlank() || product.localPhotoIds.isEmpty()) return
        if (_localThumbnails.containsKey(productId)) return
        val cachedFirst = _localPhotosByProduct.value[productId]?.firstOrNull()?.imageBase64
        if (!cachedFirst.isNullOrBlank()) {
            _localThumbnails[productId] = cachedFirst
            return
        }
        val firstPhotoId = product.localPhotoIds.firstOrNull()
        val missingKey = "${productId}_${firstPhotoId.orEmpty()}"
        if (missingKey in missingThumbnailIds) return
        if (!fetchingThumbnailIds.add(productId)) return

        viewModelScope.launch {
            try {
                val res = thumbnailFetchSemaphore.withPermit {
                    repository.getProductThumbnailOnce(workspaceOwnerId, productId, firstPhotoId)
                }
                res.onSuccess { photo ->
                    val b64 = photo?.imageBase64?.takeIf { it.isNotBlank() }
                    if (b64 != null) {
                        _localThumbnails[productId] = b64
                    } else {
                        missingThumbnailIds.add(missingKey)
                    }
                }
            } finally {
                fetchingThumbnailIds.remove(productId)
            }
        }
    }

    fun ensureLocalPhotosLoaded(product: Product) {
        if (product.id.isBlank() || product.localPhotoIds.isEmpty()) return
        val cached = _localPhotosByProduct.value[product.id]
        val cachedIds = cached?.map { it.id }?.toSet() ?: emptySet()
        if (cached != null && product.localPhotoIds.all { it in cachedIds }) return
        if (!fetchingPhotoIds.add(product.id)) return

        viewModelScope.launch {
            try {
                val res = repository.getProductPhotosOnce(workspaceOwnerId, product.id)
                res.onSuccess { photos ->
                    _localPhotosByProduct.update { map ->
                        map + (product.id to photos)
                    }
                    val firstB64 = photos.firstOrNull()?.imageBase64?.takeIf { it.isNotBlank() }
                    if (firstB64 != null) {
                        _localThumbnails[product.id] = firstB64
                    }
                }
            } finally {
                fetchingPhotoIds.remove(product.id)
            }
        }
    }

    fun importFromMercadoLibre(url: String) {
        viewModelScope.launch {
            _importState.value = MlImportState.Loading(isScreenshot = false)
            val extractor: (suspend (String) -> MlWebViewOutcome)? = appCtx?.let { ctx ->
                { target -> MlWebViewExtractor.loadAndExtractHeadless(ctx, target) }
            }
            val result = mlImporter.importFromUrl(url, webPageExtractor = extractor)
            _importState.value = result.fold(
                onSuccess = { MlImportState.Success(it, croppedPhotoUri = null) },
                onFailure = { err ->
                    if (err is MlBrowserInteractionRequiredException) {
                        MlImportState.Challenge(
                            url = err.url,
                            message = err.message ?: "Mercado Libre pidió verificación en el navegador."
                        )
                    } else {
                        MlImportState.Error(
                            message = err.message ?: "No se pudo importar la publicación.",
                            fallbackUrl = mlImporter.normalizeUrl(url)
                        )
                    }
                }
            )
        }
    }

    fun completeBrowserImport(imported: ImportedMlProduct) {
        _importState.value = MlImportState.Success(imported, croppedPhotoUri = null)
    }

    fun importFromBitmapWithAi(context: Context, bitmap: android.graphics.Bitmap) {
        viewModelScope.launch {
            _importState.value = MlImportState.Loading(isScreenshot = true)
            try {
                val proposal = labelAnalyzer.analyzeListingScreenshot(bitmap)
                val croppedUri = if (
                    proposal.photoYMin != null &&
                    proposal.photoXMin != null &&
                    proposal.photoYMax != null &&
                    proposal.photoXMax != null
                ) {
                    ShareListingHelper.cropIsolatedSquareProductToUri(
                        context = context,
                        sourceBitmap = bitmap,
                        ymin = proposal.photoYMin,
                        xmin = proposal.photoXMin,
                        ymax = proposal.photoYMax,
                        xmax = proposal.photoXMax
                    )
                } else {
                    null
                }
                _importState.value = MlImportState.Success(
                    result = proposal.imported,
                    croppedPhotoUri = croppedUri
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "WebView AI analysis timed out", e)
                _importState.value = MlImportState.Error("El análisis con IA tardó demasiado. Verifica tu conexión e intenta de nuevo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "WebView AI analysis failed", e)
                _importState.value = MlImportState.Error(
                    PartLabelAiAnalyzer.formatUserFriendlyAiError(
                        e = e,
                        fallbackMessage = "No se pudo leer la publicación con IA."
                    )
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun importFromScreenshot(context: Context, screenshotUri: Uri) {
        viewModelScope.launch {
            _importState.value = MlImportState.Loading(isScreenshot = true)
            var bitmap: android.graphics.Bitmap? = null
            try {
                bitmap = ShareListingHelper.decodeUprightBitmapFromUri(context, screenshotUri, maxSide = 1440)
                if (bitmap == null) {
                    _importState.value = MlImportState.Error("No se pudo abrir la captura de pantalla.")
                    return@launch
                }

                val proposal = labelAnalyzer.analyzeListingScreenshot(bitmap)
                val croppedUri = if (
                    proposal.photoYMin != null &&
                    proposal.photoXMin != null &&
                    proposal.photoYMax != null &&
                    proposal.photoXMax != null
                ) {
                    ShareListingHelper.cropIsolatedSquareProductToUri(
                        context = context,
                        sourceBitmap = bitmap,
                        ymin = proposal.photoYMin,
                        xmin = proposal.photoXMin,
                        ymax = proposal.photoYMax,
                        xmax = proposal.photoXMax
                    )
                } else {
                    null
                }
                _importState.value = MlImportState.Success(
                    result = proposal.imported,
                    croppedPhotoUri = croppedUri
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Screenshot analysis timed out", e)
                _importState.value = MlImportState.Error("El análisis de la captura tardó demasiado. Verifica tu conexión e intenta de nuevo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screenshot analysis failed", e)
                _importState.value = MlImportState.Error(
                    PartLabelAiAnalyzer.formatUserFriendlyAiError(
                        e = e,
                        fallbackMessage = "No se pudo leer la captura con IA."
                    )
                )
            } finally {
                bitmap?.recycle()
            }
        }
    }

    fun resetImportState() {
        _importState.value = MlImportState.Idle
    }

    fun enhancePhotoLocally(
        context: Context,
        sourceUri: Uri?,
        remoteUrl: String?,
        whitenBackground: Boolean
    ) {
        viewModelScope.launch {
            _photoStudioState.value = PhotoStudioState.Processing(isAiMode = false)
            var sourceBitmap: android.graphics.Bitmap? = null
            var resultBitmap: android.graphics.Bitmap? = null
            try {
                sourceBitmap = loadStudioSourceBitmap(context, sourceUri, remoteUrl)
                if (sourceBitmap == null) {
                    _photoStudioState.value = PhotoStudioState.Error("No se pudo cargar la imagen para mejorarla.")
                    return@launch
                }
                resultBitmap = photoStudioProcessor.enhanceLocally(sourceBitmap, whitenBackground)
                val savedUri = ShareListingHelper.saveBitmapToCacheUri(context, resultBitmap, prefix = "studio_fast")
                if (savedUri != null) {
                    _photoStudioState.value = PhotoStudioState.Success(savedUri, usedAi = false)
                } else {
                    _photoStudioState.value = PhotoStudioState.Error("No se pudo guardar la foto mejorada.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local photo enhancement failed", e)
                _photoStudioState.value = PhotoStudioState.Error(
                    e.localizedMessage ?: "Error al mejorar la iluminación y nitidez."
                )
            } finally {
                sourceBitmap?.recycle()
                resultBitmap?.recycle()
            }
        }
    }

    fun enhancePhotoWithAi(
        context: Context,
        sourceUri: Uri?,
        remoteUrl: String?
    ) {
        viewModelScope.launch {
            _photoStudioState.value = PhotoStudioState.Processing(isAiMode = true)
            var sourceBitmap: android.graphics.Bitmap? = null
            var resultBitmap: android.graphics.Bitmap? = null
            try {
                sourceBitmap = loadStudioSourceBitmap(context, sourceUri, remoteUrl)
                if (sourceBitmap == null) {
                    _photoStudioState.value = PhotoStudioState.Error("No se pudo leer la imagen para el Estudio IA.")
                    return@launch
                }
                resultBitmap = photoStudioProcessor.enhanceWithAiStudio(sourceBitmap)
                val savedUri = ShareListingHelper.saveBitmapToCacheUri(context, resultBitmap, prefix = "studio_ai")
                if (savedUri != null) {
                    _photoStudioState.value = PhotoStudioState.Success(savedUri, usedAi = true)
                } else {
                    _photoStudioState.value = PhotoStudioState.Error("No se pudo guardar la foto generada por el Estudio IA.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI studio timed out", e)
                _photoStudioState.value = PhotoStudioState.Error("El Estudio IA tardó más de 60s. Intenta nuevamente o usa Mejora rápida.")
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "AI studio quota exceeded", e)
                _photoStudioState.value = PhotoStudioState.Error("Cuota de Estudio IA agotada o requiere plan Blaze. Usa Mejora rápida.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI studio failed", e)
                _photoStudioState.value = PhotoStudioState.Error(
                    PartLabelAiAnalyzer.formatUserFriendlyAiError(
                        e = e,
                        fallbackMessage = "Error en Estudio IA. Verifica tu conexión/plan Blaze o usa Mejora rápida."
                    )
                )
            } finally {
                sourceBitmap?.recycle()
                resultBitmap?.recycle()
            }
        }
    }

    fun autoEnhanceUrisLocally(
        context: Context,
        uris: List<Uri>,
        whitenBackground: Boolean,
        onDone: (List<Uri>) -> Unit
    ) {
        if (uris.isEmpty()) {
            onDone(emptyList())
            return
        }
        viewModelScope.launch {
            val out = mutableListOf<Uri>()
            for (uri in uris) {
                var src: android.graphics.Bitmap? = null
                var res: android.graphics.Bitmap? = null
                try {
                    src = ShareListingHelper.decodeUprightBitmapFromUri(context, uri, maxSide = 1200)
                    if (src != null) {
                        res = photoStudioProcessor.enhanceLocally(src, whitenBackground)
                        val saved = ShareListingHelper.saveBitmapToCacheUri(context, res, prefix = "auto_studio")
                        out.add(saved ?: uri)
                    } else {
                        out.add(uri)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    out.add(uri)
                } finally {
                    src?.recycle()
                    res?.recycle()
                }
            }
            onDone(out)
        }
    }

    fun resetPhotoStudio() {
        _photoStudioState.value = PhotoStudioState.Idle
    }

    private suspend fun loadStudioSourceBitmap(
        context: Context,
        sourceUri: Uri?,
        remoteUrl: String?
    ): android.graphics.Bitmap? {
        if (sourceUri != null) {
            return ShareListingHelper.decodeUprightBitmapFromUri(context, sourceUri, maxSide = 1280)
        }
        if (!remoteUrl.isNullOrBlank()) {
            return photoStudioProcessor.loadBitmapFromUrl(remoteUrl, maxSide = 1280)
        }
        return null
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
                val collabUids = if (isOwnerWorkspace) ownerCollaboratorUidsProvider() else emptyList()
                val result = repository.saveProduct(
                    workspaceOwnerId = workspaceOwnerId,
                    existingProduct = existingProduct,
                    draft = draft,
                    existingLocalPhotoIdsToKeep = existingLocalPhotoIdsToKeep,
                    newLocalPhotosBase64 = compressedBase64List,
                    removedLocalPhotoIds = removedLocalPhotoIds,
                    ownerCollaboratorUids = collabUids
                )
                result.fold(
                    onSuccess = { savedId ->
                        // Force refresh cached photos for this product
                        _localPhotosByProduct.update { it - savedId }
                        _localThumbnails.remove(savedId)
                        missingThumbnailIds.removeAll { it.startsWith("${savedId}_") }
                        _snackbarEvents.tryEmit(
                            if (existingProduct == null) "Repuesto guardado en el catálogo."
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

    // --- Unlimited Multi-URL & Batch Publication Queue ---

    fun enqueueAndExtractMlUrls(rawInput: String, defaultWarehouseLocation: String = "") {
        val urls = mlImporter.extractAllUrls(rawInput)
        if (urls.isEmpty()) {
            _snackbarEvents.tryEmit("No se detectaron URLs válidas de Mercado Libre.")
            return
        }

        val existingUrls = _batchState.value.items.mapNotNull { it.mlUrl ?: it.sourceUrl.takeIf(String::isNotBlank) }.toSet()
        val newUrls = urls.filter { it !in existingUrls }
        if (newUrls.isEmpty()) {
            _snackbarEvents.tryEmit("Esos enlaces ya están en tu lista actual.")
            return
        }

        val cleanWarehouse = defaultWarehouseLocation.trim().take(120)
        val newItems = newUrls.map { url ->
            val fallback = mlImporter.buildFallbackImportedFromUrl(url)
            BatchPublicationItem(
                sourceUrl = url,
                status = BatchItemStatus.PENDING,
                statusNote = "En cola para extraer...",
                title = fallback.title,
                sku = fallback.sku,
                warehouseLocation = cleanWarehouse,
                stockText = "1",
                lowStockThresholdText = "2",
                mlUrl = fallback.mlUrl,
                mlItemId = fallback.mlItemId.takeIf { it.isNotBlank() },
                isSelected = true
            )
        }

        _batchState.update { cur ->
            cur.copy(items = cur.items + newItems)
        }

        launchBatchExtractionForPending()
    }

    fun applyWarehouseLocationToBatch(location: String) {
        val clean = location.trim().take(120)
        _batchState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.isSelected) item.copy(warehouseLocation = clean) else item
                }
            )
        }
    }

    fun importCatalogFile(
        context: Context,
        uri: Uri,
        defaultWarehouseLocation: String = "",
        onOpenedBatch: () -> Unit
    ) {
        val cleanDefaultLocation = defaultWarehouseLocation.trim().take(120)
        viewModelScope.launch {
            val parseResult = withContext(Dispatchers.IO) {
                CatalogFileImporter.parseFromUri(context, uri)
            }
            parseResult.fold(
                onSuccess = { imported ->
                    val newItems = imported.rows.map { row ->
                        val normalizedMlUrl = row.mlUrl?.let { mlImporter.normalizeUrl(it) ?: it }
                        val resolvedLocation = row.warehouseLocation.ifBlank { cleanDefaultLocation }
                        val needsMlExtraction = row.title.isBlank() && !normalizedMlUrl.isNullOrBlank()
                        val fallback = if (needsMlExtraction) {
                            mlImporter.buildFallbackImportedFromUrl(normalizedMlUrl)
                        } else null

                        BatchPublicationItem(
                            sourceUrl = normalizedMlUrl.orEmpty(),
                            status = if (needsMlExtraction) BatchItemStatus.PENDING else BatchItemStatus.READY,
                            statusNote = if (needsMlExtraction) {
                                "En cola para extraer de Mercado Libre..."
                            } else {
                                "Importado de ${imported.fileName}"
                            },
                            title = row.title.ifBlank { fallback?.title.orEmpty() },
                            description = row.description,
                            sku = row.sku.ifBlank { fallback?.sku.orEmpty() },
                            vehicleCompatibility = row.vehicleCompatibility,
                            warehouseLocation = resolvedLocation,
                            costUsdText = row.costUsd?.takeIf { it > 0.0 }?.toString() ?: "",
                            salePriceUsdText = row.salePriceUsd?.takeIf { it > 0.0 }?.toString() ?: "",
                            stockText = row.stock.coerceAtLeast(0L).toString(),
                            lowStockThresholdText = row.lowStockThreshold.coerceIn(0L, 1000L).toString(),
                            photoUrls = row.photoUrls,
                            mlUrl = normalizedMlUrl,
                            mlItemId = fallback?.mlItemId?.takeIf { it.isNotBlank() }
                                ?: normalizedMlUrl?.let { mlImporter.extractMlvId(it) },
                            isSelected = true
                        )
                    }
                    _batchState.update { cur ->
                        cur.copy(items = cur.items + newItems)
                    }
                    _snackbarEvents.tryEmit("${newItems.size} fila(s) cargadas desde ${imported.fileName}.")
                    onOpenedBatch()
                    if (newItems.any { it.status == BatchItemStatus.PENDING }) {
                        launchBatchExtractionForPending()
                    }
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(err.message ?: "No se pudo leer el archivo seleccionado.")
                }
            )
        }
    }

    private fun launchBatchExtractionForPending() {
        batchExtractionJob?.cancel()
        batchExtractionJob = viewModelScope.launch {
            val pendingTargets = _batchState.value.items.filter {
                it.status == BatchItemStatus.PENDING && (it.mlUrl ?: it.sourceUrl).isNotBlank()
            }
            if (pendingTargets.isEmpty()) {
                _batchState.update { it.copy(isExtracting = false) }
                return@launch
            }

            _batchState.update {
                it.copy(
                    isExtracting = true,
                    extractedCount = 0,
                    extractTotalCount = pendingTargets.size
                )
            }

            try {
                // Phase 1: Fast parallel API & HTML extraction (bounded 4 concurrent HTTP calls)
                val semaphore = Semaphore(4)
                val needsWebView = mutableListOf<BatchPublicationItem>()
                var doneCount = 0

                val outcomes = coroutineScope {
                    pendingTargets.map { target ->
                        async {
                            semaphore.withPermit {
                                val targetUrl = target.mlUrl ?: target.sourceUrl
                                updateBatchItemInternal(target.id) {
                                    it.copy(
                                        status = BatchItemStatus.EXTRACTING,
                                        statusNote = "Leyendo publicación..."
                                    )
                                }
                                val res = mlImporter.importFromUrl(targetUrl, webPageExtractor = null)
                                target to res
                            }
                        }
                    }.awaitAll()
                }

                for ((target, result) in outcomes) {
                    if (result.isSuccess) {
                        val imported = result.getOrThrow()
                        applyImportedToItem(target.id, imported)
                        doneCount++
                        _batchState.update { it.copy(extractedCount = doneCount) }
                    } else if (appCtx != null) {
                        needsWebView.add(target)
                    } else {
                        updateBatchItemInternal(target.id) {
                            it.copy(
                                status = BatchItemStatus.NEEDS_BROWSER,
                                statusNote = "Completa datos o abre en navegador ML."
                            )
                        }
                        doneCount++
                        _batchState.update { it.copy(extractedCount = doneCount) }
                    }
                }

                // Phase 2: Sequential Chromium headless fallback for items needing JS/cookies
                val ctx = appCtx
                if (ctx != null) {
                    for (target in needsWebView) {
                        val targetUrl = target.mlUrl ?: target.sourceUrl
                        updateBatchItemInternal(target.id) {
                            it.copy(
                                status = BatchItemStatus.EXTRACTING,
                                statusNote = "Cargando con sesión de Mercado Libre..."
                            )
                        }
                        val webResult = mlImporter.importFromUrl(targetUrl) { webTarget ->
                            MlWebViewExtractor.loadAndExtractHeadless(ctx, webTarget, timeoutMs = 11_000L)
                        }
                        webResult.fold(
                            onSuccess = { imported -> applyImportedToItem(target.id, imported) },
                            onFailure = { err ->
                                val status = if (err is MlBrowserInteractionRequiredException) {
                                    BatchItemStatus.NEEDS_BROWSER
                                } else {
                                    BatchItemStatus.FAILED
                                }
                                val resolvedFallbackUrl = (err as? MlBrowserInteractionRequiredException)?.url
                                updateBatchItemInternal(target.id) { cur ->
                                    cur.copy(
                                        status = status,
                                        statusNote = if (status == BatchItemStatus.NEEDS_BROWSER) {
                                            "Requiere navegador ML para leer precio y fotos."
                                        } else {
                                            err.message ?: "No se pudo leer automáticamente; puedes completarlo manual."
                                        },
                                        mlUrl = resolvedFallbackUrl ?: cur.mlUrl
                                    )
                                }
                            }
                        )
                        doneCount++
                        _batchState.update { it.copy(extractedCount = doneCount) }
                    }
                }
            } finally {
                _batchState.update { it.copy(isExtracting = false) }
            }
        }
    }

    fun cancelBatchExtraction() {
        batchExtractionJob?.cancel()
        batchExtractionJob = null
        _batchState.update { state ->
            state.copy(
                isExtracting = false,
                items = state.items.map { item ->
                    if (item.status == BatchItemStatus.PENDING || item.status == BatchItemStatus.EXTRACTING) {
                        item.copy(
                            status = BatchItemStatus.READY,
                            statusNote = "Extracción detenida; editable manualmente."
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun addEmptyBatchPublication(count: Int = 1) {
        val safeCount = count.coerceAtLeast(1)
        val newRows = List(safeCount) {
            BatchPublicationItem(
                status = BatchItemStatus.READY,
                statusNote = null,
                stockText = "1",
                lowStockThresholdText = "2",
                isSelected = true
            )
        }
        _batchState.update { it.copy(items = it.items + newRows) }
    }

    fun duplicateBatchItem(itemId: String) {
        _batchState.update { state ->
            val idx = state.items.indexOfFirst { it.id == itemId }
            if (idx < 0) return@update state
            val copy = state.items[idx].copy(id = UUID.randomUUID().toString())
            val nextList = state.items.toMutableList().apply { add(idx + 1, copy) }
            state.copy(items = nextList)
        }
    }

    fun updateBatchItem(itemId: String, transform: (BatchPublicationItem) -> BatchPublicationItem) {
        updateBatchItemInternal(itemId, transform)
    }

    private fun updateBatchItemInternal(itemId: String, transform: (BatchPublicationItem) -> BatchPublicationItem) {
        _batchState.update { state ->
            state.copy(
                items = state.items.map { if (it.id == itemId) transform(it) else it }
            )
        }
    }

    fun addPhotoUrlsToBatchItem(itemId: String, rawPhotoUrlsText: String) {
        val urls = mlImporter.extractAllPhotoUrls(rawPhotoUrlsText)
        if (urls.isEmpty()) {
            _snackbarEvents.tryEmit("No se detectaron URLs de imagen válidas (https://...).")
            return
        }
        updateBatchItemInternal(itemId) { cur ->
            cur.copy(photoUrls = (cur.photoUrls + urls).distinct())
        }
    }

    fun removePhotoUrlFromBatchItem(itemId: String, photoUrl: String) {
        updateBatchItemInternal(itemId) { cur ->
            cur.copy(photoUrls = cur.photoUrls.filterNot { it == photoUrl })
        }
    }

    fun removeBatchItem(itemId: String) {
        _batchState.update { state ->
            state.copy(items = state.items.filterNot { it.id == itemId })
        }
    }

    fun clearBatchQueue() {
        batchExtractionJob?.cancel()
        batchExtractionJob = null
        _batchState.value = BatchImportUiState()
    }

    fun applyBrowserExtractedToBatchItem(itemId: String, imported: ImportedMlProduct) {
        applyImportedToItem(itemId, imported)
    }

    fun applyBitmapAiToBatchItem(context: Context, itemId: String, bitmap: android.graphics.Bitmap) {
        viewModelScope.launch {
            updateBatchItemInternal(itemId) {
                it.copy(
                    status = BatchItemStatus.EXTRACTING,
                    statusNote = "Leyendo pantalla con Gemini IA..."
                )
            }
            try {
                val proposal = labelAnalyzer.analyzeListingScreenshot(bitmap)
                applyImportedToItem(itemId, proposal.imported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = PartLabelAiAnalyzer.formatUserFriendlyAiError(
                    e = e,
                    fallbackMessage = "No se pudo leer con IA; edita manualmente."
                )
                updateBatchItemInternal(itemId) {
                    it.copy(
                        status = BatchItemStatus.NEEDS_BROWSER,
                        statusNote = errMsg
                    )
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun applyImportedToItem(itemId: String, imported: ImportedMlProduct) {
        updateBatchItemInternal(itemId) { cur ->
            val mergedPhotos = (imported.photoUrls + cur.photoUrls).distinct()
            cur.copy(
                status = BatchItemStatus.READY,
                statusNote = imported.currencyNote,
                title = imported.title.ifBlank { cur.title },
                description = imported.description.ifBlank { cur.description },
                sku = imported.sku.ifBlank { cur.sku },
                vehicleCompatibility = imported.vehicleCompatibility.ifBlank { cur.vehicleCompatibility },
                salePriceUsdText = imported.salePriceUsd?.takeIf { it > 0.0 }?.toString() ?: cur.salePriceUsdText,
                stockText = imported.stock.coerceAtLeast(1L).toString(),
                photoUrls = mergedPhotos,
                mlUrl = imported.mlUrl.ifBlank { cur.mlUrl ?: cur.sourceUrl },
                mlItemId = imported.mlItemId.ifBlank { cur.mlItemId }
            )
        }
    }

    fun saveAllBatchPublications(onComplete: (savedCount: Int) -> Unit) {
        val current = _batchState.value
        if (current.isSavingBatch) return
        val selectedItems = current.items.filter { it.isSelected }
        if (selectedItems.isEmpty()) {
            _snackbarEvents.tryEmit("Selecciona al menos una publicación para guardar.")
            return
        }
        val missingTitles = selectedItems.count { it.title.trim().isEmpty() }
        if (missingTitles > 0) {
            _snackbarEvents.tryEmit("Falta el título en $missingTitles publicación(es) seleccionadas.")
            return
        }

        val drafts = selectedItems.map { item ->
            val cost = item.costUsdText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val sale = item.salePriceUsdText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val stock = item.stockText.toLongOrNull()?.coerceAtLeast(0L) ?: 1L
            val lowStock = item.lowStockThresholdText.toLongOrNull()?.coerceAtLeast(0L) ?: 2L
            val cleanMlUrl = item.mlUrl?.trim()?.takeIf { it.isNotEmpty() }
            ProductDraft(
                title = item.title.trim(),
                description = item.description.trim(),
                sku = item.sku.trim(),
                vehicleCompatibility = item.vehicleCompatibility.trim(),
                warehouseLocation = item.warehouseLocation.trim(),
                costUsd = cost,
                salePriceUsd = sale,
                stock = stock,
                lowStockThreshold = lowStock,
                channels = if (cleanMlUrl != null) listOf(SaleChannel.ML.code) else emptyList(),
                photoUrls = item.photoUrls,
                mlUrl = cleanMlUrl,
                fbUrl = null,
                mlItemId = item.mlItemId?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        viewModelScope.launch {
            _batchState.update {
                it.copy(isSavingBatch = true, savedCount = 0, saveTotalCount = drafts.size)
            }
            try {
                val collabUids = if (isOwnerWorkspace) ownerCollaboratorUidsProvider() else emptyList()
                val res = repository.saveProductsBatch(
                    workspaceOwnerId = workspaceOwnerId,
                    drafts = drafts,
                    ownerCollaboratorUids = collabUids,
                    onProgress = { saved, total ->
                        _batchState.update { it.copy(savedCount = saved, saveTotalCount = total) }
                    }
                )
                res.fold(
                    onSuccess = { savedIds ->
                        val savedSet = selectedItems.map { it.id }.toSet()
                        _batchState.update { st ->
                            st.copy(
                                isSavingBatch = false,
                                items = st.items.filterNot { it.id in savedSet }
                            )
                        }
                        _snackbarEvents.tryEmit("${savedIds.size} publicaciones agregadas al catálogo.")
                        onComplete(savedIds.size)
                    },
                    onFailure = { err ->
                        _batchState.update { it.copy(isSavingBatch = false) }
                        _snackbarEvents.tryEmit(err.message ?: "Error al guardar el lote de publicaciones.")
                    }
                )
            } catch (e: CancellationException) {
                _batchState.update { it.copy(isSavingBatch = false) }
                throw e
            }
        }
    }

    fun adjustStock(product: Product, delta: Long) {
        val nextStock = (product.stock + delta).coerceAtLeast(0L)
        if (nextStock == product.stock) return
        viewModelScope.launch {
            repository.adjustStock(workspaceOwnerId, product.id, nextStock).onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "No se pudo actualizar el stock.")
            }
        }
    }

    fun deleteProduct(product: Product, onDeleted: () -> Unit) {
        if (!isOwnerWorkspace) {
            _snackbarEvents.tryEmit("Solo el propietario puede eliminar repuestos del inventario.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            try {
                repository.deleteProduct(workspaceOwnerId, product.id, product.localPhotoIds).fold(
                    onSuccess = {
                        _localPhotosByProduct.update { it - product.id }
                        _localThumbnails.remove(product.id)
                        missingThumbnailIds.removeAll { it.startsWith("${product.id}_") }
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
        customerName: String? = null,
        customerPhone: String? = null,
        isPendingShipment: Boolean = false,
        isPaid: Boolean = false,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        paymentMethod: String? = null,
        paidAmountUsd: Double? = null,
        commissionRate: Double? = null,
        bsRateType: String? = null,
        bsRateValue: Double? = null,
        onSold: () -> Unit
    ) {
        if (!isOwnerWorkspace) {
            _snackbarEvents.tryEmit("Solo el propietario puede registrar ventas financieras.")
            return
        }
        if (_isSaving.value) return
        val cleanName = customerName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val cleanPhone = customerPhone?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
        val orderGroupId = UUID.randomUUID().toString()
        viewModelScope.launch {
            _isSaving.value = true
            try {
                repository.recordSale(
                    workspaceOwnerId = workspaceOwnerId,
                    product = product,
                    quantity = quantity,
                    finalUnitSalePriceUsd = finalUnitPriceUsd,
                    channel = channel,
                    customerNote = customerNote,
                    customerName = cleanName,
                    customerPhone = cleanPhone,
                    isPendingShipment = isPendingShipment,
                    orderGroupId = orderGroupId,
                    isPaid = isPaid,
                    shippingCarrier = shippingCarrier,
                    trackingNumber = trackingNumber,
                    paymentMethod = paymentMethod,
                    paidAmountUsd = paidAmountUsd,
                    commissionRate = commissionRate,
                    bsRateType = bsRateType,
                    bsRateValue = bsRateValue
                ).fold(
                    onSuccess = {
                        val profit = channel.calculateNetProfitUsd(
                            unitCostUsd = product.costUsd,
                            unitSalePriceUsd = finalUnitPriceUsd,
                            quantity = quantity,
                            commissionRateOverride = commissionRate
                        )
                        val suffix = if (isPendingShipment) " (Para enviar)" else ""
                        _snackbarEvents.tryEmit(
                            "Venta registrada: ${ShareListingHelper.formatSignedUsd(profit)} USD de ganancia$suffix"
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

    data class MultiSaleItemInput(
        val product: Product,
        val quantity: Int,
        val finalUnitPriceUsd: Double
    )

    fun recordMultiSale(
        items: List<MultiSaleItemInput>,
        channel: SaleChannel = SaleChannel.DIRECT,
        customerNote: String?,
        customerName: String? = null,
        customerPhone: String? = null,
        isPendingShipment: Boolean = false,
        isPaid: Boolean = false,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        paymentMethod: String? = null,
        totalPaidAmountUsd: Double? = null,
        commissionRate: Double? = null,
        bsRateType: String? = null,
        bsRateValue: Double? = null,
        onSold: () -> Unit
    ) {
        if (!isOwnerWorkspace) {
            _snackbarEvents.tryEmit("Solo el propietario puede registrar ventas financieras.")
            return
        }
        if (items.isEmpty() || _isSaving.value) return
        val cleanName = customerName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val cleanPhone = customerPhone?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
        val orderGroupId = UUID.randomUUID().toString()
        val allocatedPaid = com.example.data.firebase.RepuestoRepository.allocatePaidAmounts(
            lineRevenues = items.map { it.finalUnitPriceUsd * it.quantity },
            isPaid = isPaid,
            totalPaidAmountUsd = totalPaidAmountUsd
        )
        viewModelScope.launch {
            _isSaving.value = true
            try {
                var successCount = 0
                var totalProfit = 0.0
                var firstError: String? = null
                items.forEachIndexed { idx, entry ->
                    val res = repository.recordSale(
                        workspaceOwnerId = workspaceOwnerId,
                        product = entry.product,
                        quantity = entry.quantity,
                        finalUnitSalePriceUsd = entry.finalUnitPriceUsd,
                        channel = channel,
                        customerNote = customerNote,
                        customerName = cleanName,
                        customerPhone = cleanPhone,
                        isPendingShipment = isPendingShipment,
                        orderGroupId = orderGroupId,
                        isPaid = isPaid,
                        shippingCarrier = shippingCarrier,
                        trackingNumber = trackingNumber,
                        paymentMethod = paymentMethod,
                        paidAmountUsd = allocatedPaid.getOrNull(idx),
                        commissionRate = commissionRate,
                        bsRateType = bsRateType,
                        bsRateValue = bsRateValue
                    )
                    res.fold(
                        onSuccess = {
                            successCount++
                            totalProfit += channel.calculateNetProfitUsd(
                                unitCostUsd = entry.product.costUsd,
                                unitSalePriceUsd = entry.finalUnitPriceUsd,
                                quantity = entry.quantity,
                                commissionRateOverride = commissionRate
                            )
                        },
                        onFailure = { err ->
                            if (firstError == null) {
                                firstError = "${entry.product.title}: ${err.message ?: "error al vender"}"
                            }
                        }
                    )
                }
                if (successCount > 0) {
                    val profitStr = ShareListingHelper.formatSignedUsd(totalProfit)
                    val suffix = if (isPendingShipment) " (Para enviar)" else ""
                    val msg = if (successCount == items.size) {
                        val header = if (successCount == 1) "Venta registrada" else "Venta múltiple ($successCount pub.)"
                        "$header: $profitStr USD de ganancia$suffix"
                    } else {
                        "Se registraron $successCount de ${items.size} publicaciones ($profitStr USD)$suffix. ${firstError.orEmpty()}"
                    }
                    _snackbarEvents.tryEmit(msg)
                    onSold()
                } else {
                    _snackbarEvents.tryEmit(firstError ?: "No se pudieron registrar las ventas.")
                }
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
                val cached = _localPhotosByProduct.value[product.id]
                val cachedIds = cached?.map { it.id }?.toSet() ?: emptySet()
                val localPhotos = if (selectedLocalIds.isNotEmpty()) {
                    if (cached != null && selectedLocalIds.all { it in cachedIds }) {
                        cached
                    } else {
                        repository.getProductPhotosOnce(workspaceOwnerId, product.id).getOrDefault(emptyList())
                            .also { fetched ->
                                _localPhotosByProduct.update { it + (product.id to fetched) }
                            }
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

    fun exportMiniWebCatalog(
        context: Context,
        catalogTitle: String,
        openPreviewOnly: Boolean = false
    ) {
        if (_isSharing.value) return
        val allProducts = (productsState.value as? UiState.Success)?.data.orEmpty()
        val availableProducts = allProducts.filter { it.stock > 0L }
        if (availableProducts.isEmpty()) {
            _snackbarEvents.tryEmit("No hay repuestos disponibles en stock para publicar en la Mini Web.")
            return
        }

        viewModelScope.launch {
            _isSharing.value = true
            try {
                val updatedPhotoMap = _localPhotosByProduct.value.toMutableMap()
                for (product in availableProducts) {
                    if (product.localPhotoIds.isEmpty()) continue
                    val cached = updatedPhotoMap[product.id]
                    val cachedIds = cached?.map { it.id }?.toSet() ?: emptySet()
                    if (cached == null || !product.localPhotoIds.all { it in cachedIds }) {
                        val fetched = repository.getProductPhotosOnce(workspaceOwnerId, product.id)
                            .getOrDefault(emptyList())
                        if (fetched.isNotEmpty()) {
                            updatedPhotoMap[product.id] = fetched
                        }
                    }
                }
                _localPhotosByProduct.value = updatedPhotoMap

                val sanitizedItems = PortableCatalogGenerator.buildSanitizedItems(
                    products = availableProducts,
                    localPhotosByProduct = updatedPhotoMap
                )

                val result = if (openPreviewOnly) {
                    PortableCatalogGenerator.previewMiniWebInBrowser(
                        context = context,
                        catalogTitle = catalogTitle,
                        items = sanitizedItems
                    )
                } else {
                    PortableCatalogGenerator.shareMiniWebCatalog(
                        context = context,
                        catalogTitle = catalogTitle,
                        items = sanitizedItems
                    )
                }
                result.onFailure {
                    _snackbarEvents.tryEmit(
                        if (openPreviewOnly) "No se encontró un navegador para abrir la Mini Web."
                        else "No se pudo compartir la Mini Web."
                    )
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

    companion object {
        private const val TAG = "InventoryVM"

        fun mergePhotosWithThumbnails(
            full: Map<String, List<ProductPhoto>>,
            thumbnails: Map<String, String>
        ): Map<String, List<ProductPhoto>> {
            if (thumbnails.isEmpty()) return full
            var merged: MutableMap<String, List<ProductPhoto>>? = null
            for ((productId, base64) in thumbnails) {
                if (full[productId].isNullOrEmpty() && base64.isNotBlank()) {
                    val target = merged ?: full.toMutableMap().also { merged = it }
                    target[productId] = listOf(
                        ProductPhoto(
                            id = "thumb_$productId",
                            productId = productId,
                            imageBase64 = base64
                        )
                    )
                }
            }
            return merged ?: full
        }
    }
}
