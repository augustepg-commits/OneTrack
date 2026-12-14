package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.viewmodel.CatalogFilter
import com.example.ui.viewmodel.CatalogSummary
import com.example.ui.viewmodel.ProfitSummary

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
    modifier: Modifier = Modifier
) {
    var fabExpanded by remember { mutableStateOf(false) }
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
            // Top Commercial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Catálogo de Repuestos",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${catalogSummary.totalProducts} publicaciones • ${catalogSummary.totalUnits} uds en stock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onOpenScanLabel,
                        shape = CircleShape,
                        color = BrandOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, BrandOrange.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("header_scan_label_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Escanear etiqueta con IA",
                                tint = BrandOrange,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { showAccountMenu = true },
                            shape = CircleShape,
                            color = CobaltContainer,
                            border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.25f)),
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
                                    color = CobaltPrimary
                                )
                            }
                        }

                    DropdownMenu(
                        expanded = showAccountMenu,
                        onDismissRequest = { showAccountMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isLocalMode) "Modo local (sin cuenta)" else (userEmail ?: "Cuenta Google"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = { showAccountMenu = false },
                            enabled = false
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Gemini de tu cuenta Google")
                                    Text(
                                        text = maskedGeminiKey ?: "Toca para vincular clave personal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (maskedGeminiKey != null) ProfitEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = if (maskedGeminiKey != null) ProfitEmerald else CobaltPrimary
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
                                text = { Text("Iniciar sesión con Google") },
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

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text("Buscar repuesto, código o vehículo...", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = CobaltPrimary,
                    unfocusedBorderColor = SlateBorder
                ),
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
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SlateBorder
                        ),
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (productsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CobaltPrimary)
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
                            color = MaterialTheme.colorScheme.errorContainer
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
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyVerticalGrid(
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
                            // Today's automated profit strip banner
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                TodayProfitBanner(
                                    todaySummary = todaySummary,
                                    inventoryValueUsd = catalogSummary.totalSaleValueUsd,
                                    onClick = onOpenSalesTab
                                )
                            }

                            if (filteredProducts.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Sin resultados para este filtro",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Prueba con otro término de búsqueda o selecciona \"Todos\".",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = filteredProducts,
                                    key = { it.id }
                                ) { product ->
                                    LaunchedEffect(product.id, product.localPhotoIds) {
                                        if (product.photoUrls.isEmpty() && product.localPhotoIds.isNotEmpty()) {
                                            onEnsurePhotosLoaded(product)
                                        }
                                    }
                                    val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64
                                    ProductCatalogCard(
                                        product = product,
                                        localThumbBase64 = localThumb,
                                        onClick = { onProductClick(product) },
                                        onShareClick = { onShareClick(product) },
                                        onSellClick = { onSellClick(product) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expandable Add / Import FAB menu
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(visible = fabExpanded) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Text(
                                text = "Escanear etiqueta (IA)",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenScanLabel()
                            },
                            containerColor = BrandOrange,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("fab_scan_label")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Escanear etiqueta con IA")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Text(
                                text = "Importar URL Mercado Libre",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenImportMl()
                            },
                            containerColor = MercadoAmber,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("fab_import_ml")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = "Importar URL Mercado Libre")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Text(
                                text = "Nuevo repuesto manual",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenAddManual()
                            },
                            containerColor = CobaltPrimary,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("fab_add_manual")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Nuevo repuesto manual")
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                containerColor = CobaltPrimary,
                contentColor = Color.White,
                icon = {
                    Icon(
                        imageVector = if (fabExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = "Agregar repuesto"
                    )
                },
                text = { Text(if (fabExpanded) "Cerrar" else "Agregar") },
                modifier = Modifier.testTag("catalog_main_fab")
            )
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
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_profit_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ProfitEmeraldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = ProfitEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Ganancia de hoy",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "+${ShareListingHelper.formatUsd(todaySummary.totalProfitUsd)} USD",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ProfitEmerald
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${todaySummary.salesCount} ventas hoy",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Catálogo: ${ShareListingHelper.formatUsd(inventoryValueUsd)}",
                    style = MaterialTheme.typography.bodySmall,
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
    onClick: () -> Unit,
    onShareClick: () -> Unit,
    onSellClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SlateBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(SlateSurfaceVariant)
            ) {
                ProductThumbnailImage(
                    remoteUrl = product.photoUrls.firstOrNull(),
                    localBase64 = localThumbBase64,
                    contentDescription = product.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Bottom-right photo count pill if multiple photos
                if (product.totalPhotoCount > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${product.totalPhotoCount} fotos",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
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
                Text(
                    text = subtitle.ifBlank { "Sin código / vehículo" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = ShareListingHelper.formatUsd(product.salePriceUsd),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CobaltPrimary
                    )
                    StockBadge(
                        stock = product.stock,
                        lowStockThreshold = product.lowStockThreshold
                    )
                }

                Text(
                    text = "Ganancia: +${ShareListingHelper.formatUsd(product.unitProfitUsd)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = if (product.unitProfitUsd >= 0) ProfitEmerald else MaterialTheme.colorScheme.error
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder),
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

                    Button(
                        onClick = onSellClick,
                        enabled = product.stock > 0L,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ProfitEmerald,
                            contentColor = Color.White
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

@Composable
private fun EmptyCatalogState(
    onScanLabel: () -> Unit,
    onImportMl: () -> Unit,
    onAddManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_catalog_hero_1797213941950),
                    contentDescription = "Catálogo vacío",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Tu inventario está vacío",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Toma foto a la etiqueta con IA para identificar el repuesto, importa desde Mercado Libre o agrega uno manualmente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onScanLabel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_scan_label_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Escanear etiqueta con cámara (IA)")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onImportMl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_import_ml_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MercadoAmber)
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Importar desde URL Mercado Libre")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onAddManual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_add_manual_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Agregar repuesto manual")
                }
            }
        }
    }
}
