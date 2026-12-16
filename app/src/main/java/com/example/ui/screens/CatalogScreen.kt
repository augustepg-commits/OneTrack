package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.components.QuickStockAdjustSheet
import com.example.ui.components.StockBadge
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.CatalogFilter
import com.example.ui.viewmodel.CatalogFilterState
import com.example.ui.viewmodel.CatalogQuantityFilter
import com.example.ui.viewmodel.CatalogSortOrder
import com.example.ui.viewmodel.CatalogSummary
import com.example.ui.viewmodel.CatalogTypeFilter
import com.example.ui.viewmodel.ProfitSummary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CatalogScreen(
    productsState: UiState<List<Product>>,
    filteredProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    searchQuery: String,
    filterState: CatalogFilterState,
    catalogSummary: CatalogSummary,
    todaySummary: ProfitSummary,
    isCollaboratorMode: Boolean = false,
    activeWorkspaceLabel: String = "Mi inventario",
    onSearchChange: (String) -> Unit,
    onFilterChange: (CatalogFilter) -> Unit,
    onFilterStateChange: (CatalogFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onProductClick: (Product) -> Unit,
    onShareClick: (Product) -> Unit,
    onSellClick: (Product) -> Unit,
    onAdjustStock: (Product, Long) -> Unit,
    onOpenImportMl: () -> Unit,
    onOpenAddManual: () -> Unit,
    onOpenSalesTab: () -> Unit,
    onSwitchToOwnCatalog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val selectedIds = remember { mutableStateListOf<String>() }
    var adjustTargetProduct by remember { mutableStateOf<Product?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val selectionMode = selectedIds.isNotEmpty()
    if (selectionMode) {
        BackHandler { selectedIds.clear() }
    }

    val liveAdjustProduct = remember(adjustTargetProduct, productsState) {
        val target = adjustTargetProduct ?: return@remember null
        val all = (productsState as? UiState.Success)?.data.orEmpty()
        all.firstOrNull { it.id == target.id } ?: target
    }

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
            if (isCollaboratorMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.successContainer,
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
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
                                tint = ext.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Colaborador · $activeWorkspaceLabel",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.onSuccessContainer,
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

            // Pill Search Field + Single Inverted-Pyramid Filter Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "Buscar SKU, pieza o estante...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.surfaceInput,
                        unfocusedContainerColor = ext.surfaceInput,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("catalog_search_input")
                )

                val hasActiveFilters = filterState.activeCount > 0
                BadgedBox(
                    badge = {
                        if (hasActiveFilters) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text(filterState.activeCount.toString())
                            }
                        }
                    }
                ) {
                    Surface(
                        onClick = { showFilterSheet = true },
                        shape = CircleShape,
                        color = if (hasActiveFilters) MaterialTheme.colorScheme.secondaryContainer else ext.surfaceInput,
                        border = BorderStroke(
                            1.dp,
                            if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("catalog_filter_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = "Filtrar inventario",
                                tint = if (hasActiveFilters) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                            onImportMl = onOpenImportMl,
                            onAddManual = onOpenAddManual,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val gridState = rememberLazyGridState()
                        val alertSkusCount = catalogSummary.lowStockCount + catalogSummary.outOfStockCount
                        val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 2.dp,
                                bottom = if (selectionMode) 112.dp else 32.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // 2-column KPI Strip
                            item(
                                key = "kpi_strip",
                                contentType = "kpi_strip",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    KpiStatCard(
                                        label = "Artículos",
                                        value = numberFormatter.format(catalogSummary.totalUnits),
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        icon = Icons.Outlined.Inventory2,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        onClick = { onFilterChange(CatalogFilter.ALL) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiStatCard(
                                        label = "Alertas",
                                        value = "$alertSkusCount SKUs",
                                        valueColor = MaterialTheme.colorScheme.tertiary,
                                        icon = Icons.Outlined.NotificationsActive,
                                        iconTint = MaterialTheme.colorScheme.tertiary,
                                        onClick = { onFilterChange(CatalogFilter.LOW_STOCK) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Section Header + Today Profit shortcut
                            item(
                                key = "section_header",
                                contentType = "section_header",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Publicaciones de inventario",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!isCollaboratorMode) {
                                        Surface(
                                            onClick = onOpenSalesTab,
                                            shape = RoundedCornerShape(999.dp),
                                            color = ext.successContainer,
                                            border = BorderStroke(0.75.dp, ext.success.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("today_profit_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoGraph,
                                                    contentDescription = "Ver ganancias de hoy",
                                                    tint = ext.onSuccessContainer,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Hoy +${ShareListingHelper.formatUsd(todaySummary.totalProfitUsd)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = InstrumentSansFontFamily,
                                                        fontFeatureSettings = "tnum",
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = ext.onSuccessContainer
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Vista cuadrícula",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (filteredProducts.isEmpty()) {
                                item(
                                    key = "empty_search_card",
                                    contentType = "empty_search",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 20.dp)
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
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Prueba con otro SKU, título o filtro",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    val isSelected = product.id in selectedIds
                                    ProductCatalogCard(
                                        product = product,
                                        localThumbBase64 = localThumb,
                                        isSelected = isSelected,
                                        selectionMode = selectionMode,
                                        onProductClick = {
                                            if (selectionMode) {
                                                if (isSelected) selectedIds.remove(product.id)
                                                else selectedIds.add(product.id)
                                            } else {
                                                onProductClick(product)
                                            }
                                        },
                                        onLongClick = {
                                            if (isSelected) selectedIds.remove(product.id)
                                            else selectedIds.add(product.id)
                                        },
                                        onShareClick = { onShareClick(product) },
                                        onAdjustClick = { adjustTargetProduct = product }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multi-selection floating share bar
        AnimatedVisibility(
            visible = selectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = { selectedIds.clear() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar selección",
                            tint = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                    Text(
                        text = "${selectedIds.size} seleccionados",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                    Button(
                        onClick = {
                            val chosen = filteredProducts.filter { it.id in selectedIds }
                            if (chosen.size == 1) {
                                onShareClick(chosen.first())
                            } else if (chosen.isNotEmpty()) {
                                val combined = chosen.joinToString("\n\n---\n\n") { item ->
                                    ShareListingHelper.buildCustomerShareText(item, includeLinks = false)
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, combined)
                                }
                                context.startActivity(
                                    Intent.createChooser(sendIntent, "Compartir ${chosen.size} repuestos")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            selectedIds.clear()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartir")
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        CatalogFilterSheet(
            filterState = filterState,
            totalCount = catalogSummary.totalProducts,
            matchingCount = filteredProducts.size,
            onFilterStateChange = onFilterStateChange,
            onResetFilters = onResetFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    val currentAdjustProduct = liveAdjustProduct
    if (currentAdjustProduct != null) {
        QuickStockAdjustSheet(
            product = currentAdjustProduct,
            showSellButton = !isCollaboratorMode,
            onApplyDelta = { delta ->
                onAdjustStock(currentAdjustProduct, delta)
            },
            onRegisterSale = {
                onSellClick(currentAdjustProduct)
            },
            onOpenDetail = {
                onProductClick(currentAdjustProduct)
            },
            onDismiss = { adjustTargetProduct = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogFilterSheet(
    filterState: CatalogFilterState,
    totalCount: Int,
    matchingCount: Int,
    onFilterStateChange: (CatalogFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Filtrar inventario",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$matchingCount de $totalCount publicaciones",
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (filterState.activeCount > 0) {
                    TextButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("reset_catalog_filters_button")
                    ) {
                        Text("Restablecer")
                    }
                }
            }

            // 1. Disponibilidad
            FilterSectionGroup(title = "Disponibilidad") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogFilter.entries.forEach { option ->
                        FilterOptionChip(
                            label = if (option == CatalogFilter.ALL) "Todos ($totalCount)" else option.label,
                            selected = filterState.availability == option,
                            onClick = { onFilterStateChange(filterState.copy(availability = option)) },
                            modifier = Modifier.testTag("filter_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // 2. Por cantidades
            FilterSectionGroup(title = "Por cantidades") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogQuantityFilter.entries.forEach { option ->
                        FilterOptionChip(
                            label = option.label,
                            selected = filterState.quantity == option,
                            onClick = { onFilterStateChange(filterState.copy(quantity = option)) },
                            modifier = Modifier.testTag("qty_filter_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // 3. Por tipo / canal
            FilterSectionGroup(title = "Por tipo y ficha") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogTypeFilter.entries.forEach { option ->
                        FilterOptionChip(
                            label = option.label,
                            selected = filterState.type == option,
                            onClick = { onFilterStateChange(filterState.copy(type = option)) },
                            modifier = Modifier.testTag("type_filter_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // 4. Ordenar por
            FilterSectionGroup(title = "Ordenar por") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogSortOrder.entries.forEach { option ->
                        FilterOptionChip(
                            label = option.label,
                            selected = filterState.sortOrder == option,
                            onClick = { onFilterStateChange(filterState.copy(sortOrder = option)) },
                            modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_catalog_filters_button")
            ) {
                Text("Ver $matchingCount artículos")
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun FilterSectionGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else ext.surfaceInput,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = InstrumentSansFontFamily,
                fontFeatureSettings = "tnum",
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    valueColor: Color,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = InstrumentSansFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProductCatalogCard(
    product: Product,
    localThumbBase64: String?,
    isSelected: Boolean,
    selectionMode: Boolean,
    onProductClick: () -> Unit,
    onLongClick: () -> Unit,
    onShareClick: () -> Unit,
    onAdjustClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onProductClick,
                onLongClick = onLongClick
            )
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(ext.mediaSurface)
            ) {
                ProductThumbnailImage(
                    remoteUrl = product.photoUrls.firstOrNull(),
                    localBase64 = localThumbBase64,
                    contentDescription = product.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left semantic status badge
                StockBadge(
                    stock = product.stock,
                    lowStockThreshold = product.lowStockThreshold,
                    compactStatusOnly = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )

                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else Color.Black.copy(alpha = 0.45f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Seleccionado",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                } else if (product.totalPhotoCount > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
                                style = OneStockMonoSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val metaLine = listOfNotNull(
                    product.sku.takeIf { it.isNotBlank() },
                    product.warehouseLocation.takeIf { it.isNotBlank() },
                    ShareListingHelper.formatUsd(product.salePriceUsd)
                ).joinToString(" · ")

                Text(
                    text = metaLine,
                    style = OneStockMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${product.stock} uds",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onShareClick)
                                .testTag("card_share_${product.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Enviar al cliente",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onAdjustClick)
                                .testTag("card_adjust_${product.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Ajustar stock o vender",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMethodBottomSheet(
    onImportMl: () -> Unit,
    onAddManual: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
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
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            AddMethodCardGrid(
                mlTag = "fab_import_ml",
                manualTag = "fab_add_manual",
                onImportMl = {
                    onDismiss()
                    onImportMl()
                },
                onAddManual = {
                    onDismiss()
                    onAddManual()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun AddMethodCardGrid(
    mlTag: String,
    manualTag: String,
    onImportMl: () -> Unit,
    onAddManual: () -> Unit
) {
    val ext = LocalOneStockColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ActionChoiceCard(
            icon = Icons.Rounded.Link,
            title = "Enlace ML",
            subtitle = "URL o archivo",
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
            iconTint = ext.warning,
            border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.45f)),
            onClick = onImportMl,
            modifier = Modifier
                .weight(1f)
                .testTag(mlTag)
        )
        ActionChoiceCard(
            icon = Icons.Rounded.EditNote,
            title = "Manual",
            subtitle = "Ficha rápida",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            iconTint = MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            onClick = onAddManual,
            modifier = Modifier
                .weight(1f)
                .testTag(manualTag)
        )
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
        shape = RoundedCornerShape(14.dp),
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
                modifier = Modifier.size(24.dp)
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
private fun EmptyCatalogState(
    onImportMl: () -> Unit,
    onAddManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Column(
        modifier = modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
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
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sin repuestos",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Elige cómo empezar tu inventario",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AddMethodCardGrid(
                    mlTag = "empty_import_ml_button",
                    manualTag = "empty_add_manual_button",
                    onImportMl = onImportMl,
                    onAddManual = onAddManual
                )
            }
        }
    }
}
