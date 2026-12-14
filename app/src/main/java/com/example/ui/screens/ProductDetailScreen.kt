package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.StockBadge
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.IceBackground
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant

private sealed interface DetailPhotoItem {
    data class Remote(val url: String) : DetailPhotoItem
    data class Local(val photo: ProductPhoto) : DetailPhotoItem
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    localPhotos: List<ProductPhoto>,
    isSharing: Boolean,
    onBack: () -> Unit,
    onEnsurePhotosLoaded: () -> Unit,
    onAdjustStock: (Long) -> Unit,
    onEditClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onRegisterSaleClick: () -> Unit,
    onShareToClient: (selectedRemoteUrls: List<String>, selectedLocalIds: List<String>, includeLinks: Boolean) -> Unit,
    onCopyText: (includeLinks: Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var includeLinksOnShare by remember { mutableStateOf(false) }

    LaunchedEffect(product.id, product.localPhotoIds) {
        onEnsurePhotosLoaded()
    }

    val allPhotos = remember(product.photoUrls, localPhotos) {
        buildList {
            product.photoUrls.forEach { add(DetailPhotoItem.Remote(it)) }
            localPhotos.forEach { add(DetailPhotoItem.Local(it)) }
        }
    }

    val selectedRemoteUrls = remember(product.id, product.photoUrls) {
        mutableStateListOf<String>().apply { addAll(product.photoUrls) }
    }
    val selectedLocalIds = remember(product.id, product.localPhotoIds) {
        mutableStateListOf<String>().apply { addAll(product.localPhotoIds) }
    }

    Scaffold(
        containerColor = IceBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ficha de Repuesto",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("detail_edit_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar repuesto")
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar repuesto",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onShareToClient(
                                selectedRemoteUrls.toList(),
                                selectedLocalIds.toList(),
                                includeLinksOnShare
                            )
                        },
                        enabled = !isSharing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, CobaltPrimary),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(50.dp)
                            .testTag("share_to_client_button")
                    ) {
                        if (isSharing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enviar al cliente", maxLines = 1)
                    }

                    Button(
                        onClick = onRegisterSaleClick,
                        enabled = product.stock > 0L,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitEmerald),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_register_sale_button")
                    ) {
                        Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vender", maxLines = 1)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Swipeable Photo Gallery
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .background(SlateSurfaceVariant)
                    ) {
                        if (allPhotos.isEmpty()) {
                            ProductThumbnailImage(
                                remoteUrl = null,
                                localBase64 = null,
                                contentDescription = product.title,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val pagerState = rememberPagerState(pageCount = { allPhotos.size })
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (val item = allPhotos[page]) {
                                    is DetailPhotoItem.Remote -> ProductThumbnailImage(
                                        remoteUrl = item.url,
                                        localBase64 = null,
                                        contentDescription = "${product.title} foto ${page + 1}",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    is DetailPhotoItem.Local -> ProductThumbnailImage(
                                        remoteUrl = null,
                                        localBase64 = item.photo.imageBase64,
                                        contentDescription = "${product.title} foto ${page + 1}",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            if (allPhotos.size > 1) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.62f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${pagerState.currentPage + 1} / ${allPhotos.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Title & Stock
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StockBadge(stock = product.stock, lowStockThreshold = product.lowStockThreshold)
                    }

                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    val meta = listOfNotNull(
                        product.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                        product.vehicleCompatibility.takeIf { it.isNotBlank() }
                    ).joinToString("  •  ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Financial Metrics & Quick Stock Stepper Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricBox(
                                label = "Precio Venta",
                                value = ShareListingHelper.formatUsd(product.salePriceUsd),
                                valueColor = CobaltPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "Costo USD",
                                value = ShareListingHelper.formatUsd(product.costUsd),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "Ganancia/Ud",
                                value = "+${ShareListingHelper.formatUsd(product.unitProfitUsd)}",
                                valueColor = if (product.unitProfitUsd >= 0) ProfitEmerald else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SlateSurfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ajuste rápido de inventario",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { onAdjustStock(-1L) },
                                    enabled = product.stock > 0L,
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Restar 1", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "${product.stock} uds",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Surface(
                                    onClick = { onAdjustStock(1L) },
                                    shape = CircleShape,
                                    color = CobaltPrimary,
                                    contentColor = Color.White,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Sumar 1", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Client Sharing Preview & Photo Selection Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Enviar ficha al cliente",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(
                                onClick = { onCopyText(includeLinksOnShare) },
                                modifier = Modifier.testTag("copy_listing_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar texto")
                            }
                        }

                        if (allPhotos.isNotEmpty()) {
                            Text(
                                text = "Toca para elegir qué fotos adjuntar (${selectedRemoteUrls.size + selectedLocalIds.size} seleccionadas):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(allPhotos) { index, item ->
                                    val isSelected = when (item) {
                                        is DetailPhotoItem.Remote -> item.url in selectedRemoteUrls
                                        is DetailPhotoItem.Local -> item.photo.id in selectedLocalIds
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                when (item) {
                                                    is DetailPhotoItem.Remote -> {
                                                        if (isSelected) selectedRemoteUrls.remove(item.url)
                                                        else selectedRemoteUrls.add(item.url)
                                                    }
                                                    is DetailPhotoItem.Local -> {
                                                        if (isSelected) selectedLocalIds.remove(item.photo.id)
                                                        else selectedLocalIds.add(item.photo.id)
                                                    }
                                                }
                                            }
                                    ) {
                                        when (item) {
                                            is DetailPhotoItem.Remote -> ProductThumbnailImage(
                                                remoteUrl = item.url,
                                                localBase64 = null,
                                                contentDescription = "Seleccionar foto ${index + 1}",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            is DetailPhotoItem.Local -> ProductThumbnailImage(
                                                remoteUrl = null,
                                                localBase64 = item.photo.imageBase64,
                                                contentDescription = "Seleccionar foto ${index + 1}",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(CobaltPrimary.copy(alpha = 0.22f))
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Seleccionada",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!product.mlUrl.isNullOrBlank() || !product.fbUrl.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Incluir enlaces de publicación al compartir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = includeLinksOnShare,
                                    onCheckedChange = { includeLinksOnShare = it }
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = ShareListingHelper.buildCustomerShareText(product, includeLinksOnShare),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Optional Mercado Libre source link
                if (!product.mlUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(product.mlUrl)))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MercadoAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MercadoAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver publicación en Mercado Libre", color = MercadoAmber)
                    }
                }

                // Description Card
                if (product.description.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Descripción", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = product.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar repuesto") },
            text = { Text("¿Seguro que deseas eliminar \"${product.title}\" de tu inventario? Esta acción no afecta las ventas ya registradas.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirm()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}
