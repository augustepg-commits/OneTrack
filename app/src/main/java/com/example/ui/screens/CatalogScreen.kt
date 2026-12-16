package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.StockBadge
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.GoogleSansFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.OnProfitEmeraldContainer
import com.example.ui.theme.OnStudioVioletContainer
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.StudioBorderStrong
import com.example.ui.theme.StudioGeminiBrush
import com.example.ui.theme.StudioIslandElevated
import com.example.ui.theme.StudioLogoSurface
import com.example.ui.theme.StudioOnAmber
import com.example.ui.theme.StudioOnEmerald
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioVioletContainer
import com.example.ui.viewmodel.CatalogFilter
import com.example.ui.viewmodel.CatalogSummary
import com.example.ui.viewmodel.ProfitSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    isLocalMode: Boolean,
    userEmail: String?,
    productsState: UiState<List<Product>>,
    filteredProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    searchQuery: String,
    selectedFilter: CatalogFilter,
    catalogSummary: CatalogSummary,
    todaySummary: ProfitSummary,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CatalogFilter) -> Unit,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onProductClick: (Product) -> Unit,
    onShareClick: (Product) -> Unit,
    onSellClick: (Product) -> Unit,
    onOpenImportMl: () -> Unit,
    onOpenScanLabel: () -> Unit,
    onOpenAddManual: () -> Unit,
    onOpenSalesTab: () -> Unit,
    onConnectGoogleClick: () -> Unit,
    onSignOutClick: () -> Unit,
    maskedGeminiKey: String? = null,
    onOpenGeminiKeySetup: () -> Unit = {},
    isCollaboratorMode: Boolean = false,
    activeWorkspaceLabel: String = "Mi inventario",
    pendingInvitesCount: Int = 0,
    onOpenPortableCatalog: () -> Unit = {},
    onOpenCollaborators: () -> Unit = {},
    onSwitchToOwnCatalog: () -> Unit = {},
    onOpenBatchComposer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddMenuSheet by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Studio Workspace Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = StudioLogoSurface,
                        border = BorderStroke(1.dp, StudioBorderStrong),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_sheet_logo_1797351368915),
                            contentDescription = "RepuestoTrack",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCollaboratorMode) activeWorkspaceLabel else "Catálogo",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${catalogSummary.totalProducts} items • ${catalogSummary.totalUnits} uds",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GoogleSansFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onOpenPortableCatalog,
                        shape = RoundedCornerShape(12.dp),
                        color = ProfitEmeraldContainer,
                        border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("header_mini_web_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = "Mini Web y Catálogo Cliente",
                                tint = ProfitEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenScanLabel,
                        shape = RoundedCornerShape(12.dp),
                        color = StudioVioletContainer,
                        border = BorderStroke(1.dp, StudioGeminiBrush),
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("header_scan_label_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Escanear etiqueta con IA",
                                tint = StudioViolet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box {
                        BadgedBox(
                            badge = {
                                if (pendingInvitesCount > 0) {
                                    Badge(
                                        containerColor = MercadoAmber,
                                        contentColor = StudioOnAmber
                                    ) {
                                        Text(
                                            text = pendingInvitesCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GoogleSansFamily,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }
                            }
                        ) {
                            Surface(
                                onClick = { showAccountMenu = true },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("account_menu_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val initial = userEmail?.firstOrNull()?.uppercaseChar()?.toString() ?: "R"
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showAccountMenu,
                            onDismissRequest = { showAccountMenu = false },
                            containerColor = StudioIslandElevated
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isLocalMode) "Modo local" else (userEmail ?: "Google"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = { showAccountMenu = false },
                                enabled = false
                            )
                            DropdownMenuItem(
                                text = { Text("Mini Web / Cliente") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Language,
                                        contentDescription = null,
                                        tint = ProfitEmerald
                                    )
                                },
                                onClick = {
                                    showAccountMenu = false
                                    onOpenPortableCatalog()
                                },
                                modifier = Modifier.testTag("portable_catalog_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (pendingInvitesCount > 0) "Equipo ($pendingInvitesCount)"
                                        else "Equipo"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = CobaltPrimary
                                    )
                                },
                                onClick = {
                                    showAccountMenu = false
                                    onOpenCollaborators()
                                },
                                modifier = Modifier.testTag("collaborators_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (maskedGeminiKey != null) "Gemini ($maskedGeminiKey)"
                                        else "Clave Gemini"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = if (maskedGeminiKey != null) ProfitEmerald else StudioViolet
                                    )
                                },
                                onClick = {
                                    showAccountMenu = false
                                    onOpenGeminiKeySetup()
                                },
                                modifier = Modifier.testTag("gemini_key_menu_item")
                            )
                            if (isLocalMode) {
                                DropdownMenuItem(
                                    text = { Text("Conectar Google") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onConnectGoogleClick()
                                    },
                                    modifier = Modifier.testTag("connect_google_menu_item")
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Cerrar sesión") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onSignOutClick()
                                    },
                                    modifier = Modifier.testTag("sign_out_menu_item")
                                )
                            }
                        }
                    }
                }
            }

            if (isCollaboratorMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ProfitEmeraldContainer,
                    border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = ProfitEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Colaborador • $activeWorkspaceLabel",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = OnProfitEmeraldContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onSwitchToOwnCatalog) {
                            Text("El mío")
                        }
                    }
                }
            }

            // Studio Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text("Buscar repuesto o código...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = "Buscar")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("catalog_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CatalogFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (productsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = productsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val allItems = productsState.data
                    if (allItems.isEmpty()) {
                        EmptyCatalogState(
                            onScanLabel = onOpenScanLabel,
                            onImportMl = onOpenImportMl,
                            onAddManual = onOpenAddManual,
                            onOpenBatchComposer = onOpenBatchComposer,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val gridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 164.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (!isCollaboratorMode) {
                                item(
                                    key = "today_profit_banner",
                                    contentType = "today_banner",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    TodayProfitBanner(
                                        todaySummary = todaySummary,
                                        inventoryValueUsd = catalogSummary.totalSaleValueUsd,
                                        onClick = onOpenSalesTab
                                    )
                                }
                            }

                            if (filteredProducts.isEmpty()) {
                                item(
                                    key = "empty_search_card",
                                    contentType = "empty_search",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Text(
                                                text = "Sin resultados",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = filteredProducts,
                                    key = { it.id },
                                    contentType = { "product_card" }
                                ) { product ->
                                    val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64
                                    LaunchedEffect(product.id, product.localPhotoIds) {
                                        if (localThumb == null && product.photoUrls.isEmpty() && product.localPhotoIds.isNotEmpty()) {
                                            onEnsurePhotosLoaded(product)
                                        }
                                    }
                                    ProductCatalogCard(
                                        product = product,
                                        localThumbBase64 = localThumb,
                                        showSellButton = !isCollaboratorMode,
                                        onProductClick = onProductClick,
                                        onShareClick = onShareClick,
                                        onSellClick = onSellClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddMenuSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Agregar repuesto"
                )
            },
            text = { Text("Agregar") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("catalog_main_fab")
        )
    }

    if (showAddMenuSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddMenuSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Agregar repuesto",
                    style = MaterialTheme.typography.titleLarge
                )

                AddMethodCardGrid(
                    scanTag = "fab_scan_label",
                    mlTag = "fab_import_ml",
                    batchTag = "fab_batch_publications",
                    manualTag = "fab_add_manual",
                    onScanLabel = {
                        showAddMenuSheet = false
                        onOpenScanLabel()
                    },
                    onImportMl = {
                        showAddMenuSheet = false
                        onOpenImportMl()
                    },
                    onOpenBatchComposer = {
                        showAddMenuSheet = false
                        onOpenBatchComposer()
                    },
                    onAddManual = {
                        showAddMenuSheet = false
                        onOpenAddManual()
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun AddMethodCardGrid(
    scanTag: String,
    mlTag: String,
    batchTag: String,
    manualTag: String,
    onScanLabel: () -> Unit,
    onImportMl: () -> Unit,
    onOpenBatchComposer: () -> Unit,
    onAddManual: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionChoiceCard(
                icon = Icons.Rounded.PhotoCamera,
                title = "Escanear",
                subtitle = "Etiqueta IA",
                containerColor = StudioVioletContainer,
                contentColor = OnStudioVioletContainer,
                iconTint = StudioViolet,
                border = BorderStroke(1.dp, StudioGeminiBrush),
                onClick = onScanLabel,
                modifier = Modifier
                    .weight(1f)
                    .testTag(scanTag)
            )
            ActionChoiceCard(
                icon = Icons.Rounded.Link,
                title = "Enlace ML",
                subtitle = "1 o varios",
                containerColor = MercadoAmberContainer,
                contentColor = OnMercadoAmberContainer,
                iconTint = MercadoAmber,
                border = BorderStroke(1.dp, MercadoAmber.copy(alpha = 0.45f)),
                onClick = onImportMl,
                modifier = Modifier
                    .weight(1f)
                    .testTag(mlTag)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionChoiceCard(
                icon = Icons.Rounded.DynamicFeed,
                title = "Por lote",
                subtitle = "Sin límite",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                onClick = onOpenBatchComposer,
                modifier = Modifier
                    .weight(1f)
                    .testTag(batchTag)
            )
            ActionChoiceCard(
                icon = Icons.Rounded.EditNote,
                title = "Manual",
                subtitle = "Crear ficha",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                iconTint = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onAddManual,
                modifier = Modifier
                    .weight(1f)
                    .testTag(manualTag)
            )
        }
    }
}

@Composable
private fun ActionChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color,
    border: BorderStroke,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        border = border,
        modifier = modifier.height(92.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TodayProfitBanner(
    todaySummary: ProfitSummary,
    inventoryValueUsd: Double,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_profit_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ProfitEmeraldContainer,
                    border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = "Ganancia de hoy",
                            tint = ProfitEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Hoy",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "+${ShareListingHelper.formatUsd(todaySummary.totalProfitUsd)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GoogleSansFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = ProfitEmerald
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${todaySummary.salesCount} ventas",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ShareListingHelper.formatUsd(inventoryValueUsd),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProductCatalogCard(
    product: Product,
    localThumbBase64: String?,
    showSellButton: Boolean = true,
    onProductClick: (Product) -> Unit,
    onShareClick: (Product) -> Unit,
    onSellClick: (Product) -> Unit
) {
    val handleCardClick = remember(product, onProductClick) { { onProductClick(product) } }
    val handleShareClick = remember(product, onShareClick) { { onShareClick(product) } }
    val handleSellClick = remember(product, onSellClick) { { onSellClick(product) } }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = handleCardClick)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                ProductThumbnailImage(
                    remoteUrl = product.photoUrls.firstOrNull(),
                    localBase64 = localThumbBase64,
                    contentDescription = product.title,
                    modifier = Modifier.fillMaxSize()
                )

                if (product.totalPhotoCount > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${product.totalPhotoCount}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitle = listOf(product.sku, product.vehicleCompatibility)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = ShareListingHelper.formatUsd(product.salePriceUsd),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GoogleSansFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    StockBadge(
                        stock = product.stock,
                        lowStockThreshold = product.lowStockThreshold
                    )
                }

                Text(
                    text = "+${ShareListingHelper.formatUsd(product.unitProfitUsd)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (product.unitProfitUsd >= 0) ProfitEmerald else MaterialTheme.colorScheme.error
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = handleShareClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("card_share_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Enviar al cliente",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Enviar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }

                    if (showSellButton) {
                        Button(
                            onClick = handleSellClick,
                            enabled = product.stock > 0L,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ProfitEmerald,
                                contentColor = StudioOnEmerald
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("card_sell_${product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PointOfSale,
                                contentDescription = "Registrar venta",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vender", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCatalogState(
    onScanLabel: () -> Unit,
    onImportMl: () -> Unit,
    onAddManual: () -> Unit,
    onOpenBatchComposer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797340681885),
                    contentDescription = "Catálogo vacío",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sin repuestos",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Elige cómo empezar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AddMethodCardGrid(
                    scanTag = "empty_scan_label_button",
                    mlTag = "empty_import_ml_button",
                    batchTag = "empty_batch_publications_button",
                    manualTag = "empty_add_manual_button",
                    onScanLabel = onScanLabel,
                    onImportMl = onImportMl,
                    onOpenBatchComposer = onOpenBatchComposer,
                    onAddManual = onAddManual
                )
            }
        }
    }
}
