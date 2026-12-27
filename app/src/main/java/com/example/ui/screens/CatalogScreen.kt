package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Product
import com.example.data.model.BusinessProfile
import com.example.data.model.CustomerSummary
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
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
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.ProfitSummary
import kotlinx.coroutines.flow.StateFlow
import java.text.NumberFormat
import java.util.Locale

private val CatalogCardShape = RoundedCornerShape(14.dp)
private val CatalogThumbShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
private val CatalogActionShape = RoundedCornerShape(10.dp)
private val CatalogCodeShape = RoundedCornerShape(6.dp)
private val CatalogPillShape = RoundedCornerShape(999.dp)

@androidx.compose.runtime.Immutable
private class CatalogCardTextStyles(
    val title: androidx.compose.ui.text.TextStyle,
    val code: androidx.compose.ui.text.TextStyle,
    val stock: androidx.compose.ui.text.TextStyle,
    val price: androidx.compose.ui.text.TextStyle,
    val vehicle: androidx.compose.ui.text.TextStyle,
    val share: androidx.compose.ui.text.TextStyle,
    val sell: androidx.compose.ui.text.TextStyle,
    val qtyBadge: androidx.compose.ui.text.TextStyle
)

@Composable
fun CatalogScreen(
    productsState: UiState<List<Product>>,
    filteredProducts: List<Product>,
    localThumbnails: Map<String, String> = emptyMap(),
    localPhotosByProductFlow: StateFlow<Map<String, List<ProductPhoto>>>? = null,
    localPhotosByProduct: Map<String, List<ProductPhoto>> = emptyMap(),
    searchQuery: String,
    filterState: CatalogFilterState,
    catalogSummary: CatalogSummary,
    todaySummary: ProfitSummary,
    isCollaboratorMode: Boolean = false,
    activeWorkspaceLabel: String = "Mi inventario",
    isSavingSale: Boolean = false,
    customers: List<CustomerSummary> = emptyList(),
    defaultMlCommissionPercent: Double = BusinessProfile.DEFAULT_ML_COMMISSION_PERCENT,
    businessProfile: BusinessProfile = BusinessProfile.DEFAULT,
    gridState: LazyGridState = rememberLazyGridState(),
    onSearchChange: (String) -> Unit,
    onFilterChange: (CatalogFilter) -> Unit,
    onFilterStateChange: (CatalogFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onEnsureThumbnailLoaded: (Product) -> Unit = onEnsurePhotosLoaded,
    onProductClick: (Product) -> Unit,
    onShareClick: (Product) -> Unit,
    onSellClick: (Product) -> Unit,
    onMultiSellConfirm: (
        items: List<InventoryViewModel.MultiSaleItemInput>,
        channel: SaleChannel,
        customerNote: String?,
        customerName: String?,
        customerPhone: String?,
        isPendingShipment: Boolean,
        isPaid: Boolean,
        extras: SaleOrderExtras,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onOpenImportMl: () -> Unit,
    onOpenAddManual: () -> Unit,
    onOpenSalesTab: () -> Unit,
    onExportInventoryCsv: (() -> Unit)? = null,
    onSwitchToOwnCatalog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val selectedIds = remember { mutableStateMapOf<String, Boolean>() }
    var multiSaleCart by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var showMultiSaleCheckout by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val selectionMode = selectedIds.isNotEmpty()
    val multiSaleMode = multiSaleCart.isNotEmpty()
    if (multiSaleMode) {
        BackHandler { multiSaleCart = emptyMap() }
    } else if (selectionMode) {
        BackHandler { selectedIds.clear() }
    }

    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(allProducts) {
        if (multiSaleCart.isNotEmpty()) {
            val validById = allProducts.associateBy { it.id }
            val cleaned = multiSaleCart.mapNotNull { (id, qty) ->
                val prod = validById[id]
                if (prod != null && prod.stock > 0L) {
                    id to qty.coerceIn(1, prod.stock.toInt())
                } else null
            }.toMap()
            if (cleaned != multiSaleCart) {
                multiSaleCart = cleaned
            }
        }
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
                if (onExportInventoryCsv != null && allProducts.isNotEmpty()) {
                    IconButton(
                        onClick = onExportInventoryCsv,
                        modifier = Modifier.testTag("catalog_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Exportar inventario CSV",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val (lowStockCount, outOfStockCount) = remember(allProducts) {
                var low = 0
                var out = 0
                for (item in allProducts) {
                    if (item.stock <= 0L) out++
                    else if (item.stock <= item.lowStockThreshold) low++
                }
                low to out
            }

            if (filterState.activeCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (filterState.availability != CatalogFilter.ALL) {
                        FilterChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(availability = CatalogFilter.ALL)) },
                            label = { Text(filterState.availability.label) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar filtro", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    if (filterState.type != CatalogTypeFilter.ALL) {
                        FilterChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(type = CatalogTypeFilter.ALL)) },
                            label = { Text(filterState.type.label) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar filtro", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    if (filterState.quantity != CatalogQuantityFilter.ANY) {
                        FilterChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(quantity = CatalogQuantityFilter.ANY)) },
                            label = { Text(filterState.quantity.label) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar filtro", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    if (filterState.sortOrder != CatalogSortOrder.RECENT) {
                        FilterChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(sortOrder = CatalogSortOrder.RECENT)) },
                            label = { Text(filterState.sortOrder.label) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar filtro", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    TextButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("catalog_clear_active_filters_button")
                    ) {
                        Text("Limpiar")
                    }
                }
            } else if (lowStockCount > 0 || outOfStockCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (lowStockCount > 0) {
                        FilterChip(
                            selected = false,
                            onClick = { onFilterStateChange(filterState.copy(availability = CatalogFilter.LOW_STOCK)) },
                            label = {
                                Text(
                                    text = "Stock bajo ($lowStockCount)",
                                    color = ext.warning
                                )
                            },
                            modifier = Modifier.testTag("catalog_quick_low_stock_chip")
                        )
                    }
                    if (outOfStockCount > 0) {
                        FilterChip(
                            selected = false,
                            onClick = { onFilterStateChange(filterState.copy(availability = CatalogFilter.OUT_OF_STOCK)) },
                            label = {
                                Text(
                                    text = "Agotados ($outOfStockCount)",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            modifier = Modifier.testTag("catalog_quick_out_of_stock_chip")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (productsState) {
                is UiState.Loading -> {
                    CatalogLoadingSkeletonGrid()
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
                        val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
                        val typography = MaterialTheme.typography
                        val cardStyles = remember(typography) {
                            CatalogCardTextStyles(
                                title = typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                code = OneStockMonoSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                stock = typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                price = typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                vehicle = typography.bodySmall,
                                share = typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                sell = typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                qtyBadge = typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        val currentOnProductClick by rememberUpdatedState(onProductClick)
                        val currentOnShareClick by rememberUpdatedState(onShareClick)
                        val currentOnSellClick by rememberUpdatedState(onSellClick)
                        val currentIsCollaborator by rememberUpdatedState(isCollaboratorMode)
                        val currentSelectionMode by rememberUpdatedState(selectionMode)
                        val currentMultiSaleMode by rememberUpdatedState(multiSaleMode)

                        val handleCardClick = remember<(Product) -> Unit> {
                            { product: Product ->
                                if (currentMultiSaleMode) {
                                    if (product.stock > 0L) {
                                        val qty = multiSaleCart[product.id] ?: 0
                                        multiSaleCart = if (qty > 0) {
                                            multiSaleCart - product.id
                                        } else {
                                            multiSaleCart + (product.id to 1)
                                        }
                                    }
                                } else if (currentSelectionMode) {
                                    if (selectedIds.containsKey(product.id)) selectedIds.remove(product.id)
                                    else selectedIds[product.id] = true
                                } else {
                                    currentOnProductClick(product)
                                }
                                Unit
                            }
                        }
                        val handleCardLongClick = remember<(Product) -> Unit> {
                            { product: Product ->
                                if (currentMultiSaleMode) {
                                    if (product.stock > 0L) {
                                        val qty = multiSaleCart[product.id] ?: 0
                                        multiSaleCart = if (qty > 0) {
                                            multiSaleCart - product.id
                                        } else {
                                            multiSaleCart + (product.id to 1)
                                        }
                                    }
                                } else {
                                    if (selectedIds.containsKey(product.id)) selectedIds.remove(product.id)
                                    else selectedIds[product.id] = true
                                }
                                Unit
                            }
                        }
                        val handleCardShareClick = remember<(Product) -> Unit> {
                            { product: Product -> currentOnShareClick(product) }
                        }
                        val handleCardSellTap = remember<(Product) -> Unit> {
                            { product: Product ->
                                if (!currentIsCollaborator && product.stock > 0L) {
                                    if (currentMultiSaleMode) {
                                        val maxQty = product.stock.toInt().coerceAtLeast(1)
                                        val currentQty = multiSaleCart[product.id] ?: 0
                                        val next = (currentQty + 1).coerceAtMost(maxQty)
                                        multiSaleCart = multiSaleCart + (product.id to next)
                                    } else {
                                        currentOnSellClick(product)
                                    }
                                }
                            }
                        }
                        val handleCardSellLongPress = remember<(Product) -> Unit> {
                            { product: Product ->
                                if (!currentIsCollaborator && product.stock > 0L) {
                                    selectedIds.clear()
                                    val currentQty = (multiSaleCart[product.id] ?: 0).coerceAtLeast(1)
                                    multiSaleCart = multiSaleCart + (product.id to currentQty)
                                }
                            }
                        }

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 2.dp,
                                bottom = if (selectionMode || multiSaleMode) 112.dp else 32.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Left KPI Card: total individual publications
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
                                        label = "Publicaciones",
                                        value = numberFormatter.format(catalogSummary.totalProducts),
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        icon = Icons.Outlined.Inventory2,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        onClick = { onFilterChange(CatalogFilter.ALL) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("kpi_publications_card")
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
                                        text = if (filterState.activeCount > 0 || searchQuery.isNotBlank()) {
                                            "Resultados (${filteredProducts.size})"
                                        } else {
                                            "Tu catálogo"
                                        },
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
                                                    text = "Hoy ${ShareListingHelper.formatSignedUsd(todaySummary.totalProfitUsd)}",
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
                                    val isSelected = selectedIds.containsKey(product.id)
                                    val multiSaleQty = multiSaleCart[product.id] ?: 0
                                    val remoteUrl = product.photoUrls.firstOrNull()
                                    val cardLocalThumb = if (remoteUrl.isNullOrBlank()) localThumbnails[product.id] else null
                                    ProductCatalogCard(
                                        product = product,
                                        remoteUrl = remoteUrl,
                                        localThumb = cardLocalThumb,
                                        styles = cardStyles,
                                        onEnsureThumbnailLoaded = onEnsureThumbnailLoaded,
                                        isSelected = isSelected,
                                        selectionMode = selectionMode,
                                        multiSaleMode = multiSaleMode,
                                        multiSaleQty = multiSaleQty,
                                        isCollaboratorMode = isCollaboratorMode,
                                        onProductClick = handleCardClick,
                                        onLongClick = handleCardLongClick,
                                        onShareClick = handleCardShareClick,
                                        onSellTap = handleCardSellTap,
                                        onSellLongPress = handleCardSellLongPress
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
            visible = selectionMode && !multiSaleMode,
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
                            val chosen = allProducts.filter { it.id in selectedIds }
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
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Compartir ${chosen.size} repuestos")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "No se encontró una app para compartir.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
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

        // Multi-sale floating cart bar (triggered by long-pressing Vender cash register button)
        val cartProductEntries = remember(multiSaleCart, allProducts) {
            val byId = allProducts.associateBy { it.id }
            multiSaleCart.entries.mapNotNull { (id, qty) ->
                val prod = byId[id]
                if (prod != null && prod.stock > 0L) prod to qty else null
            }
        }
        AnimatedVisibility(
            visible = cartProductEntries.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val totalUnits = cartProductEntries.sumOf { it.second }
            val totalUsd = cartProductEntries.sumOf { (prod, qty) -> prod.salePriceUsd * qty }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { multiSaleCart = emptyMap() },
                        modifier = Modifier.testTag("cancel_multi_sale_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar venta múltiple",
                            tint = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "${cartProductEntries.size} pub. · $totalUnits uds",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ShareListingHelper.formatUsd(totalUsd)} · Toca más tarjetas",
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { showMultiSaleCheckout = true },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = ext.onSuccess
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("multi_sale_checkout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cobrar")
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
            showSalesSort = !isCollaboratorMode,
            onFilterStateChange = onFilterStateChange,
            onResetFilters = onResetFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showMultiSaleCheckout) {
        val byId = remember(allProducts) { allProducts.associateBy { it.id } }
        val checkoutItems = remember(multiSaleCart, byId) {
            multiSaleCart.entries.mapNotNull { (id, qty) ->
                val prod = byId[id]
                if (prod != null && prod.stock > 0L) prod to qty else null
            }
        }
        val availableList = remember(allProducts) {
            allProducts.filter { it.stock > 0L }
        }
        if (checkoutItems.isNotEmpty()) {
            val fullPhotos = if (localPhotosByProductFlow != null) {
                localPhotosByProductFlow.collectAsStateWithLifecycle().value
            } else {
                localPhotosByProduct
            }
            val checkoutPhotos = remember(fullPhotos, localThumbnails.size) {
                InventoryViewModel.mergePhotosWithThumbnails(fullPhotos, localThumbnails)
            }
            RegisterSaleSheet(
                initialItems = checkoutItems,
                availableProducts = availableList,
                localPhotosByProduct = checkoutPhotos,
                isSaving = isSavingSale,
                customers = customers,
                defaultMlCommissionPercent = defaultMlCommissionPercent,
                businessProfile = businessProfile,
                onUpdateExternalQuantity = { productId, nextQty ->
                    multiSaleCart = multiSaleCart + (productId to nextQty)
                },
                onRemoveExternalItem = { productId ->
                    multiSaleCart = multiSaleCart - productId
                },
                onConfirmSale = { items, channel, note, customerName, customerPhone, isPendingShipment, isPaid, extras ->
                    onMultiSellConfirm(items, channel, note, customerName, customerPhone, isPendingShipment, isPaid, extras) {
                        showMultiSaleCheckout = false
                        multiSaleCart = emptyMap()
                    }
                },
                onDismiss = { showMultiSaleCheckout = false }
            )
        } else {
            LaunchedEffect(Unit) { showMultiSaleCheckout = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogFilterSheet(
    filterState: CatalogFilterState,
    totalCount: Int,
    matchingCount: Int,
    showSalesSort: Boolean = true,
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
                        val isSalesSort = option == CatalogSortOrder.SOLD_DESC || option == CatalogSortOrder.SOLD_ASC
                        if (!showSalesSort && isSalesSort) return@forEach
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

@Composable
private fun ProductCardThumbnail(
    product: Product,
    remoteUrl: String?,
    localThumb: String?,
    onEnsureThumbnailLoaded: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    if (remoteUrl.isNullOrBlank() && product.localPhotoIds.isNotEmpty() && localThumb == null) {
        LaunchedEffect(product.id) {
            onEnsureThumbnailLoaded(product)
        }
    }
    ProductThumbnailImage(
        remoteUrl = remoteUrl,
        localBase64 = localThumb,
        contentDescription = product.title,
        modifier = modifier
    )
}

@Composable
private fun CatalogLoadingSkeletonGrid() {
    val ext = LocalOneStockColors.current
    val transition = rememberInfiniteTransition(label = "catalog_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize()
    ) {
        items(6) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CatalogCardShape)
                    .background(ext.cardSurface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CatalogCardShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
                )
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.54f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProductCatalogCard(
    product: Product,
    remoteUrl: String?,
    localThumb: String?,
    styles: CatalogCardTextStyles,
    onEnsureThumbnailLoaded: (Product) -> Unit,
    isSelected: Boolean,
    selectionMode: Boolean,
    multiSaleMode: Boolean,
    multiSaleQty: Int,
    isCollaboratorMode: Boolean,
    onProductClick: (Product) -> Unit,
    onLongClick: (Product) -> Unit,
    onShareClick: (Product) -> Unit,
    onSellTap: (Product) -> Unit,
    onSellLongPress: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val haptic = LocalHapticFeedback.current
    val inMultiSale = multiSaleQty > 0
    val canSell = !isCollaboratorMode && product.stock > 0L
    val borderWidth = if (inMultiSale || isSelected) 2.dp else 1.dp
    val borderColor = when {
        inMultiSale -> ext.success
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ext.cardSurface, CatalogCardShape)
            .border(borderWidth, borderColor, CatalogCardShape)
            .combinedClickable(
                onClick = { onProductClick(product) },
                onLongClick = { onLongClick(product) }
            )
            .testTag("product_card_${product.id}")
    ) {
        // Large square thumbnail (clip only image container to avoid clipping entire card subtree)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CatalogThumbShape)
                .background(ext.mediaSurface)
        ) {
            ProductCardThumbnail(
                product = product,
                remoteUrl = remoteUrl,
                localThumb = localThumb,
                onEnsureThumbnailLoaded = onEnsureThumbnailLoaded,
                modifier = Modifier.fillMaxSize()
            )

                StockBadge(
                    stock = product.stock,
                    lowStockThreshold = product.lowStockThreshold,
                    compactStatusOnly = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )

                if (multiSaleMode && product.stock > 0L) {
                    if (inMultiSale) {
                        Surface(
                            color = ext.success,
                            contentColor = ext.onSuccess,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "${multiSaleQty}x",
                                style = styles.qtyBadge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        )
                    }
                } else if (selectionMode) {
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
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.68f), CatalogPillShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = Color.White,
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

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 1. Title directly below photo (slightly larger, ellipsis when cut off)
                Text(
                    text = product.title,
                    style = styles.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                // 2. Code below title (smaller mono font) + "Stock: N"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val codeLabel = remember(product.sku, product.mlItemId) {
                        product.sku.ifBlank {
                            product.mlItemId?.takeIf { it.isNotBlank() } ?: "SIN-COD"
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(MaterialTheme.colorScheme.secondaryContainer, CatalogCodeShape)
                            .border(
                                0.75.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                CatalogCodeShape
                            )
                    ) {
                        Text(
                            text = codeLabel,
                            style = styles.code,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val stockColor = when {
                        product.stock <= 0L -> MaterialTheme.colorScheme.error
                        product.stock <= product.lowStockThreshold -> ext.warning
                        else -> ext.success
                    }
                    Text(
                        text = "Stock: ${product.stock}",
                        style = styles.stock,
                        color = stockColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // 3. Price below code (same primary color, left-aligned)
                val formattedPrice = remember(product.salePriceUsd) {
                    ShareListingHelper.formatUsd(product.salePriceUsd)
                }
                Text(
                    text = formattedPrice,
                    style = styles.price,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                // Vehicle compatibility
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = product.vehicleCompatibility.ifBlank { "Universal / Varios" },
                        style = styles.vehicle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(0.75.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                )

                // Bottom 2 action buttons: Enviar (left) + Cash Register Vender (right, long-press for multi-sale)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(CatalogActionShape)
                            .background(ext.surfaceInput)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CatalogActionShape)
                            .clickable(onClick = { onShareClick(product) })
                            .testTag("card_share_${product.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Enviar",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Enviar",
                                style = styles.share,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    val sellBg = when {
                        !canSell -> ext.surfaceInput.copy(alpha = 0.55f)
                        inMultiSale -> ext.success
                        else -> ext.successContainer
                    }
                    val sellFg = when {
                        !canSell -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        inMultiSale -> ext.onSuccess
                        else -> ext.onSuccessContainer
                    }
                    val sellBorder = when {
                        !canSell -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        inMultiSale -> ext.success
                        else -> ext.success.copy(alpha = 0.45f)
                    }
                    val sellLabel = when {
                        !multiSaleMode -> "Vender"
                        inMultiSale -> "+1 ($multiSaleQty)"
                        else -> "Añadir"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(CatalogActionShape)
                            .background(sellBg)
                            .border(1.dp, sellBorder, CatalogActionShape)
                            .combinedClickable(
                                enabled = canSell,
                                onClick = { onSellTap(product) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSellLongPress(product)
                                }
                            )
                            .testTag("card_sell_${product.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PointOfSale,
                                contentDescription = "Vender",
                                tint = sellFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = sellLabel,
                                style = styles.sell,
                                color = sellFg,
                                maxLines = 1,
                                softWrap = false
                            )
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
