package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.GoogleSansFamily
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientCatalogScreen(
    catalogTitle: String,
    requiredExitPin: String?,
    availableProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onExitClientMode: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var inspectProduct by remember { mutableStateOf<Product?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (inspectProduct != null) {
            inspectProduct = null
        } else {
            pinInput = ""
            pinError = null
            showUnlockDialog = true
        }
    }

    val filtered = remember(availableProducts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) availableProducts
        else availableProducts.filter { it.title.lowercase().contains(q) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = catalogTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${filtered.size} disponibles",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum"),
                                color = ProfitEmerald
                            )
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ProfitEmeraldContainer,
                            border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(
                                text = "Solo Cliente",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ProfitEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                pinInput = ""
                                pinError = null
                                showUnlockDialog = true
                            },
                            modifier = Modifier.testTag("exit_client_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Salir de vista cliente",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 900.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar repuesto...", maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("client_search_input")
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay artículos disponibles con ese nombre.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val clientGridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = clientGridState,
                    columns = GridCells.Adaptive(minSize = 164.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filtered,
                        key = { it.id },
                        contentType = { "client_product_card" }
                    ) { product ->
                        val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64
                        LaunchedEffect(product.id, product.localPhotoIds) {
                            if (localThumb == null && product.photoUrls.isEmpty() && product.localPhotoIds.isNotEmpty()) {
                                onEnsurePhotosLoaded(product)
                            }
                        }
                        val handleInspect = remember(product) { { inspectProduct = product } }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = handleInspect)
                                .testTag("client_product_card_${product.id}")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(144.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    ProductThumbnailImage(
                                        remoteUrl = product.photoUrls.firstOrNull(),
                                        localBase64 = localThumb,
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
                                            Text(
                                                text = "${product.totalPhotoCount} fotos",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum"),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = product.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        minLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ShareListingHelper.formatUsd(product.salePriceUsd)} USD",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = inspectProduct
    if (selected != null) {
        LaunchedEffect(selected.id, selected.localPhotoIds) {
            onEnsurePhotosLoaded(selected)
        }
        val localPhotos = localPhotosByProduct[selected.id].orEmpty()
        val remoteUrls = selected.photoUrls

        Dialog(
            onDismissRequest = { inspectProduct = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column {
                    val totalPhotos = remoteUrls.size + localPhotos.size
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(Color.White)
                    ) {
                        if (totalPhotos == 0) {
                            ProductThumbnailImage(
                                remoteUrl = null,
                                localBase64 = null,
                                contentDescription = selected.title,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val pagerState = rememberPagerState(pageCount = { totalPhotos })
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                if (page < remoteUrls.size) {
                                    ProductThumbnailImage(
                                        remoteUrl = remoteUrls[page],
                                        localBase64 = null,
                                        contentDescription = "${selected.title} foto ${page + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        targetSizePx = 1080
                                    )
                                } else {
                                    val localPhoto = localPhotos[page - remoteUrls.size]
                                    ProductThumbnailImage(
                                        remoteUrl = null,
                                        localBase64 = localPhoto.imageBase64,
                                        contentDescription = "${selected.title} foto ${page + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        targetSizePx = 1080
                                    )
                                }
                            }
                            if (totalPhotos > 1) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${pagerState.currentPage + 1} / $totalPhotos",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selected.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${ShareListingHelper.formatUsd(selected.salePriceUsd)} USD",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { inspectProduct = null }) {
                                Text("Cerrar")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Salir del Modo Cliente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (requiredExitPin != null) {
                        Text("Ingresa tu PIN para volver al modo propietario con costos y stock.")
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                pinInput = it.filter { c -> c.isDigit() }.take(6)
                                pinError = null
                            },
                            label = { Text("PIN") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = GoogleSansFamily, fontFeatureSettings = "tnum"),
                            isError = pinError != null,
                            colors = studioOutlinedFieldColors(),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pinError != null) {
                            Text(
                                text = pinError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text("¿Volver al catálogo completo de administración (costos, inventario y ganancias)?")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (requiredExitPin == null || pinInput == requiredExitPin) {
                            showUnlockDialog = false
                            onExitClientMode()
                        } else {
                            pinError = "PIN incorrecto."
                        }
                    }
                ) {
                    Text("Salir a Administración")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockDialog = false }) {
                    Text("Seguir en Modo Cliente")
                }
            }
        )
    }
}
