package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RepuestoDataSource
import com.example.data.ai.GeminiDeveloperApiClient
import com.example.data.ai.PartLabelAiAnalyzer
import com.example.data.ai.PhotoStudioProcessor
import com.example.data.ai.UserGeminiKeyStore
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
import com.example.data.share.ShareListingHelper
import com.google.firebase.ai.type.QuotaExceededException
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
    data class Loading(val isScreenshot: Boolean = false) : MlImportState
    data class Success(val result: ImportedMlProduct, val croppedPhotoUri: Uri? = null) : MlImportState
    data class Challenge(val url: String, val message: String) : MlImportState
    data class Error(val message: String, val fallbackUrl: String? = null) : MlImportState
}

sealed interface AiScanState {
    data object Idle : AiScanState
    data class Loading(val capturedUri: Uri) : AiScanState
    data class Success(val suggestion: AiLabelSuggestion, val capturedUri: Uri) : AiScanState
    data class Error(val message: String, val capturedUri: Uri? = null) : AiScanState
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

class InventoryViewModel(
    private val repository: RepuestoDataSource,
    private val mlImporter: MercadoLibreImporter,
    val currentUserId: String,
    appContext: Context? = null,
    private val devApiClient: GeminiDeveloperApiClient = GeminiDeveloperApiClient(),
    labelAnalyzerOverride: PartLabelAiAnalyzer? = null,
    photoStudioProcessorOverride: PhotoStudioProcessor? = null
) : ViewModel() {

    private val appCtx: Context? = appContext?.applicationContext

    @Volatile
    private var activeUserGeminiKey: String? = appContext?.let {
        UserGeminiKeyStore.getApiKey(it, currentUserId)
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
                UserGeminiKeyStore.saveApiKey(context, currentUserId, cleaned)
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
        UserGeminiKeyStore.clearApiKey(context, currentUserId)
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
                    message = PartLabelAiAnalyzer.formatUserFriendlyAiError(
                        e = e,
                        fallbackMessage = "No se pudo analizar la etiqueta con IA."
                    ),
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
                val cached = _localPhotosByProduct.value[product.id]
                val cachedIds = cached?.map { it.id }?.toSet() ?: emptySet()
                val localPhotos = if (selectedLocalIds.isNotEmpty()) {
                    if (cached != null && selectedLocalIds.all { it in cachedIds }) {
                        cached
                    } else {
                        repository.getProductPhotosOnce(currentUserId, product.id).getOrDefault(emptyList())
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

    fun copyListingText(context: Context, product: Product, includeLinks: Boolean = false) {
        ShareListingHelper.copyListingToClipboard(context, product, includeLinks)
        _snackbarEvents.tryEmit("Ficha copiada al portapapeles.")
    }

    private companion object {
        const val TAG = "InventoryVM"
    }
}
