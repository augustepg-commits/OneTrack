package com.example

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.RepuestoDataSource
import com.example.data.firebase.RepuestoRepository
import com.example.data.importer.MercadoLibreImporter
import com.example.data.local.LocalProductEntity
import com.example.data.local.LocalRoomRepuestoRepository
import com.example.data.local.RepuestoDatabase
import com.example.data.model.ImportedMlProduct
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.ui.screens.AiPrefillPayload
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.GeminiAccountKeyDialog
import com.example.ui.screens.ImportMlSheet
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProductFormSheet
import com.example.ui.screens.RegisterSaleSheet
import com.example.ui.screens.SalesProfitScreen
import com.example.ui.screens.ScanLabelSheet
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.RepuestoTrackTheme
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.SalesViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(val label: String) {
    CATALOG("Catálogo"),
    SALES("Ganancias")
}

private const val PREFS_NAME = "repuestotrack_prefs"
private const val KEY_LOCAL_MODE = "local_mode_enabled"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            RepuestoTrackTheme {
                RepuestoTrackRoot()
            }
        }
    }
}

@Composable
fun RepuestoTrackRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var isLocalMode by remember {
        mutableStateOf(prefs.getBoolean(KEY_LOCAL_MODE, false))
    }
    var authVersion by remember { mutableIntStateOf(0) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser ?: if (authVersion > 0) auth.currentUser else null

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, auth) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && auth.currentUser != null && user == null) {
                authVersion++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(view, showSplash) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !showSplash
            controller.isAppearanceLightNavigationBars = !showSplash
        }
        onDispose {}
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 360),
        label = "splash_transition"
    ) { isSplashing ->
        if (isSplashing) {
            SplashScreen(onFinished = { showSplash = false })
        } else if (user != null) {
            if (isLocalMode) {
                LaunchedEffect(user.uid) {
                    isLocalMode = false
                    prefs.edit().putBoolean(KEY_LOCAL_MODE, false).apply()
                }
            }
            key("cloud_${user.uid}") {
                AuthenticatedRepuestoApp(
                    sessionKey = "cloud_${user.uid}",
                    currentUserId = user.uid,
                    userEmail = user.email,
                    isLocalMode = false,
                    onConnectGoogle = {}
                )
            }
        } else if (isLocalMode) {
            key("local_guest") {
                AuthenticatedRepuestoApp(
                    sessionKey = "local_guest",
                    currentUserId = LocalProductEntity.LOCAL_USER_ID,
                    userEmail = null,
                    isLocalMode = true,
                    onConnectGoogle = {
                        isLocalMode = false
                        prefs.edit().putBoolean(KEY_LOCAL_MODE, false).apply()
                    }
                )
            }
        } else {
            AuthScreen(
                onAuthSuccess = {
                    authVersion++
                    isLocalMode = false
                    prefs.edit().putBoolean(KEY_LOCAL_MODE, false).apply()
                },
                onContinueWithoutAccount = {
                    isLocalMode = true
                    prefs.edit().putBoolean(KEY_LOCAL_MODE, true).apply()
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedRepuestoApp(
    sessionKey: String,
    currentUserId: String,
    userEmail: String?,
    isLocalMode: Boolean,
    onConnectGoogle: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val inventoryViewModel: InventoryViewModel = viewModel(
        key = "inv_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dataSource: RepuestoDataSource = if (isLocalMode) {
                    LocalRoomRepuestoRepository(RepuestoDatabase.getInstance(app).repuestoDao())
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    RepuestoRepository(FirebaseFirestore.getInstance(databaseId))
                }
                InventoryViewModel(
                    repository = dataSource,
                    mlImporter = MercadoLibreImporter(),
                    currentUserId = currentUserId,
                    appContext = app
                )
            }
        }
    )

    val salesViewModel: SalesViewModel = viewModel(
        key = "sales_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dataSource: RepuestoDataSource = if (isLocalMode) {
                    LocalRoomRepuestoRepository(RepuestoDatabase.getInstance(app).repuestoDao())
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    RepuestoRepository(FirebaseFirestore.getInstance(databaseId))
                }
                SalesViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val productsState by inventoryViewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by inventoryViewModel.filteredProducts.collectAsStateWithLifecycle()
    val searchQuery by inventoryViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by inventoryViewModel.selectedFilter.collectAsStateWithLifecycle()
    val catalogSummary by inventoryViewModel.catalogSummary.collectAsStateWithLifecycle()
    val localPhotosByProduct by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
    val importState by inventoryViewModel.importState.collectAsStateWithLifecycle()
    val aiScanState by inventoryViewModel.aiScanState.collectAsStateWithLifecycle()
    val photoStudioState by inventoryViewModel.photoStudioState.collectAsStateWithLifecycle()
    val maskedUserGeminiKey by inventoryViewModel.maskedUserGeminiKey.collectAsStateWithLifecycle()
    val geminiKeyUiState by inventoryViewModel.geminiKeyUiState.collectAsStateWithLifecycle()
    val isSaving by inventoryViewModel.isSaving.collectAsStateWithLifecycle()
    val isSharing by inventoryViewModel.isSharing.collectAsStateWithLifecycle()

    val salesState by salesViewModel.salesState.collectAsStateWithLifecycle()
    val selectedPeriod by salesViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val selectedChannel by salesViewModel.selectedChannel.collectAsStateWithLifecycle()
    val profitSummary by salesViewModel.profitSummary.collectAsStateWithLifecycle()
    val todaySummary by salesViewModel.todaySummary.collectAsStateWithLifecycle()
    val filteredSales by salesViewModel.filteredSales.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(inventoryViewModel) {
        inventoryViewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(salesViewModel) {
        salesViewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.CATALOG) }
    var selectedProductId by remember { mutableStateOf<String?>(null) }

    var showImportMlSheet by remember { mutableStateOf(false) }
    var showScanLabelSheet by remember { mutableStateOf(false) }
    var showProductFormSheet by remember { mutableStateOf(false) }
    var showGeminiKeyDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var prefilledFromMl by remember { mutableStateOf<ImportedMlProduct?>(null) }
    var prefilledFromAi by remember { mutableStateOf<AiPrefillPayload?>(null) }
    var prefilledCroppedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var prefilledManualUrl by remember { mutableStateOf<String?>(null) }
    var sellingProduct by remember { mutableStateOf<Product?>(null) }

    val selectedProduct = remember(productsState, selectedProductId) {
        val list = (productsState as? UiState.Success)?.data ?: emptyList()
        selectedProductId?.let { id -> list.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedProductId, productsState) {
        if (selectedProductId != null && productsState is UiState.Success && selectedProduct == null) {
            selectedProductId = null
        }
    }

    if (selectedProduct != null) {
        ProductDetailScreen(
            product = selectedProduct,
            localPhotos = localPhotosByProduct[selectedProduct.id] ?: emptyList(),
            isSharing = isSharing,
            onBack = { selectedProductId = null },
            onEnsurePhotosLoaded = { inventoryViewModel.ensureLocalPhotosLoaded(selectedProduct) },
            onAdjustStock = { delta -> inventoryViewModel.adjustStock(selectedProduct, delta) },
            onEditClick = {
                editingProduct = selectedProduct
                prefilledFromMl = null
                prefilledFromAi = null
                prefilledCroppedPhotoUri = null
                prefilledManualUrl = null
                showProductFormSheet = true
            },
            onDeleteConfirm = {
                inventoryViewModel.deleteProduct(selectedProduct) {
                    selectedProductId = null
                }
            },
            onRegisterSaleClick = {
                sellingProduct = selectedProduct
            },
            onShareToClient = { remoteUrls, localIds, includeLinks ->
                inventoryViewModel.shareProduct(
                    context = context,
                    product = selectedProduct,
                    selectedRemoteUrls = remoteUrls,
                    selectedLocalIds = localIds,
                    includeLinks = includeLinks
                )
            },
            onCopyText = { includeLinks ->
                inventoryViewModel.copyListingText(context, selectedProduct, includeLinks)
            }
        )
    } else {
        if (currentTab == MainTab.SALES) {
            BackHandler { currentTab = MainTab.CATALOG }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(containerColor = Color.White) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                MainTab.CATALOG -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
                                                MainTab.SALES -> if (selected) Icons.Rounded.AutoGraph else Icons.Outlined.AutoGraph
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CobaltPrimary,
                                        selectedTextColor = CobaltPrimary,
                                        indicatorColor = CobaltContainer
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(containerColor = Color.White) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                MainTab.CATALOG -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
                                                MainTab.SALES -> if (selected) Icons.Rounded.AutoGraph else Icons.Outlined.AutoGraph
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CobaltPrimary,
                                        selectedTextColor = CobaltPrimary,
                                        indicatorColor = CobaltContainer
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            MainTab.CATALOG -> CatalogScreen(
                                isLocalMode = isLocalMode,
                                userEmail = userEmail,
                                productsState = productsState,
                                filteredProducts = filteredProducts,
                                localPhotosByProduct = localPhotosByProduct,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                catalogSummary = catalogSummary,
                                todaySummary = todaySummary,
                                onSearchChange = inventoryViewModel::setSearchQuery,
                                onFilterChange = inventoryViewModel::setFilter,
                                onEnsurePhotosLoaded = inventoryViewModel::ensureLocalPhotosLoaded,
                                onProductClick = { product ->
                                    selectedProductId = product.id
                                },
                                onShareClick = { product ->
                                    inventoryViewModel.shareProduct(context, product)
                                },
                                onSellClick = { product ->
                                    sellingProduct = product
                                },
                                onOpenImportMl = {
                                    inventoryViewModel.resetImportState()
                                    showImportMlSheet = true
                                },
                                onOpenScanLabel = {
                                    inventoryViewModel.resetAiScanState()
                                    showScanLabelSheet = true
                                },
                                onOpenAddManual = {
                                    editingProduct = null
                                    prefilledFromMl = null
                                    prefilledFromAi = null
                                    prefilledCroppedPhotoUri = null
                                    prefilledManualUrl = null
                                    showProductFormSheet = true
                                },
                                onOpenSalesTab = { currentTab = MainTab.SALES },
                                onConnectGoogleClick = onConnectGoogle,
                                onSignOutClick = {
                                    signOutUser(credentialManager, scope)
                                },
                                maskedGeminiKey = maskedUserGeminiKey,
                                onOpenGeminiKeySetup = {
                                    inventoryViewModel.resetGeminiKeyUiState()
                                    showGeminiKeyDialog = true
                                }
                            )
                            MainTab.SALES -> SalesProfitScreen(
                                salesState = salesState,
                                selectedPeriod = selectedPeriod,
                                selectedChannel = selectedChannel,
                                summary = profitSummary,
                                filteredSales = filteredSales,
                                onPeriodChange = salesViewModel::setPeriod,
                                onChannelChange = salesViewModel::setChannelFilter,
                                onVoidSale = salesViewModel::voidSale
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScanLabelSheet) {
        ScanLabelSheet(
            scanState = aiScanState,
            onAnalyzePhoto = { uri ->
                inventoryViewModel.analyzeLabelPhoto(context, uri)
            },
            onUseSuggestion = { payload ->
                showScanLabelSheet = false
                inventoryViewModel.resetAiScanState()
                editingProduct = null
                prefilledFromMl = null
                prefilledManualUrl = null
                prefilledCroppedPhotoUri = null
                prefilledFromAi = payload
                showProductFormSheet = true
            },
            maskedGeminiKey = maskedUserGeminiKey,
            onOpenGeminiKeySetup = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = true
            },
            onDismiss = {
                showScanLabelSheet = false
                inventoryViewModel.resetAiScanState()
            }
        )
    }

    if (showImportMlSheet) {
        ImportMlSheet(
            importState = importState,
            onImportClick = inventoryViewModel::importFromMercadoLibre,
            onImportScreenshot = { uri ->
                inventoryViewModel.importFromScreenshot(context, uri)
            },
            onImportedReady = { imported, croppedUri ->
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                editingProduct = null
                prefilledFromAi = null
                prefilledFromMl = imported
                prefilledCroppedPhotoUri = croppedUri
                prefilledManualUrl = null
                showProductFormSheet = true
            },
            onCreateManualWithUrl = { rawUrl ->
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                val importer = MercadoLibreImporter()
                val cleanUrl = importer.normalizeUrl(rawUrl) ?: rawUrl
                val slugTitle = importer.extractTitleSlugFromUrl(cleanUrl)
                val mlvId = importer.extractMlvId(cleanUrl)
                editingProduct = null
                prefilledFromAi = null
                prefilledFromMl = if (slugTitle.isNotBlank() || !mlvId.isNullOrBlank()) {
                    ImportedMlProduct(
                        mlItemId = mlvId.orEmpty(),
                        mlUrl = cleanUrl,
                        title = slugTitle,
                        description = "",
                        salePriceUsd = null,
                        currencyNote = "Completa el precio en USD y fotos.",
                        sku = mlvId.orEmpty(),
                        vehicleCompatibility = "",
                        stock = 1L,
                        photoUrls = emptyList()
                    )
                } else null
                prefilledCroppedPhotoUri = null
                prefilledManualUrl = cleanUrl
                showProductFormSheet = true
            },
            onBrowserExtracted = inventoryViewModel::completeBrowserImport,
            onBrowserCaptureBitmapWithAi = { bmp ->
                inventoryViewModel.importFromBitmapWithAi(context, bmp)
            },
            onResetImportState = inventoryViewModel::resetImportState,
            maskedGeminiKey = maskedUserGeminiKey,
            onOpenGeminiKeySetup = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = true
            },
            onDismiss = {
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
            }
        )
    }

    if (showProductFormSheet) {
        val currentEditing = editingProduct
        val existingPhotos = if (currentEditing != null) {
            localPhotosByProduct[currentEditing.id] ?: emptyList()
        } else {
            emptyList()
        }
        ProductFormSheet(
            editingProduct = currentEditing,
            existingLocalPhotos = existingPhotos,
            prefilledFromMl = prefilledFromMl,
            prefilledManualUrl = prefilledManualUrl,
            prefilledFromAi = prefilledFromAi,
            prefilledCroppedPhotoUri = prefilledCroppedPhotoUri,
            photoStudioState = photoStudioState,
            isSaving = isSaving,
            onAutoEnhanceNewPhotos = { uris, whitenBg, onDone ->
                inventoryViewModel.autoEnhanceUrisLocally(context, uris, whitenBg, onDone)
            },
            onEnhancePhotoLocal = { sourceUri, remoteUrl, whitenBg ->
                inventoryViewModel.enhancePhotoLocally(context, sourceUri, remoteUrl, whitenBg)
            },
            onEnhancePhotoAi = { sourceUri, remoteUrl ->
                inventoryViewModel.enhancePhotoWithAi(context, sourceUri, remoteUrl)
            },
            onResetPhotoStudio = inventoryViewModel::resetPhotoStudio,
            onOpenGeminiKeySetup = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = true
            },
            onSave = { draft, keepIds, newUris, removedIds ->
                inventoryViewModel.saveProduct(
                    context = context,
                    existingProduct = currentEditing,
                    draft = draft,
                    existingLocalPhotoIdsToKeep = keepIds,
                    newPickedUris = newUris,
                    removedLocalPhotoIds = removedIds
                ) {
                    showProductFormSheet = false
                    editingProduct = null
                    prefilledFromMl = null
                    prefilledFromAi = null
                    prefilledCroppedPhotoUri = null
                    prefilledManualUrl = null
                }
            },
            onDismiss = {
                showProductFormSheet = false
                editingProduct = null
                prefilledFromMl = null
                prefilledFromAi = null
                prefilledCroppedPhotoUri = null
                prefilledManualUrl = null
            }
        )
    }

    val activeSelling = sellingProduct
    if (activeSelling != null) {
        RegisterSaleSheet(
            product = activeSelling,
            isSaving = isSaving,
            onConfirmSale = { qty, finalPrice, channel, note ->
                inventoryViewModel.recordSale(
                    product = activeSelling,
                    quantity = qty,
                    finalUnitPriceUsd = finalPrice,
                    channel = channel,
                    customerNote = note
                ) {
                    sellingProduct = null
                }
            },
            onDismiss = { sellingProduct = null }
        )
    }

    if (showGeminiKeyDialog) {
        GeminiAccountKeyDialog(
            userEmail = userEmail,
            maskedCurrentKey = maskedUserGeminiKey,
            keyUiState = geminiKeyUiState,
            onVerifyAndSave = { key ->
                inventoryViewModel.verifyAndSaveGeminiKey(context, key)
            },
            onRemoveKey = {
                inventoryViewModel.clearUserGeminiKey(context)
            },
            onDismiss = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = false
            }
        )
    }
}
