package com.example

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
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
import com.example.data.share.BusinessDocumentType
import com.example.ui.components.OneStockBottomBar
import com.example.ui.components.OneStockMenuDrawerOverlay
import com.example.ui.components.OneStockSettingsSheet
import com.example.ui.components.OneStockTopBar
import com.example.ui.components.QuickSalePickerSheet
import com.example.ui.screens.AddMethodBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchPublicationsDialog
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CollaboratorsDialog
import com.example.ui.screens.DocumentCreatorDialog
import com.example.ui.screens.GeminiAccountKeyDialog
import com.example.ui.screens.ImportMlSheet
import com.example.ui.screens.PendingShipmentsDialog
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProductFormSheet
import com.example.ui.screens.RegisterSaleSheet
import com.example.ui.screens.SalesHistoryScreen
import com.example.ui.screens.SalesProfitScreen
import com.example.ui.screens.SharePortableCatalogDialog
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockThemeMode
import com.example.ui.theme.RepuestoTrackTheme
import com.example.ui.viewmodel.CollaboratorsViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.SalesViewModel
import com.example.ui.viewmodel.WorkspaceSelection
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(val label: String) {
    CATALOG("Inventario"),
    SALES("Estadísticas"),
    SALES_HISTORY("Ventas")
}

private const val PREFS_NAME = "repuestotrack_prefs"
private const val KEY_LOCAL_MODE = "local_mode_enabled"
private const val KEY_THEME_MODE = "onestock_theme_mode"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appCtx = applicationContext
        Coil.setImageLoader(
            ImageLoader.Builder(appCtx)
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(appCtx.cacheDir.resolve("coil_image_cache"))
                        .maxSizeBytes(50L * 1024L * 1024L)
                        .build()
                }
                .allowRgb565(true)
                .respectCacheHeaders(false)
                .build()
        )
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val prefs = remember(appCtx) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
            var themeMode by remember {
                val saved = prefs.getString(KEY_THEME_MODE, OneStockThemeMode.SYSTEM.name)
                mutableStateOf(
                    runCatching { OneStockThemeMode.valueOf(saved ?: OneStockThemeMode.SYSTEM.name) }
                        .getOrDefault(OneStockThemeMode.SYSTEM)
                )
            }
            val darkTheme = when (themeMode) {
                OneStockThemeMode.SYSTEM -> isSystemInDarkTheme()
                OneStockThemeMode.LIGHT -> false
                OneStockThemeMode.DARK -> true
            }

            RepuestoTrackTheme(darkTheme = darkTheme) {
                RepuestoTrackRoot(
                    darkTheme = darkTheme,
                    themeMode = themeMode,
                    onThemeModeChange = { next ->
                        themeMode = next
                        prefs.edit().putString(KEY_THEME_MODE, next.name).apply()
                    }
                )
            }
        }
    }
}

@Composable
fun RepuestoTrackRoot(
    auth: FirebaseAuth = Firebase.auth,
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: OneStockThemeMode = OneStockThemeMode.SYSTEM,
    onThemeModeChange: (OneStockThemeMode) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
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

    DisposableEffect(view, darkTheme) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
        onDispose {}
    }

    if (user != null) {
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
                userDisplayName = user.displayName,
                isLocalMode = false,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onConnectGoogle = {}
            )
        }
    } else if (isLocalMode) {
        key("local_guest") {
            AuthenticatedRepuestoApp(
                sessionKey = "local_guest",
                currentUserId = LocalProductEntity.LOCAL_USER_ID,
                userEmail = null,
                userDisplayName = null,
                isLocalMode = true,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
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

@Composable
private fun AuthenticatedRepuestoApp(
    sessionKey: String,
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?,
    isLocalMode: Boolean,
    themeMode: OneStockThemeMode,
    onThemeModeChange: (OneStockThemeMode) -> Unit,
    onConnectGoogle: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val collaboratorsViewModel: CollaboratorsViewModel? = if (!isLocalMode) {
        viewModel(
            key = "collab_$sessionKey",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val databaseId = app.getString(R.string.firestore_database_id)
                    CollaboratorsViewModel(
                        repository = RepuestoRepository(FirebaseFirestore.getInstance(databaseId)),
                        signedInUserId = currentUserId,
                        userEmail = userEmail,
                        userDisplayName = userDisplayName,
                        appContext = app
                    )
                }
            }
        )
    } else {
        null
    }

    val activeWorkspaceState = collaboratorsViewModel?.activeWorkspace?.collectAsStateWithLifecycle()
    val myCollaboratorsState = collaboratorsViewModel?.myCollaborators?.collectAsStateWithLifecycle()
    val sentInvitesState = collaboratorsViewModel?.sentInvites?.collectAsStateWithLifecycle()
    val pendingInvitesState = collaboratorsViewModel?.pendingInvitesForMe?.collectAsStateWithLifecycle()
    val joinedWorkspacesState = collaboratorsViewModel?.joinedWorkspaces?.collectAsStateWithLifecycle()
    val latestInviteState = collaboratorsViewModel?.latestInvite?.collectAsStateWithLifecycle()
    val collabBusyState = collaboratorsViewModel?.isBusy?.collectAsStateWithLifecycle()

    val activeWorkspace = activeWorkspaceState?.value ?: WorkspaceSelection(
        ownerUid = currentUserId,
        ownerLabel = "Mi inventario",
        ownerEmail = userEmail
    )
    val workspaceOwnerId = if (isLocalMode) currentUserId else activeWorkspace.ownerUid
    val isCollaboratorMode = !isLocalMode && workspaceOwnerId != currentUserId
    val myCollaborators = myCollaboratorsState?.value.orEmpty()
    val pendingInvitesForMe = pendingInvitesState?.value.orEmpty()

    val inventoryViewModel: InventoryViewModel = viewModel(
        key = "inv_${sessionKey}_ws_$workspaceOwnerId",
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
                    signedInUserId = currentUserId,
                    workspaceOwnerId = workspaceOwnerId,
                    ownerCollaboratorUidsProvider = {
                        myCollaboratorsState?.value?.map { it.collaboratorUid }?.distinct()?.take(10)
                            ?: emptyList()
                    },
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
    val filterState by inventoryViewModel.filterState.collectAsStateWithLifecycle()
    val catalogSummary by inventoryViewModel.catalogSummary.collectAsStateWithLifecycle()
    val localPhotosByProduct by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
    val importState by inventoryViewModel.importState.collectAsStateWithLifecycle()
    val photoStudioState by inventoryViewModel.photoStudioState.collectAsStateWithLifecycle()
    val maskedUserGeminiKey by inventoryViewModel.maskedUserGeminiKey.collectAsStateWithLifecycle()
    val geminiKeyUiState by inventoryViewModel.geminiKeyUiState.collectAsStateWithLifecycle()
    val isSaving by inventoryViewModel.isSaving.collectAsStateWithLifecycle()
    val isSharing by inventoryViewModel.isSharing.collectAsStateWithLifecycle()
    val batchState by inventoryViewModel.batchState.collectAsStateWithLifecycle()

    val salesState by salesViewModel.salesState.collectAsStateWithLifecycle()
    val selectedPeriod by salesViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val selectedChannel by salesViewModel.selectedChannel.collectAsStateWithLifecycle()
    val profitSummary by salesViewModel.profitSummary.collectAsStateWithLifecycle()
    val todaySummary by salesViewModel.todaySummary.collectAsStateWithLifecycle()
    val filteredSales by salesViewModel.filteredSales.collectAsStateWithLifecycle()
    val pendingShipmentOrders by salesViewModel.pendingShipmentOrders.collectAsStateWithLifecycle()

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
    LaunchedEffect(collaboratorsViewModel) {
        collaboratorsViewModel?.events?.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.CATALOG) }
    var selectedProductId by remember { mutableStateOf<String?>(null) }

    var showMenuDrawer by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAddMenuSheet by remember { mutableStateOf(false) }
    var showQuickSalePicker by remember { mutableStateOf(false) }
    var quickSaleStartMulti by remember { mutableStateOf(false) }
    var showImportMlSheet by remember { mutableStateOf(false) }
    var showProductFormSheet by remember { mutableStateOf(false) }
    var showGeminiKeyDialog by remember { mutableStateOf(false) }
    var showCollaboratorsDialog by remember { mutableStateOf(false) }
    var showPortableCatalogDialog by remember { mutableStateOf(false) }
    var showBatchDialog by rememberSaveable { mutableStateOf(false) }
    var activeDocumentType by remember { mutableStateOf<BusinessDocumentType?>(null) }
    var showPendingShipmentsDialog by remember { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var prefilledFromMl by remember { mutableStateOf<ImportedMlProduct?>(null) }
    var prefilledCroppedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var prefilledManualUrl by remember { mutableStateOf<String?>(null) }
    var prefilledWarehouseLocation by remember { mutableStateOf("") }
    var sellingItems by remember { mutableStateOf<List<Pair<Product, Int>>>(emptyList()) }

    val openImportMlAction = {
        inventoryViewModel.resetImportState()
        showImportMlSheet = true
    }
    val openManualAction = {
        editingProduct = null
        prefilledFromMl = null
        prefilledCroppedPhotoUri = null
        prefilledManualUrl = null
        prefilledWarehouseLocation = ""
        showProductFormSheet = true
    }

    LaunchedEffect(workspaceOwnerId) {
        selectedProductId = null
        currentTab = MainTab.CATALOG
        sellingItems = emptyList()
        showQuickSalePicker = false
        activeDocumentType = null
        showPendingShipmentsDialog = false
    }

    val selectedProduct = remember(productsState, selectedProductId) {
        val list = (productsState as? UiState.Success)?.data ?: emptyList()
        selectedProductId?.let { id -> list.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedProductId, productsState) {
        if (selectedProductId != null && productsState is UiState.Success && selectedProduct == null) {
            selectedProductId = null
        }
    }

    val allProducts = remember(productsState) {
        (productsState as? UiState.Success)?.data.orEmpty()
    }
    val availableProducts = remember(allProducts) {
        allProducts.filter { it.stock > 0L }
    }

    if (selectedProduct != null) {
        ProductDetailScreen(
            product = selectedProduct,
            localPhotos = localPhotosByProduct[selectedProduct.id] ?: emptyList(),
            isSharing = isSharing,
            isCollaboratorMode = isCollaboratorMode,
            onBack = { selectedProductId = null },
            onEnsurePhotosLoaded = { inventoryViewModel.ensureLocalPhotosLoaded(selectedProduct) },
            onAdjustStock = { delta -> inventoryViewModel.adjustStock(selectedProduct, delta) },
            onEditClick = {
                editingProduct = selectedProduct
                prefilledFromMl = null
                prefilledCroppedPhotoUri = null
                prefilledManualUrl = null
                prefilledWarehouseLocation = ""
                showProductFormSheet = true
            },
            onDeleteConfirm = {
                inventoryViewModel.deleteProduct(selectedProduct) {
                    selectedProductId = null
                }
            },
            onRegisterSaleClick = {
                sellingItems = listOf(selectedProduct to 1)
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
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        )
    } else {
        if (currentTab != MainTab.CATALOG) {
            BackHandler { currentTab = MainTab.CATALOG }
        }

        val visibleTabs = remember(isCollaboratorMode) {
            if (isCollaboratorMode) listOf(MainTab.CATALOG) else MainTab.entries
        }
        val ext = LocalOneStockColors.current

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    OneStockTopBar(
                        userEmail = userEmail,
                        userDisplayName = userDisplayName,
                        isLocalMode = isLocalMode,
                        isCollaboratorMode = isCollaboratorMode,
                        activeWorkspaceLabel = activeWorkspace.ownerLabel,
                        pendingInvitesCount = pendingInvitesForMe.size,
                        onOpenMenu = { showMenuDrawer = true }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        OneStockBottomBar(
                            isCatalogSelected = currentTab == MainTab.CATALOG,
                            isSalesSelected = currentTab == MainTab.SALES,
                            showSalesAction = !isCollaboratorMode,
                            onSelectCatalog = { currentTab = MainTab.CATALOG },
                            onAddClick = { showAddMenuSheet = true },
                            onCreateSaleClick = {
                                quickSaleStartMulti = false
                                showQuickSalePicker = true
                            },
                            onCreateSaleLongPress = {
                                quickSaleStartMulti = true
                                showQuickSalePicker = true
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = ext.topBarSurface,
                            header = {
                                FloatingActionButton(
                                    onClick = { showAddMenuSheet = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(0.dp),
                                    modifier = Modifier.testTag("rail_add_fab")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Agregar repuesto")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        ) {
                            visibleTabs.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                MainTab.CATALOG -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
                                                MainTab.SALES -> if (selected) Icons.Rounded.AutoGraph else Icons.Outlined.AutoGraph
                                                MainTab.SALES_HISTORY -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                )
                            }
                            if (!isCollaboratorMode) {
                                NavigationRailItem(
                                    selected = false,
                                    onClick = {
                                        quickSaleStartMulti = false
                                        showQuickSalePicker = true
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.PointOfSale,
                                            contentDescription = "Crear venta"
                                        )
                                    },
                                    label = { Text("Vender") },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag("rail_create_sale")
                                )
                            }
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            MainTab.CATALOG -> CatalogScreen(
                                productsState = productsState,
                                filteredProducts = filteredProducts,
                                localPhotosByProduct = localPhotosByProduct,
                                searchQuery = searchQuery,
                                filterState = filterState,
                                catalogSummary = catalogSummary,
                                todaySummary = todaySummary,
                                isCollaboratorMode = isCollaboratorMode,
                                activeWorkspaceLabel = activeWorkspace.ownerLabel,
                                isSavingSale = isSaving,
                                onSearchChange = inventoryViewModel::setSearchQuery,
                                onFilterChange = inventoryViewModel::setFilter,
                                onFilterStateChange = inventoryViewModel::updateFilterState,
                                onResetFilters = inventoryViewModel::resetFilters,
                                onEnsurePhotosLoaded = inventoryViewModel::ensureLocalPhotosLoaded,
                                onProductClick = remember(inventoryViewModel) {
                                    { product -> selectedProductId = product.id }
                                },
                                onShareClick = remember(inventoryViewModel, context) {
                                    { product -> inventoryViewModel.shareProduct(context, product) }
                                },
                                onSellClick = remember(inventoryViewModel) {
                                    { product -> sellingItems = listOf(product to 1) }
                                },
                                onMultiSellConfirm = { items, channel, note, customerName, customerPhone, isPendingShipment, onDone ->
                                    inventoryViewModel.recordMultiSale(
                                        items = items,
                                        channel = channel,
                                        customerNote = note,
                                        customerName = customerName,
                                        customerPhone = customerPhone,
                                        isPendingShipment = isPendingShipment,
                                        onSold = onDone
                                    )
                                },
                                onOpenImportMl = openImportMlAction,
                                onOpenAddManual = openManualAction,
                                onOpenSalesTab = { currentTab = MainTab.SALES },
                                onSwitchToOwnCatalog = {
                                    collaboratorsViewModel?.switchToOwnWorkspace()
                                }
                            )
                            MainTab.SALES -> SalesProfitScreen(
                                salesState = salesState,
                                selectedPeriod = selectedPeriod,
                                selectedChannel = selectedChannel,
                                summary = profitSummary,
                                filteredSales = filteredSales,
                                onPeriodChange = salesViewModel::setPeriod,
                                onChannelChange = salesViewModel::setChannelFilter
                            )
                            MainTab.SALES_HISTORY -> SalesHistoryScreen(
                                salesState = salesState,
                                onVoidSale = salesViewModel::voidSale,
                                onCreateSaleClick = {
                                    quickSaleStartMulti = false
                                    showQuickSalePicker = true
                                }
                            )
                        }
                    }
                }
            }

            OneStockMenuDrawerOverlay(
                visible = showMenuDrawer,
                isLocalMode = isLocalMode,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                isCollaboratorMode = isCollaboratorMode,
                activeWorkspaceLabel = activeWorkspace.ownerLabel,
                pendingInvitesCount = pendingInvitesForMe.size,
                pendingShipmentsCount = if (isCollaboratorMode) 0 else pendingShipmentOrders.size,
                onDismiss = { showMenuDrawer = false },
                onOpenStatsTab = { currentTab = MainTab.SALES },
                onOpenSalesHistory = { currentTab = MainTab.SALES_HISTORY },
                onOpenPortableCatalog = { showPortableCatalogDialog = true },
                onOpenCollaborators = { showCollaboratorsDialog = true },
                onSwitchToOwnCatalog = { collaboratorsViewModel?.switchToOwnWorkspace() },
                onOpenAddMenu = { showAddMenuSheet = true },
                onCreateQuotation = { activeDocumentType = BusinessDocumentType.QUOTATION },
                onCreateDeliveryNote = { activeDocumentType = BusinessDocumentType.DELIVERY_NOTE },
                onOpenPendingShipments = { showPendingShipmentsDialog = true },
                onOpenSettings = { showSettingsSheet = true },
                onConnectGoogleClick = onConnectGoogle,
                onSignOutClick = {
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }

    if (showSettingsSheet) {
        OneStockSettingsSheet(
            themeMode = themeMode,
            maskedGeminiKey = maskedUserGeminiKey,
            onThemeModeChange = onThemeModeChange,
            onOpenGeminiKeySetup = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showAddMenuSheet) {
        AddMethodBottomSheet(
            onImportMl = openImportMlAction,
            onAddManual = openManualAction,
            onDismiss = { showAddMenuSheet = false }
        )
    }

    val currentDocumentType = activeDocumentType
    if (currentDocumentType != null) {
        DocumentCreatorDialog(
            documentType = currentDocumentType,
            allProducts = allProducts,
            localPhotosByProduct = localPhotosByProduct,
            onDismiss = { activeDocumentType = null }
        )
    }

    if (showPendingShipmentsDialog && !isCollaboratorMode) {
        PendingShipmentsDialog(
            orders = pendingShipmentOrders,
            onMarkOrderShipped = { saleIds -> salesViewModel.markOrderShipped(saleIds) },
            onDismiss = { showPendingShipmentsDialog = false }
        )
    }

    if (showQuickSalePicker) {
        QuickSalePickerSheet(
            availableProducts = availableProducts,
            localPhotosByProduct = localPhotosByProduct,
            todaySummary = todaySummary,
            startInMultiSelect = quickSaleStartMulti,
            onSelectProductForSale = { product -> sellingItems = listOf(product to 1) },
            onSelectMultipleForSale = { items -> sellingItems = items },
            onOpenSalesStats = { currentTab = MainTab.SALES },
            onDismiss = { showQuickSalePicker = false }
        )
    }

    if (showImportMlSheet) {
        ImportMlSheet(
            importState = importState,
            activeBatchCount = batchState.items.size,
            onImportClick = { url ->
                inventoryViewModel.importFromMercadoLibre(url)
            },
            onImportBatchUrls = { rawUrls ->
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                inventoryViewModel.enqueueAndExtractMlUrls(rawUrls)
                showBatchDialog = true
            },
            onImportCatalogFile = { uri ->
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                inventoryViewModel.importCatalogFile(
                    context = context,
                    uri = uri
                ) {
                    showBatchDialog = true
                }
            },
            onOpenBatchComposer = {
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                if (batchState.items.isEmpty()) {
                    inventoryViewModel.addEmptyBatchPublication(1)
                }
                showBatchDialog = true
            },
            onImportScreenshot = { uri ->
                inventoryViewModel.importFromScreenshot(context, uri)
            },
            onImportedReady = { imported, croppedUri ->
                showImportMlSheet = false
                inventoryViewModel.resetImportState()
                editingProduct = null
                prefilledFromMl = imported
                prefilledCroppedPhotoUri = croppedUri
                prefilledManualUrl = null
                prefilledWarehouseLocation = ""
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
                prefilledWarehouseLocation = ""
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

    if (showBatchDialog) {
        BatchPublicationsDialog(
            batchState = batchState,
            onEnqueueUrls = { rawUrls, warehouseLoc ->
                inventoryViewModel.enqueueAndExtractMlUrls(rawUrls, warehouseLoc)
            },
            onApplyWarehouseLocation = inventoryViewModel::applyWarehouseLocationToBatch,
            onCancelExtraction = inventoryViewModel::cancelBatchExtraction,
            onAddEmptyRows = inventoryViewModel::addEmptyBatchPublication,
            onDuplicateItem = inventoryViewModel::duplicateBatchItem,
            onUpdateItem = inventoryViewModel::updateBatchItem,
            onAddPhotoUrls = inventoryViewModel::addPhotoUrlsToBatchItem,
            onRemovePhotoUrl = inventoryViewModel::removePhotoUrlFromBatchItem,
            onRemoveItem = inventoryViewModel::removeBatchItem,
            onBrowserExtracted = inventoryViewModel::applyBrowserExtractedToBatchItem,
            onBrowserCaptureBitmapWithAi = { itemId, bmp ->
                inventoryViewModel.applyBitmapAiToBatchItem(context, itemId, bmp)
            },
            onClearQueue = inventoryViewModel::clearBatchQueue,
            onSaveAllSelected = {
                inventoryViewModel.saveAllBatchPublications {
                    if (inventoryViewModel.batchState.value.items.isEmpty()) {
                        showBatchDialog = false
                    }
                }
            },
            onDismiss = { showBatchDialog = false }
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
            prefilledWarehouseLocation = prefilledWarehouseLocation,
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
                    prefilledCroppedPhotoUri = null
                    prefilledManualUrl = null
                    prefilledWarehouseLocation = ""
                }
            },
            onDismiss = {
                showProductFormSheet = false
                editingProduct = null
                prefilledFromMl = null
                prefilledCroppedPhotoUri = null
                prefilledManualUrl = null
                prefilledWarehouseLocation = ""
            }
        )
    }

    if (sellingItems.isNotEmpty()) {
        RegisterSaleSheet(
            initialItems = sellingItems,
            availableProducts = availableProducts,
            localPhotosByProduct = localPhotosByProduct,
            isSaving = isSaving,
            onConfirmSale = { items, channel, note, customerName, customerPhone, isPendingShipment ->
                if (items.size == 1) {
                    val only = items.first()
                    inventoryViewModel.recordSale(
                        product = only.product,
                        quantity = only.quantity,
                        finalUnitPriceUsd = only.finalUnitPriceUsd,
                        channel = channel,
                        customerNote = note,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        isPendingShipment = isPendingShipment
                    ) {
                        sellingItems = emptyList()
                    }
                } else {
                    inventoryViewModel.recordMultiSale(
                        items = items,
                        channel = channel,
                        customerNote = note,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        isPendingShipment = isPendingShipment
                    ) {
                        sellingItems = emptyList()
                    }
                }
            },
            onDismiss = { sellingItems = emptyList() }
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

    if (showPortableCatalogDialog) {
        val defaultStoreTitle = if (isCollaboratorMode) {
            activeWorkspace.ownerLabel
        } else {
            "Catálogo de Repuestos"
        }
        SharePortableCatalogDialog(
            availableCount = availableProducts.size,
            defaultCatalogTitle = defaultStoreTitle,
            isBusy = isSharing,
            onShareMiniWeb = { title ->
                showPortableCatalogDialog = false
                inventoryViewModel.exportMiniWebCatalog(
                    context = context,
                    catalogTitle = title,
                    openPreviewOnly = false
                )
            },
            onPreviewMiniWeb = { title ->
                showPortableCatalogDialog = false
                inventoryViewModel.exportMiniWebCatalog(
                    context = context,
                    catalogTitle = title,
                    openPreviewOnly = true
                )
            },
            onDismiss = { showPortableCatalogDialog = false }
        )
    }

    if (showCollaboratorsDialog) {
        CollaboratorsDialog(
            isLocalMode = isLocalMode,
            signedInUserId = currentUserId,
            activeWorkspace = activeWorkspace,
            myCollaborators = myCollaborators,
            sentInvites = sentInvitesState?.value.orEmpty(),
            pendingInvitesForMe = pendingInvitesForMe,
            joinedWorkspaces = joinedWorkspacesState?.value.orEmpty(),
            latestInvite = latestInviteState?.value,
            isBusy = collabBusyState?.value ?: false,
            onConnectGoogle = onConnectGoogle,
            onCreateInvite = { email ->
                collaboratorsViewModel?.createInvite(email)
            },
            onRevokeInvite = { code ->
                collaboratorsViewModel?.revokeInvite(code)
            },
            onRemoveCollaborator = { member ->
                collaboratorsViewModel?.removeCollaborator(member)
            },
            onAcceptInvite = { code ->
                collaboratorsViewModel?.acceptInvite(code)
            },
            onSwitchWorkspace = { ownerUid, label, email ->
                collaboratorsViewModel?.switchToWorkspace(ownerUid, label, email)
            },
            onLeaveWorkspace = { ws ->
                collaboratorsViewModel?.leaveWorkspace(ws)
            },
            onSyncInventory = {
                collaboratorsViewModel?.syncInventoryForCollaborators()
            },
            onDismiss = { showCollaboratorsDialog = false }
        )
    }
}
