package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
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
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium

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
    isCollaboratorMode: Boolean = false,
    onBack: () -> Unit,
    onEnsurePhotosLoaded: () -> Unit,
    onAdjustStock: (Long) -> Unit,
    onEditClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onRegisterSaleClick: () -> Unit,
    onShareToClient: (selectedRemoteUrls: List<String>, selectedLocalIds: List<String>, includeLinks: Boolean) -> Unit,
    onCopyText: (includeLinks: Boolean) -> Unit,
    snackbarHost: @Composable () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val ext = LocalOneStockColors.current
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
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = snackbarHost,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Detalle",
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
                        if (!isCollaboratorMode) {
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
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ext.topBarSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Surface(
                color = ext.topBarSurface,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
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
                        Text("Enviar", maxLines = 1)
                    }

                    if (!isCollaboratorMode) {
                        Button(
                            onClick = onRegisterSaleClick,
                            enabled = product.stock > 0L,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.success,
                                contentColor = ext.onSuccess
                            ),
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .background(ext.mediaSurface)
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
                                        modifier = Modifier.fillMaxSize(),
                                        targetSizePx = 1080
                                    )
                                    is DetailPhotoItem.Local -> ProductThumbnailImage(
                                        remoteUrl = null,
                                        localBase64 = item.photo.imageBase64,
                                        contentDescription = "${product.title} foto ${page + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        targetSizePx = 1080
                                    )
                                }
                            }
                            if (allPhotos.size > 1) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${pagerState.currentPage + 1} / ${allPhotos.size}",
                                        style = OneStockMonoMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StockBadge(stock = product.stock, lowStockThreshold = product.lowStockThreshold)
                        if (!product.mlUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(product.mlUrl)))
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ext.warningContainer,
                                    contentColor = ext.onWarningContainer
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_mercadolibre_logo),
                                    contentDescription = "Mercado Libre",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = 20.dp, height = 14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Mercado Libre", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                            }
                        }
                    }

                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    val meta = listOfNotNull(
                        product.sku.takeIf { it.isNotBlank() },
                        product.vehicleCompatibility.takeIf { it.isNotBlank() }
                    ).joinToString("  ·  ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = OneStockMonoMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (product.warehouseLocation.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.surfaceInput,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = "Ubicación en almacén",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = product.warehouseLocation,
                                    style = OneStockMonoMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricBox(
                                label = "Venta",
                                value = ShareListingHelper.formatUsd(product.salePriceUsd),
                                valueColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "Costo",
                                value = ShareListingHelper.formatUsd(product.costUsd),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBox(
                                label = "Ganancia",
                                value = ShareListingHelper.formatSignedUsd(product.unitProfitUsd),
                                valueColor = if (product.unitProfitUsd >= 0) ext.success else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.surfaceInput)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Stock",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val detailHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                                Surface(
                                    onClick = {
                                        detailHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onAdjustStock(-1L)
                                    },
                                    enabled = product.stock > 0L,
                                    shape = CircleShape,
                                    color = ext.cardSurface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Restar 1", modifier = Modifier.size(18.dp))
                                    }
                                }
                                AnimatedContent(
                                    targetState = product.stock,
                                    transitionSpec = {
                                        val dir = if (targetState > initialState) -1 else 1
                                        (slideInVertically { h -> dir * h / 2 } + fadeIn()) togetherWith
                                            (slideOutVertically { h -> -dir * h / 2 } + fadeOut())
                                    },
                                    label = "stock_count_anim"
                                ) { animatedStock ->
                                    Text(
                                        text = "$animatedStock",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = InstrumentSansFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        detailHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onAdjustStock(1L)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Sumar 1", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Compartir",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!product.mlUrl.isNullOrBlank() || !product.fbUrl.isNullOrBlank()) {
                                    FilterChip(
                                        selected = includeLinksOnShare,
                                        onClick = { includeLinksOnShare = !includeLinksOnShare },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = { Text("Enlace", style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(34.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onCopyText(includeLinksOnShare) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(34.dp)
                                        .testTag("copy_listing_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copiar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (allPhotos.isNotEmpty()) {
                            Text(
                                text = "Fotos (${selectedRemoteUrls.size + selectedLocalIds.size})",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = InstrumentSansFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(
                                    items = allPhotos,
                                    key = { index, item ->
                                        when (item) {
                                            is DetailPhotoItem.Remote -> "remote_${item.url}_$index"
                                            is DetailPhotoItem.Local -> "local_${item.photo.id}"
                                        }
                                    }
                                ) { index, item ->
                                    val isSelected = when (item) {
                                        is DetailPhotoItem.Remote -> item.url in selectedRemoteUrls
                                        is DetailPhotoItem.Local -> item.photo.id in selectedLocalIds
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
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
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Seleccionada",
                                                tint = MaterialTheme.colorScheme.primary,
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

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.surfaceInput,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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

                if (product.description.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Descripción",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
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
            containerColor = ext.topBarSurface,
            title = { Text("Eliminar repuesto") },
            text = { Text("¿Eliminar \"${product.title}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirm()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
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
                fontFamily = InstrumentSansFontFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}
