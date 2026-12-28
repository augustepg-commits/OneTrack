package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.currency.VenezuelaExchangeRateService
import com.example.data.firebase.LiveWebStoreRepository
import com.example.data.firebase.RepuestoRepository
import com.example.data.importer.MercadoLibreImporter
import com.example.data.local.LocalProductEntity
import com.example.data.local.LocalRoomRepuestoRepository
import com.example.data.local.RepuestoDatabase
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.ImportedMlProduct
import com.example.data.model.LiveStoreSlugHelper
import com.example.data.model.OrderLineEditInput
import com.example.data.model.Product
import com.example.data.model.SaleChannel
import com.example.data.model.UiState
import com.example.data.model.WebOrderRecord
import com.example.data.share.BusinessDocumentDraft
import com.example.data.share.BusinessDocumentType
import com.example.data.share.CsvExportHelper
import com.example.data.share.PortableCatalogGenerator
import com.example.data.share.ShareListingHelper
import com.example.data.share.UrlShortenerHelper
import com.example.ui.components.OneStockBottomBar
import com.example.ui.components.OneStockMenuDrawerOverlay
import com.example.ui.components.OneStockSettingsSheet
import com.example.ui.components.OneStockTopBar
import com.example.ui.components.QuickSalePickerSheet
import com.example.ui.screens.AddMethodBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchPublicationsDialog
import com.example.ui.screens.BusinessProfileDialog
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CollaboratorsDialog
import com.example.ui.screens.CustomersDialog
import com.example.ui.screens.DocumentCreatorDialog
import com.example.ui.screens.DocumentsHistoryDialog
import com.example.ui.screens.GeminiAccountKeyDialog
import com.example.ui.screens.ImportMlSheet
import com.example.ui.screens.LocationShareDialog
import com.example.ui.screens.PendingShipmentsDialog
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProductFormSheet
import com.example.ui.screens.RegisterSaleSheet
import com.example.ui.screens.SaleCompletedShareData
import com.example.ui.screens.SaleCompletedShareDialog
import com.example.ui.screens.SaleOrderExtras
import com.example.ui.screens.SalesHistoryScreen
import com.example.ui.screens.SalesProfitScreen
import com.example.ui.screens.SharePortableCatalogDialog
import com.example.ui.screens.ShippingNoteCodec
import com.example.ui.screens.WebOrdersDialog
import com.example.ui.screens.toDraft
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockThemeMode
import com.example.ui.theme.OneStockTheme
import com.example.ui.viewmodel.CatalogFilterState
import com.example.ui.viewmodel.CatalogSortOrder
import com.example.ui.viewmodel.CollaboratorsViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.PendingShipmentOrder
import com.example.ui.viewmodel.SalesViewModel
import com.example.ui.viewmodel.WorkspaceSelection
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private enum class MainTab(val label: String) {
    CATALOG("Inventario"),
    SALES("Estadísticas"),
    SALES_HISTORY("Ventas concretadas")
}

private const val PREFS_NAME = "repuestotrack_prefs"
private const val KEY_LOCAL_MODE = "local_mode_enabled"
private const val KEY_THEME_MODE = "onestock_theme_mode"

class MainActivity : ComponentActivity() {
    companion object {
        @Volatile
        private var isCoilInitialized = false
        private val coilInitLock = Any()

        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        private fun ensureCoilInitialized(appCtx: Context) {
            if (isCoilInitialized) return
            synchronized(coilInitLock) {
                if (isCoilInitialized) return
                Coil.setImageLoader(
                    ImageLoader.Builder(appCtx)
                        .memoryCache {
                            MemoryCache.Builder(appCtx)
                                .maxSizePercent(0.28)
                                .build()
                        }
                        .diskCache {
                            DiskCache.Builder()
                                .directory(appCtx.cacheDir.resolve("coil_image_cache"))
                                .maxSizeBytes(150L * 1024L * 1024L)
                                .build()
                        }
                        .fetcherDispatcher(kotlinx.coroutines.Dispatchers.IO.limitedParallelism(6))
                        .decoderDispatcher(kotlinx.coroutines.Dispatchers.Default.limitedParallelism(3))
                        .allowHardware(true)
                        .allowRgb565(false)
                        .respectCacheHeaders(false)
                        .build()
                )
                isCoilInitialized = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appCtx = applicationContext
        ensureCoilInitialized(appCtx)
        VenezuelaExchangeRateService.init(appCtx)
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

            OneStockTheme(darkTheme = darkTheme) {
                OneStockRoot(
                    darkTheme = darkTheme,
                    themeMode = themeMode,
                    onThemeModeChange = { next ->
                        themeMode = next
                        prefs.edit().putString(KEY_THEME_MODE, next.name).apply()
                    }
                )
            }
        }
        window.decorView.post {
            configureAppCheck(appCtx, intent)
        }
    }
}

@Composable
fun OneStockRoot(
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
    val isSaving by inventoryViewModel.isSaving.collectAsStateWithLifecycle()

    val todaySummary by salesViewModel.todaySummary.collectAsStateWithLifecycle()
    val pendingShipmentsCount by salesViewModel.pendingShipmentsCount.collectAsStateWithLifecycle()
    val businessProfile by salesViewModel.businessProfile.collectAsStateWithLifecycle()
    val customers by if (isCollaboratorMode) {
        remember { mutableStateOf(emptyList<com.example.data.model.CustomerSummary>()) }
    } else {
        salesViewModel.customers.collectAsStateWithLifecycle()
    }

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
    val needsSoldUnitsSort = !isCollaboratorMode && (
        filterState.sortOrder == CatalogSortOrder.SOLD_DESC ||
            filterState.sortOrder == CatalogSortOrder.SOLD_ASC
        )
    LaunchedEffect(needsSoldUnitsSort, salesViewModel, inventoryViewModel) {
        if (needsSoldUnitsSort) {
            salesViewModel.soldUnitsByProduct.collect(inventoryViewModel::updateSoldUnitsByProduct)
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
    var editingDocumentRecord by remember { mutableStateOf<BusinessDocumentRecord?>(null) }
    var prefilledDocumentDraft by remember { mutableStateOf<BusinessDocumentDraft?>(null) }
    var showDocumentsHistoryDialog by remember { mutableStateOf(false) }
    var showBusinessProfileDialog by remember { mutableStateOf(false) }
    var showCustomersDialog by remember { mutableStateOf(false) }
    var showPendingShipmentsDialog by remember { mutableStateOf(false) }
    var showWebOrdersDialog by rememberSaveable { mutableStateOf(false) }
    var showLocationDialog by rememberSaveable { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var prefilledFromMl by remember { mutableStateOf<ImportedMlProduct?>(null) }
    var prefilledCroppedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var prefilledManualUrl by remember { mutableStateOf<String?>(null) }
    var prefilledWarehouseLocation by remember { mutableStateOf("") }
    var sellingItems by remember { mutableStateOf<List<Pair<Product, Int>>>(emptyList()) }
    var sellingInitialCustomerName by remember { mutableStateOf("") }
    var sellingInitialCustomerPhone by remember { mutableStateOf("") }
    var sellingInitialNote by remember { mutableStateOf("") }
    var convertingQuoteId by remember { mutableStateOf<String?>(null) }
    var convertingWebOrderId by remember { mutableStateOf<String?>(null) }
    var completedSaleShareData by remember { mutableStateOf<SaleCompletedShareData?>(null) }

    val catalogGridState = rememberLazyGridState()
    val openImportMlAction = remember(inventoryViewModel) {
        {
            inventoryViewModel.resetImportState()
            showImportMlSheet = true
        }
    }
    val openManualAction = remember {
        {
            editingProduct = null
            prefilledFromMl = null
            prefilledCroppedPhotoUri = null
            prefilledManualUrl = null
            prefilledWarehouseLocation = ""
            showProductFormSheet = true
        }
    }
    val saveEditedOrderAction: (
        PendingShipmentOrder,
        List<OrderLineEditInput>,
        SaleChannel,
        String?,
        String?,
        String?,
        Boolean,
        Boolean,
        SaleOrderExtras,
        () -> Unit
    ) -> Unit = remember(salesViewModel) {
        { order, items, channel, name, phone, note, isPaid, isPending, extras, onDone ->
            salesViewModel.updateOrder(
                order = order,
                updatedItems = items,
                channel = channel,
                customerName = name,
                customerPhone = phone,
                extraNote = note,
                isPaid = isPaid,
                isPendingShipment = isPending,
                shippingCarrier = extras.shippingCarrier,
                trackingNumber = extras.trackingNumber,
                paymentMethod = extras.paymentMethod,
                totalPaidAmountUsd = extras.paidAmountUsd,
                commissionRate = extras.commissionRate,
                bsRateType = extras.bsRateType?.code,
                bsRateValue = extras.bsRateValue,
                onSuccess = onDone
            )
        }
    }

    LaunchedEffect(workspaceOwnerId) {
        selectedProductId = null
        currentTab = MainTab.CATALOG
        sellingItems = emptyList()
        convertingQuoteId = null
        convertingWebOrderId = null
        sellingInitialCustomerName = ""
        sellingInitialCustomerPhone = ""
        sellingInitialNote = ""
        showQuickSalePicker = false
        activeDocumentType = null
        editingDocumentRecord = null
        prefilledDocumentDraft = null
        showDocumentsHistoryDialog = false
        showBusinessProfileDialog = false
        showCustomersDialog = false
        showPendingShipmentsDialog = false
        showWebOrdersDialog = false
        showLocationDialog = false
        completedSaleShareData = null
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

    val isCloudOwner = !isLocalMode && !isCollaboratorMode
    val livePortalPrefs = remember(context, currentUserId) {
        context.getSharedPreferences("onestock_live_portal_$currentUserId", Context.MODE_PRIVATE)
    }
    var livePortalEnabled by remember(currentUserId) {
        mutableStateOf(livePortalPrefs.getBoolean("enabled", false))
    }
    var livePortalSlug by remember(currentUserId) {
        mutableStateOf(livePortalPrefs.getString("slug", "").orEmpty())
    }
    var livePortalBaseUrl by remember(currentUserId) {
        mutableStateOf(
            LiveStoreSlugHelper.resolveInitialBaseUrl(
                livePortalPrefs.getString("base_url", null)
            )
        )
    }
    var isSyncingLivePortal by remember { mutableStateOf(false) }
    var lastLiveSyncLabel by remember { mutableStateOf<String?>(null) }
    var isShorteningLiveUrl by remember { mutableStateOf(false) }
    var shortenedLiveUrl by remember(currentUserId) {
        mutableStateOf(livePortalPrefs.getString("short_url", "").orEmpty())
    }
    var shortenedLiveSourceUrl by remember(currentUserId) {
        mutableStateOf(livePortalPrefs.getString("short_source_url", "").orEmpty())
    }

    val effectiveLiveSlug = remember(livePortalSlug, businessProfile.companyName, currentUserId) {
        if (LiveStoreSlugHelper.isValidSlug(livePortalSlug)) {
            livePortalSlug
        } else {
            LiveStoreSlugHelper.buildSlug(businessProfile.displayCompanyName, currentUserId)
        }
    }

    val liveWebStoreRepo = remember(isCloudOwner, context) {
        if (isCloudOwner) LiveWebStoreRepository(context) else null
    }

    val webOrders by remember(liveWebStoreRepo, effectiveLiveSlug, currentUserId, livePortalEnabled, livePortalSlug) {
        if (liveWebStoreRepo != null && currentUserId.isNotBlank() && (livePortalEnabled || livePortalSlug.isNotBlank())) {
            liveWebStoreRepo.observeWebOrders(effectiveLiveSlug, currentUserId)
        } else {
            flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val newWebOrdersCount = remember(webOrders) {
        webOrders.count { it.isNew }
    }

    var lastNotifiedWebOrderIds by remember(currentUserId) {
        mutableStateOf<Set<String>?>(null)
    }
    LaunchedEffect(webOrders, isCloudOwner) {
        if (!isCloudOwner) return@LaunchedEffect
        val currentNewIds = webOrders.asSequence().filter { it.isNew }.map { it.id }.toSet()
        val prev = lastNotifiedWebOrderIds
        if (prev != null) {
            val arrived = currentNewIds - prev
            if (arrived.isNotEmpty()) {
                val newest = webOrders.firstOrNull { it.id in arrived }
                if (newest != null) {
                    snackbarHostState.showSnackbar("Nuevo pedido web de ${newest.customerName} (#${newest.shortRef})")
                }
            }
        }
        lastNotifiedWebOrderIds = currentNewIds
    }

    LivePortalAutoSyncEffect(
        isCloudOwner = isCloudOwner,
        livePortalEnabled = livePortalEnabled,
        liveWebStoreRepo = liveWebStoreRepo,
        effectiveLiveSlug = effectiveLiveSlug,
        currentUserId = currentUserId,
        productsState = productsState,
        allProducts = allProducts,
        businessProfile = businessProfile,
        localThumbnails = inventoryViewModel.localThumbnails,
        gridState = catalogGridState,
        onSynced = { label -> lastLiveSyncLabel = label }
    )

    if (selectedProduct != null) {
        val localPhotosByProduct by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val isSharing by inventoryViewModel.isSharing.collectAsStateWithLifecycle()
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
                        pendingShipmentsCount = if (isCollaboratorMode) 0 else pendingShipmentsCount,
                        newWebOrdersCount = if (isCollaboratorMode) 0 else newWebOrdersCount,
                        onOpenPendingShipments = remember { { showPendingShipmentsDialog = true } },
                        onOpenWebOrders = remember { { showWebOrdersDialog = true } },
                        onOpenMenu = remember { { showMenuDrawer = true } }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        OneStockBottomBar(
                            isCatalogSelected = currentTab == MainTab.CATALOG,
                            isSalesSelected = false,
                            showSalesAction = !isCollaboratorMode,
                            onSelectCatalog = remember { { currentTab = MainTab.CATALOG } },
                            onAddClick = remember { { showAddMenuSheet = true } },
                            onCreateSaleClick = remember {
                                {
                                    quickSaleStartMulti = false
                                    showQuickSalePicker = true
                                }
                            },
                            onCreateSaleLongPress = remember {
                                {
                                    quickSaleStartMulti = true
                                    showQuickSalePicker = true
                                }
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
                                                MainTab.SALES_HISTORY -> if (selected) Icons.Rounded.Receipt else Icons.Outlined.Receipt
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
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
                                            contentDescription = "Vender"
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
                                NavigationRailItem(
                                    selected = false,
                                    onClick = { showWebOrdersDialog = true },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (newWebOrdersCount > 0) {
                                                    Badge(
                                                        containerColor = ext.warningContainer,
                                                        contentColor = ext.onWarningContainer
                                                    ) {
                                                        Text(newWebOrdersCount.toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ShoppingBag,
                                                contentDescription = "Pedidos web"
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "Web",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag("rail_web_orders")
                                )
                            }
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (fadeIn(animationSpec = tween(220)) +
                                    slideInHorizontally(animationSpec = tween(220)) { w -> dir * (w / 14) }) togetherWith
                                    (fadeOut(animationSpec = tween(160)) +
                                        slideOutHorizontally(animationSpec = tween(160)) { w -> -dir * (w / 14) })
                            },
                            label = "main_tab_transition"
                        ) { activeTab ->
                            when (activeTab) {
                            MainTab.CATALOG -> CatalogScreen(
                                productsState = productsState,
                                filteredProducts = filteredProducts,
                                localThumbnails = inventoryViewModel.localThumbnails,
                                localPhotosByProductFlow = inventoryViewModel.localPhotosByProduct,
                                searchQuery = searchQuery,
                                filterState = filterState,
                                catalogSummary = catalogSummary,
                                todaySummary = todaySummary,
                                isCollaboratorMode = isCollaboratorMode,
                                activeWorkspaceLabel = activeWorkspace.ownerLabel,
                                isSavingSale = isSaving,
                                customers = if (isCollaboratorMode) emptyList() else customers,
                                defaultMlCommissionPercent = businessProfile.mlCommissionPercent,
                                businessProfile = businessProfile,
                                gridState = catalogGridState,
                                onSearchChange = inventoryViewModel::setSearchQuery,
                                onFilterChange = inventoryViewModel::setFilter,
                                onFilterStateChange = inventoryViewModel::updateFilterState,
                                onResetFilters = inventoryViewModel::resetFilters,
                                onEnsurePhotosLoaded = inventoryViewModel::ensureLocalPhotosLoaded,
                                onEnsureThumbnailLoaded = inventoryViewModel::ensureLocalThumbnailLoaded,
                                onProductClick = remember(inventoryViewModel) {
                                    { product -> selectedProductId = product.id }
                                },
                                onShareClick = remember(inventoryViewModel, context) {
                                    { product -> inventoryViewModel.shareProduct(context, product) }
                                },
                                onSellClick = remember(inventoryViewModel) {
                                    { product -> sellingItems = listOf(product to 1) }
                                },
                                onMultiSellConfirm = remember(inventoryViewModel) {
                                    { items, channel, note, customerName, customerPhone, isPendingShipment, isPaid, extras, onDone ->
                                        inventoryViewModel.recordMultiSale(
                                            items = items,
                                            channel = channel,
                                            customerNote = note,
                                            customerName = customerName,
                                            customerPhone = customerPhone,
                                            isPendingShipment = isPendingShipment,
                                            isPaid = isPaid,
                                            shippingCarrier = extras.shippingCarrier,
                                            trackingNumber = extras.trackingNumber,
                                            paymentMethod = extras.paymentMethod,
                                            totalPaidAmountUsd = extras.paidAmountUsd,
                                            commissionRate = extras.commissionRate,
                                            bsRateType = extras.bsRateType?.code,
                                            bsRateValue = extras.bsRateValue,
                                            onSold = {
                                                val parsed = ShippingNoteCodec.parse(note)
                                                completedSaleShareData = SaleCompletedShareData(
                                                    items = items.map {
                                                        ShareListingHelper.ReceiptLineItem(
                                                            title = it.product.title,
                                                            quantity = it.quantity,
                                                            unitPriceUsd = it.finalUnitPriceUsd
                                                        )
                                                    },
                                                    channel = channel,
                                                    customerName = customerName,
                                                    customerIdNumber = parsed.customerIdNumber.takeIf { it.isNotBlank() },
                                                    customerPhone = customerPhone,
                                                    note = parsed.plainNote.takeIf { it.isNotBlank() },
                                                    paymentMethod = extras.paymentMethod,
                                                    isPaid = isPaid,
                                                    shippingCarrier = extras.shippingCarrier,
                                                    shippingDestination = parsed.destinationAgency.takeIf { it.isNotBlank() },
                                                    trackingNumber = extras.trackingNumber,
                                                    isPendingShipment = isPendingShipment,
                                                    paidAmountUsd = extras.paidAmountUsd,
                                                    bsRateType = extras.bsRateType,
                                                    bsRateValue = extras.bsRateValue
                                                )
                                                onDone()
                                            }
                                        )
                                    }
                                },
                                onOpenImportMl = openImportMlAction,
                                onOpenAddManual = openManualAction,
                                onOpenSalesTab = remember { { currentTab = MainTab.SALES } },
                                onExportInventoryCsv = if (!isCollaboratorMode) {
                                    remember(scope, context, allProducts) {
                                        {
                                            scope.launch {
                                                CsvExportHelper.exportInventoryCsv(context, allProducts).onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "No se pudo exportar el inventario.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    }
                                } else null,
                                onSwitchToOwnCatalog = remember(collaboratorsViewModel) {
                                    { collaboratorsViewModel?.switchToOwnWorkspace() ?: Unit }
                                }
                            )
                            MainTab.SALES -> {
                                val salesState by salesViewModel.salesState.collectAsStateWithLifecycle()
                                val selectedPeriod by salesViewModel.selectedPeriod.collectAsStateWithLifecycle()
                                val customDateRange by salesViewModel.customDateRange.collectAsStateWithLifecycle()
                                val selectedChannel by salesViewModel.selectedChannel.collectAsStateWithLifecycle()
                                val profitSummary by salesViewModel.profitSummary.collectAsStateWithLifecycle()
                                val filteredSales by salesViewModel.filteredSales.collectAsStateWithLifecycle()
                                val filteredExpenses by salesViewModel.filteredExpenses.collectAsStateWithLifecycle()
                                SalesProfitScreen(
                                    salesState = salesState,
                                    selectedPeriod = selectedPeriod,
                                    selectedChannel = selectedChannel,
                                    summary = profitSummary,
                                    filteredSales = filteredSales,
                                    catalogSummary = catalogSummary,
                                    allProducts = allProducts,
                                    filteredExpenses = filteredExpenses,
                                    customDateRange = customDateRange,
                                    onPeriodChange = salesViewModel::setPeriod,
                                    onCustomDateRangeChange = salesViewModel::setCustomDateRange,
                                    onChannelChange = salesViewModel::setChannelFilter,
                                    onSaveExpense = { expense -> salesViewModel.saveExpense(expense) },
                                    onDeleteExpense = salesViewModel::deleteExpense,
                                    onOpenProduct = { productId -> selectedProductId = productId },
                                    onOpenCatalogWithFilter = { filter ->
                                        inventoryViewModel.updateFilterState(CatalogFilterState(availability = filter))
                                        currentTab = MainTab.CATALOG
                                    }
                                )
                            }
                            MainTab.SALES_HISTORY -> {
                                val salesState by salesViewModel.salesState.collectAsStateWithLifecycle()
                                val completedOrders by salesViewModel.completedSaleOrders.collectAsStateWithLifecycle()
                                val isUpdatingOrder by salesViewModel.isUpdatingOrder.collectAsStateWithLifecycle()
                                val fullPhotos by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
                                val displayPhotos = remember(fullPhotos, inventoryViewModel.localThumbnails.size) {
                                    InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, inventoryViewModel.localThumbnails)
                                }
                                SalesHistoryScreen(
                                    salesState = salesState,
                                    completedOrders = completedOrders,
                                    allProducts = allProducts,
                                    localPhotosByProduct = displayPhotos,
                                    isUpdatingOrder = isUpdatingOrder,
                                    businessProfile = businessProfile,
                                    customers = customers,
                                    onEnsurePhotosLoaded = inventoryViewModel::ensureLocalThumbnailLoaded,
                                    onToggleOrderPaid = salesViewModel::toggleOrderPaid,
                                    onRecordOrderPayment = { order, isPaid, totalPaid, method ->
                                        salesViewModel.recordOrderPayment(order, isPaid, totalPaid, method)
                                    },
                                    onCreateDeliveryNote = { draft ->
                                        editingDocumentRecord = null
                                        prefilledDocumentDraft = draft
                                        activeDocumentType = BusinessDocumentType.DELIVERY_NOTE
                                    },
                                    onReturnOrderToPending = { saleIds ->
                                        salesViewModel.returnOrderToPendingShipment(saleIds)
                                    },
                                    onSaveEditedOrder = saveEditedOrderAction,
                                    onVoidOrder = salesViewModel::cancelPendingOrder,
                                    onOpenBusinessProfile = { showBusinessProfileDialog = true },
                                    onCreateSaleClick = remember {
                                        {
                                            quickSaleStartMulti = false
                                            showQuickSalePicker = true
                                        }
                                    }
                                )
                            }
                        }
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
                pendingShipmentsCount = if (isCollaboratorMode) 0 else pendingShipmentsCount,
                newWebOrdersCount = if (isCollaboratorMode) 0 else newWebOrdersCount,
                livePortalEnabled = isCloudOwner && livePortalEnabled,
                hasSavedLocation = if (isCollaboratorMode) {
                    remember(context, currentUserId, showLocationDialog) {
                        context.getSharedPreferences("onestock_location_prefs", Context.MODE_PRIVATE)
                            .getString("saved_maps_url_$currentUserId", "")
                            .orEmpty()
                            .isNotBlank()
                    }
                } else {
                    businessProfile.savedMapsUrl.isNotBlank()
                },
                onDismiss = { showMenuDrawer = false },
                onOpenStatsTab = { currentTab = MainTab.SALES },
                onOpenSalesHistory = { currentTab = MainTab.SALES_HISTORY },
                onOpenPortableCatalog = { showPortableCatalogDialog = true },
                onOpenLocationShare = { showLocationDialog = true },
                onOpenCollaborators = { showCollaboratorsDialog = true },
                onSwitchToOwnCatalog = { collaboratorsViewModel?.switchToOwnWorkspace() },
                onCreateQuotation = {
                    editingDocumentRecord = null
                    prefilledDocumentDraft = null
                    activeDocumentType = BusinessDocumentType.QUOTATION
                },
                onCreateDeliveryNote = {
                    editingDocumentRecord = null
                    prefilledDocumentDraft = null
                    activeDocumentType = BusinessDocumentType.DELIVERY_NOTE
                },
                onOpenDocumentsHistory = { showDocumentsHistoryDialog = true },
                onOpenPendingShipments = { showPendingShipmentsDialog = true },
                onOpenWebOrders = { showWebOrdersDialog = true },
                onOpenCustomers = { showCustomersDialog = true },
                onOpenSettings = { showSettingsSheet = true },
                onConnectGoogleClick = onConnectGoogle,
                onSignOutClick = {
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }

    if (showSettingsSheet) {
        val maskedUserGeminiKey by inventoryViewModel.maskedUserGeminiKey.collectAsStateWithLifecycle()
        val mlPct = businessProfile.mlCommissionPercent
        val mlPctStr = if (abs(mlPct - mlPct.roundToLong()) < 0.005) {
            mlPct.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.1f", mlPct).trimEnd('0').trimEnd('.')
        }
        OneStockSettingsSheet(
            themeMode = themeMode,
            maskedGeminiKey = maskedUserGeminiKey,
            businessSubtitle = "${businessProfile.displayCompanyName} · ML $mlPctStr%",
            onOpenBusinessProfile = if (!isCollaboratorMode) {
                { showBusinessProfileDialog = true }
            } else {
                null
            },
            onThemeModeChange = onThemeModeChange,
            onOpenGeminiKeySetup = {
                inventoryViewModel.resetGeminiKeyUiState()
                showGeminiKeyDialog = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showBusinessProfileDialog && !isCollaboratorMode) {
        BusinessProfileDialog(
            profile = businessProfile,
            onSave = { updated, onDone ->
                salesViewModel.saveBusinessProfile(updated, onDone)
            },
            onDismiss = { showBusinessProfileDialog = false }
        )
    }

    if (showLocationDialog) {
        val locationPrefs = remember(context) {
            context.getSharedPreferences("onestock_location_prefs", Context.MODE_PRIVATE)
        }
        val initialUrl = if (isCollaboratorMode) {
            remember(currentUserId, showLocationDialog) {
                locationPrefs.getString("saved_maps_url_$currentUserId", "").orEmpty()
            }
        } else {
            businessProfile.savedMapsUrl
        }
        val initialLabel = if (isCollaboratorMode) {
            remember(currentUserId, showLocationDialog) {
                locationPrefs.getString("saved_maps_label_$currentUserId", "").orEmpty()
            }
        } else {
            businessProfile.savedLocationLabel
        }
        LocationShareDialog(
            companyName = if (isCollaboratorMode) activeWorkspace.ownerLabel else businessProfile.displayCompanyName,
            initialSavedUrl = initialUrl,
            initialSavedLabel = initialLabel,
            onSaveLocation = { url, label, onDone ->
                if (isCollaboratorMode) {
                    locationPrefs.edit()
                        .putString("saved_maps_url_$currentUserId", url)
                        .putString("saved_maps_label_$currentUserId", label)
                        .apply()
                    onDone(Result.success(Unit))
                } else {
                    salesViewModel.saveBusinessProfile(
                        businessProfile.copy(
                            savedMapsUrl = url,
                            savedLocationLabel = label
                        ),
                        onDone
                    )
                }
            },
            onDismiss = { showLocationDialog = false }
        )
    }

    if (showDocumentsHistoryDialog && !isCollaboratorMode) {
        val documents by salesViewModel.documents.collectAsStateWithLifecycle()
        DocumentsHistoryDialog(
            documents = documents,
            businessProfile = businessProfile,
            onEditDocument = { doc ->
                showDocumentsHistoryDialog = false
                editingDocumentRecord = doc
                prefilledDocumentDraft = null
                activeDocumentType = if (doc.type == BusinessDocumentRecord.TYPE_DELIVERY_NOTE) {
                    BusinessDocumentType.DELIVERY_NOTE
                } else {
                    BusinessDocumentType.QUOTATION
                }
            },
            onConvertToDeliveryNote = { doc ->
                showDocumentsHistoryDialog = false
                editingDocumentRecord = null
                prefilledDocumentDraft = doc.toDraft(BusinessDocumentType.DELIVERY_NOTE)
                activeDocumentType = BusinessDocumentType.DELIVERY_NOTE
            },
            onConvertToSale = { doc ->
                val matched = doc.decodedItems.mapNotNull { snap ->
                    val desc = snap.description.trim()
                    val prod = allProducts.firstOrNull {
                        it.stock > 0L && it.title.trim().equals(desc, ignoreCase = true)
                    } ?: allProducts.firstOrNull {
                        it.stock > 0L && (it.title.contains(desc, ignoreCase = true) || desc.contains(it.title, ignoreCase = true))
                    }
                    if (prod != null) {
                        val qty = snap.quantity.coerceIn(1, prod.stock.toInt().coerceAtLeast(1))
                        val adjusted = if (snap.unitPriceUsd > 0.0) prod.copy(salePriceUsd = snap.unitPriceUsd) else prod
                        adjusted to qty
                    } else {
                        null
                    }
                }
                showDocumentsHistoryDialog = false
                if (matched.isEmpty()) {
                    Toast.makeText(
                        context,
                        "No hay artículos con stock que coincidan con la cotización.",
                        Toast.LENGTH_LONG
                    ).show()
                    currentTab = MainTab.CATALOG
                } else {
                    convertingQuoteId = doc.id
                    sellingInitialCustomerName = doc.customerName
                    sellingInitialCustomerPhone = doc.customerPhone
                    sellingInitialNote = ShippingNoteCodec.compose(
                        customerIdNumber = doc.customerTaxId,
                        destinationAgency = doc.customerAddress,
                        shippingCarrier = null,
                        plainNote = doc.note
                    ).orEmpty()
                    sellingItems = matched
                }
            },
            onDeleteDocument = { doc, onDone ->
                salesViewModel.deleteDocument(doc, onDone)
            },
            onDismiss = { showDocumentsHistoryDialog = false }
        )
    }

    if (showCustomersDialog && !isCollaboratorMode) {
        val allSaleOrders by salesViewModel.allSaleOrders.collectAsStateWithLifecycle()
        val documents by salesViewModel.documents.collectAsStateWithLifecycle()
        CustomersDialog(
            customers = customers,
            allOrders = allSaleOrders,
            documents = documents,
            onOpenOrder = { order ->
                showCustomersDialog = false
                if (order.isPendingShipment) {
                    showPendingShipmentsDialog = true
                } else {
                    currentTab = MainTab.SALES_HISTORY
                }
            },
            onOpenDocument = { doc ->
                showCustomersDialog = false
                editingDocumentRecord = doc
                prefilledDocumentDraft = null
                activeDocumentType = if (doc.type == BusinessDocumentRecord.TYPE_DELIVERY_NOTE) {
                    BusinessDocumentType.DELIVERY_NOTE
                } else {
                    BusinessDocumentType.QUOTATION
                }
            },
            onDismiss = { showCustomersDialog = false }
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
        val fullPhotos by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val displayPhotos = remember(fullPhotos, inventoryViewModel.localThumbnails.size) {
            InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, inventoryViewModel.localThumbnails)
        }
        val docTypeCode = if (currentDocumentType == BusinessDocumentType.DELIVERY_NOTE) {
            BusinessDocumentRecord.TYPE_DELIVERY_NOTE
        } else {
            BusinessDocumentRecord.TYPE_QUOTATION
        }
        DocumentCreatorDialog(
            documentType = currentDocumentType,
            allProducts = allProducts,
            localPhotosByProduct = displayPhotos,
            businessProfile = businessProfile,
            existingDocument = editingDocumentRecord,
            prefillDraft = prefilledDocumentDraft,
            suggestedSequence = editingDocumentRecord?.sequenceNumber
                ?: salesViewModel.nextDocumentSequence(docTypeCode),
            customers = if (isCollaboratorMode) emptyList() else customers,
            onSaveDocument = if (!isCollaboratorMode) {
                { record, onDone -> salesViewModel.saveDocument(record, onDone) }
            } else {
                null
            },
            onDismiss = {
                activeDocumentType = null
                editingDocumentRecord = null
                prefilledDocumentDraft = null
            }
        )
    }

    if (showPendingShipmentsDialog && !isCollaboratorMode) {
        val pendingShipmentOrders by salesViewModel.pendingShipmentOrders.collectAsStateWithLifecycle()
        val isUpdatingOrder by salesViewModel.isUpdatingOrder.collectAsStateWithLifecycle()
        val fullPhotos by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val displayPhotos = remember(fullPhotos, inventoryViewModel.localThumbnails.size) {
            InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, inventoryViewModel.localThumbnails)
        }
        PendingShipmentsDialog(
            orders = pendingShipmentOrders,
            allProducts = allProducts,
            localPhotosByProduct = displayPhotos,
            isUpdatingOrder = isUpdatingOrder,
            businessProfile = businessProfile,
            customers = customers,
            onEnsurePhotosLoaded = inventoryViewModel::ensureLocalThumbnailLoaded,
            onToggleOrderPaid = salesViewModel::toggleOrderPaid,
            onRecordOrderPayment = { order, isPaid, totalPaid, method ->
                salesViewModel.recordOrderPayment(order, isPaid, totalPaid, method)
            },
            onCreateDeliveryNote = { draft ->
                editingDocumentRecord = null
                prefilledDocumentDraft = draft
                activeDocumentType = BusinessDocumentType.DELIVERY_NOTE
            },
            onSaveEditedOrder = saveEditedOrderAction,
            onCancelOrder = salesViewModel::cancelPendingOrder,
            onMarkOrderShipped = { saleIds, carrier, tracking, proofBase64 ->
                salesViewModel.markOrderShipped(
                    saleIds = saleIds,
                    shippingCarrier = carrier,
                    trackingNumber = tracking,
                    dispatchProofBase64 = proofBase64
                )
            },
            onOpenBusinessProfile = { showBusinessProfileDialog = true },
            onDismiss = { showPendingShipmentsDialog = false }
        )
    }

    if (showQuickSalePicker) {
        val fullPhotos by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val displayPhotos = remember(fullPhotos, inventoryViewModel.localThumbnails.size) {
            InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, inventoryViewModel.localThumbnails)
        }
        QuickSalePickerSheet(
            availableProducts = availableProducts,
            localPhotosByProduct = displayPhotos,
            todaySummary = todaySummary,
            startInMultiSelect = quickSaleStartMulti,
            onSelectProductForSale = { product -> sellingItems = listOf(product to 1) },
            onSelectMultipleForSale = { items -> sellingItems = items },
            onOpenSalesStats = { currentTab = MainTab.SALES },
            onDismiss = { showQuickSalePicker = false }
        )
    }

    if (showImportMlSheet) {
        val importState by inventoryViewModel.importState.collectAsStateWithLifecycle()
        val batchState by inventoryViewModel.batchState.collectAsStateWithLifecycle()
        val maskedUserGeminiKey by inventoryViewModel.maskedUserGeminiKey.collectAsStateWithLifecycle()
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
        val batchState by inventoryViewModel.batchState.collectAsStateWithLifecycle()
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
        val localPhotosByProduct by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val photoStudioState by inventoryViewModel.photoStudioState.collectAsStateWithLifecycle()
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
        val fullPhotos by inventoryViewModel.localPhotosByProduct.collectAsStateWithLifecycle()
        val displayPhotos = remember(fullPhotos, inventoryViewModel.localThumbnails.size) {
            InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, inventoryViewModel.localThumbnails)
        }
        RegisterSaleSheet(
            initialItems = sellingItems,
            availableProducts = availableProducts,
            localPhotosByProduct = displayPhotos,
            isSaving = isSaving,
            customers = if (isCollaboratorMode) emptyList() else customers,
            defaultMlCommissionPercent = businessProfile.mlCommissionPercent,
            businessProfile = businessProfile,
            initialCustomerName = sellingInitialCustomerName,
            initialCustomerPhone = sellingInitialCustomerPhone,
            initialNote = sellingInitialNote,
            onOpenBusinessProfile = if (!isCollaboratorMode) {
                { showBusinessProfileDialog = true }
            } else null,
            onConfirmSale = { items, channel, note, customerName, customerPhone, isPendingShipment, isPaid, extras ->
                val clearSaleState: () -> Unit = {
                    val parsedNote = ShippingNoteCodec.parse(note)
                    completedSaleShareData = SaleCompletedShareData(
                        items = items.map {
                            ShareListingHelper.ReceiptLineItem(
                                title = it.product.title,
                                quantity = it.quantity,
                                unitPriceUsd = it.finalUnitPriceUsd
                            )
                        },
                        channel = channel,
                        customerName = customerName,
                        customerIdNumber = parsedNote.customerIdNumber.takeIf { it.isNotBlank() },
                        customerPhone = customerPhone,
                        note = parsedNote.plainNote.takeIf { it.isNotBlank() },
                        paymentMethod = extras.paymentMethod,
                        isPaid = isPaid,
                        shippingCarrier = extras.shippingCarrier,
                        shippingDestination = parsedNote.destinationAgency.takeIf { it.isNotBlank() },
                        trackingNumber = extras.trackingNumber,
                        isPendingShipment = isPendingShipment,
                        paidAmountUsd = extras.paidAmountUsd,
                        bsRateType = extras.bsRateType,
                        bsRateValue = extras.bsRateValue
                    )
                    val quoteId = convertingQuoteId
                    if (!quoteId.isNullOrBlank()) {
                        salesViewModel.markDocumentConverted(quoteId)
                    }
                    val webOrderId = convertingWebOrderId
                    if (!webOrderId.isNullOrBlank() && liveWebStoreRepo != null) {
                        scope.launch {
                            liveWebStoreRepo.updateWebOrderStatus(
                                storeSlug = effectiveLiveSlug,
                                orderId = webOrderId,
                                newStatus = WebOrderRecord.STATUS_CONVERTED
                            )
                        }
                    }
                    convertingQuoteId = null
                    convertingWebOrderId = null
                    sellingInitialCustomerName = ""
                    sellingInitialCustomerPhone = ""
                    sellingInitialNote = ""
                    sellingItems = emptyList()
                }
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
                        isPendingShipment = isPendingShipment,
                        isPaid = isPaid,
                        shippingCarrier = extras.shippingCarrier,
                        trackingNumber = extras.trackingNumber,
                        paymentMethod = extras.paymentMethod,
                        paidAmountUsd = extras.paidAmountUsd,
                        commissionRate = extras.commissionRate,
                        bsRateType = extras.bsRateType?.code,
                        bsRateValue = extras.bsRateValue,
                        onSold = clearSaleState
                    )
                } else {
                    inventoryViewModel.recordMultiSale(
                        items = items,
                        channel = channel,
                        customerNote = note,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        isPendingShipment = isPendingShipment,
                        isPaid = isPaid,
                        shippingCarrier = extras.shippingCarrier,
                        trackingNumber = extras.trackingNumber,
                        paymentMethod = extras.paymentMethod,
                        totalPaidAmountUsd = extras.paidAmountUsd,
                        commissionRate = extras.commissionRate,
                        bsRateType = extras.bsRateType?.code,
                        bsRateValue = extras.bsRateValue,
                        onSold = clearSaleState
                    )
                }
            },
            onDismiss = {
                convertingQuoteId = null
                convertingWebOrderId = null
                sellingInitialCustomerName = ""
                sellingInitialCustomerPhone = ""
                sellingInitialNote = ""
                sellingItems = emptyList()
            }
        )
    }

    val pendingShareAfterSale = completedSaleShareData
    if (pendingShareAfterSale != null) {
        SaleCompletedShareDialog(
            data = pendingShareAfterSale,
            businessProfile = businessProfile,
            onOpenBusinessProfile = if (!isCollaboratorMode) {
                {
                    completedSaleShareData = null
                    showBusinessProfileDialog = true
                }
            } else null,
            onDismiss = { completedSaleShareData = null }
        )
    }

    if (showGeminiKeyDialog) {
        val maskedUserGeminiKey by inventoryViewModel.maskedUserGeminiKey.collectAsStateWithLifecycle()
        val geminiKeyUiState by inventoryViewModel.geminiKeyUiState.collectAsStateWithLifecycle()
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
        val isSharing by inventoryViewModel.isSharing.collectAsStateWithLifecycle()
        val defaultStoreTitle = if (isCollaboratorMode) {
            activeWorkspace.ownerLabel
        } else {
            businessProfile.displayCompanyName.takeIf { it != "Mi Negocio" } ?: "Catálogo de Repuestos"
        }
        val currentPortalUrl = LiveStoreSlugHelper.buildPortalUrl(livePortalBaseUrl, effectiveLiveSlug)
        val validShortUrl = if (shortenedLiveSourceUrl == currentPortalUrl) shortenedLiveUrl else ""
        SharePortableCatalogDialog(
            availableCount = availableProducts.size,
            defaultCatalogTitle = defaultStoreTitle,
            isBusy = isSharing,
            isCloudOwner = isCloudOwner,
            livePortalEnabled = livePortalEnabled,
            livePortalSlug = effectiveLiveSlug,
            livePortalBaseUrl = livePortalBaseUrl,
            isSyncingLive = isSyncingLivePortal,
            lastSyncLabel = lastLiveSyncLabel,
            newWebOrdersCount = newWebOrdersCount,
            shortenedUrl = validShortUrl,
            suggestedShortAlias = UrlShortenerHelper.suggestAlias(effectiveLiveSlug),
            isShorteningUrl = isShorteningLiveUrl,
            onShortenLiveUrl = { longUrl, customAlias ->
                isShorteningLiveUrl = true
                scope.launch {
                    val result = UrlShortenerHelper.shorten(longUrl, customAlias)
                    result.onSuccess { shortened ->
                        shortenedLiveUrl = shortened.shortUrl
                        shortenedLiveSourceUrl = longUrl
                        livePortalPrefs.edit()
                            .putString("short_url", shortened.shortUrl)
                            .putString("short_source_url", longUrl)
                            .apply()
                        val msg = if (shortened.usedCustomAlias) {
                            "Enlace corto creado: ${shortened.shortUrl}"
                        } else {
                            "Enlace corto creado con ${shortened.provider} (el alias ya estaba en uso o no aplicaba)"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "No se pudo acortar el enlace.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    isShorteningLiveUrl = false
                }
            },
            onToggleLivePortal = { enabled, storeName, baseUrl ->
                val repo = liveWebStoreRepo ?: return@SharePortableCatalogDialog
                val cleanBase = baseUrl.trim().ifBlank { LiveStoreSlugHelper.DEFAULT_HOSTING_BASE_URL }
                livePortalBaseUrl = cleanBase
                isSyncingLivePortal = true
                scope.launch {
                    val slugToUse = if (LiveStoreSlugHelper.isValidSlug(livePortalSlug)) {
                        livePortalSlug
                    } else {
                        LiveStoreSlugHelper.buildSlug(storeName, currentUserId)
                    }
                    val cfgRes = repo.upsertStoreConfig(
                        storeSlug = slugToUse,
                        ownerUid = currentUserId,
                        profile = businessProfile,
                        enabled = enabled,
                        storeNameOverride = storeName
                    )
                    if (cfgRes.isSuccess) {
                        livePortalSlug = slugToUse
                        livePortalEnabled = enabled
                        livePortalPrefs.edit()
                            .putBoolean("enabled", enabled)
                            .putString("slug", slugToUse)
                            .putString("base_url", cleanBase)
                            .apply()
                        if (enabled) {
                            val syncRes = repo.syncCatalogItems(
                                storeSlug = slugToUse,
                                ownerUid = currentUserId,
                                products = allProducts,
                                localThumbnails = inventoryViewModel.localThumbnails
                            )
                            syncRes.onSuccess { count ->
                                val fmt = SimpleDateFormat("HH:mm", Locale.US)
                                lastLiveSyncLabel = "Sincronizado ${fmt.format(Date())} · $count disp."
                                Toast.makeText(context, "Portal en vivo activado ($count repuestos)", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Error al sincronizar productos.", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "Portal en vivo pausado", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(
                            context,
                            cfgRes.exceptionOrNull()?.message ?: "No se pudo actualizar el portal.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    isSyncingLivePortal = false
                }
            },
            onSyncLiveNow = { storeName, baseUrl ->
                val repo = liveWebStoreRepo ?: return@SharePortableCatalogDialog
                val cleanBase = baseUrl.trim().ifBlank { LiveStoreSlugHelper.DEFAULT_HOSTING_BASE_URL }
                livePortalBaseUrl = cleanBase
                livePortalPrefs.edit().putString("base_url", cleanBase).apply()
                isSyncingLivePortal = true
                scope.launch {
                    val cfgRes = repo.upsertStoreConfig(
                        storeSlug = effectiveLiveSlug,
                        ownerUid = currentUserId,
                        profile = businessProfile,
                        enabled = true,
                        storeNameOverride = storeName
                    )
                    if (cfgRes.isSuccess) {
                        val syncRes = repo.syncCatalogItems(
                            storeSlug = effectiveLiveSlug,
                            ownerUid = currentUserId,
                            products = allProducts,
                            localThumbnails = inventoryViewModel.localThumbnails
                        )
                        syncRes.onSuccess { count ->
                            val fmt = SimpleDateFormat("HH:mm", Locale.US)
                            lastLiveSyncLabel = "Sincronizado ${fmt.format(Date())} · $count disp."
                            Toast.makeText(context, "Catálogo sincronizado ($count disponibles)", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Error al sincronizar.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, cfgRes.exceptionOrNull()?.message ?: "Error al guardar tienda.", Toast.LENGTH_SHORT).show()
                    }
                    isSyncingLivePortal = false
                }
            },
            onCopyLiveUrl = { url ->
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cb?.setPrimaryClip(ClipData.newPlainText("Enlace de catálogo en vivo", url))
                Toast.makeText(context, "Enlace copiado", Toast.LENGTH_SHORT).show()
            },
            onShareLiveUrlWhatsApp = { url, storeName ->
                val msg = "Mira nuestro catálogo en vivo de $storeName (stock actualizado al momento, carrito y pedido directo):\n$url"
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, msg)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartir enlace del catálogo"))
            },
            onShareLivePortalHtml = { storeName ->
                scope.launch {
                    val res = PortableCatalogGenerator.shareLivePortalHtml(
                        context = context,
                        storeSlug = effectiveLiveSlug,
                        catalogTitle = storeName
                    )
                    res.onFailure { err ->
                        Toast.makeText(context, err.message ?: "No se pudo compartir el portal HTML.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenWebOrders = { showWebOrdersDialog = true },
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

    if (showWebOrdersDialog && isCloudOwner) {
        WebOrdersDialog(
            orders = webOrders,
            allProducts = allProducts,
            livePortalEnabled = livePortalEnabled,
            onOpenLivePortalSettings = { showPortableCatalogDialog = true },
            onConvertToSale = { order ->
                val productsById = allProducts.associateBy { it.id }
                val matched = mutableListOf<Pair<Product, Int>>()
                var skippedOrCapped = false
                order.items.forEach { item ->
                    val realProduct = productsById[item.productId]
                    if (realProduct != null && realProduct.stock > 0L) {
                        val qty = item.quantity.toInt().coerceIn(1, realProduct.stock.toInt().coerceAtLeast(1))
                        if (qty < item.quantity.toInt()) skippedOrCapped = true
                        matched.add(realProduct to qty)
                    } else {
                        skippedOrCapped = true
                    }
                }
                if (matched.isEmpty()) {
                    Toast.makeText(
                        context,
                        "Ninguno de los productos de este pedido tiene stock disponible.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    if (skippedOrCapped) {
                        Toast.makeText(
                            context,
                            "Algunos productos se ajustaron al stock actual.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    showWebOrdersDialog = false
                    convertingQuoteId = null
                    convertingWebOrderId = order.id
                    sellingInitialCustomerName = order.customerName
                    sellingInitialCustomerPhone = order.customerPhone
                    sellingInitialNote = buildString {
                        append("Pedido web #${order.shortRef}")
                        if (order.customerNote.isNotBlank()) {
                            append(" · ")
                            append(order.customerNote)
                        }
                    }
                    sellingItems = matched
                }
            },
            onUpdateStatus = { orderId, newStatus ->
                val repo = liveWebStoreRepo ?: return@WebOrdersDialog
                scope.launch {
                    repo.updateWebOrderStatus(effectiveLiveSlug, orderId, newStatus)
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "No se pudo actualizar el pedido.", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onDeleteOrder = { orderId ->
                val repo = liveWebStoreRepo ?: return@WebOrdersDialog
                scope.launch {
                    repo.deleteWebOrder(effectiveLiveSlug, orderId)
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "No se pudo eliminar el pedido.", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onDismiss = { showWebOrdersDialog = false }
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

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun LivePortalAutoSyncEffect(
    isCloudOwner: Boolean,
    livePortalEnabled: Boolean,
    liveWebStoreRepo: LiveWebStoreRepository?,
    effectiveLiveSlug: String,
    currentUserId: String,
    productsState: UiState<List<Product>>,
    allProducts: List<Product>,
    businessProfile: com.example.data.model.BusinessProfile,
    localThumbnails: Map<String, String>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onSynced: (String) -> Unit
) {
    LaunchedEffect(
        isCloudOwner,
        livePortalEnabled,
        liveWebStoreRepo,
        effectiveLiveSlug,
        currentUserId,
        productsState,
        allProducts,
        businessProfile
    ) {
        if (!isCloudOwner || !livePortalEnabled || liveWebStoreRepo == null || productsState !is UiState.Success) {
            return@LaunchedEffect
        }
        var lastSyncedThumbCount = -1
        combine(
            snapshotFlow { localThumbnails.size }.distinctUntilChanged(),
            snapshotFlow { gridState.isScrollInProgress }.distinctUntilChanged()
        ) { thumbCount, scrolling ->
            thumbCount to scrolling
        }
            .debounce { (_, scrolling) -> if (scrolling) 0L else 6_000L }
            .collectLatest { (thumbCount, scrolling) ->
                if (scrolling || thumbCount == lastSyncedThumbCount) return@collectLatest
                delay(2_000L)
                if (gridState.isScrollInProgress) return@collectLatest
                val configResult = liveWebStoreRepo.upsertStoreConfig(
                    storeSlug = effectiveLiveSlug,
                    ownerUid = currentUserId,
                    profile = businessProfile,
                    enabled = true
                )
                if (configResult.isSuccess) {
                    val syncResult = liveWebStoreRepo.syncCatalogItems(
                        storeSlug = effectiveLiveSlug,
                        ownerUid = currentUserId,
                        products = allProducts,
                        localThumbnails = localThumbnails.toMap()
                    )
                    syncResult.onSuccess { count ->
                        lastSyncedThumbCount = thumbCount
                        val fmt = SimpleDateFormat("HH:mm", Locale.US)
                        onSynced("Sincronizado ${fmt.format(Date())} · $count disp.")
                    }
                }
            }
    }
}
