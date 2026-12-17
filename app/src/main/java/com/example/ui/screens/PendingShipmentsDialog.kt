package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.share.BusinessDocumentLineItem
import com.example.data.share.BusinessDocumentPdfGenerator
import com.example.data.share.ShareListingHelper
import com.example.data.share.ShipmentReceiptGenerator
import com.example.data.share.ShipmentReceiptInput
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.PendingShipmentOrder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val DispatchWhatsAppGreen = Color(0xFF25D366)

@Composable
fun PendingShipmentsDialog(
    orders: List<PendingShipmentOrder>,
    onMarkOrderShipped: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var dispatchingOrder by remember { mutableStateOf<PendingShipmentOrder?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ext.warningContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.LocalShipping,
                                contentDescription = null,
                                tint = ext.warning,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pedidos por enviar",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val countLabel = if (orders.size == 1) "1 pendiente" else "${orders.size} pendientes"
                        Text(
                            text = countLabel,
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_pending_shipments_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar pedidos por enviar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (orders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ext.successContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = ext.success,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Todo al día",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "No tienes pedidos pendientes por enviar. Cuando registres una venta, activa el botón \"Para enviar\" y aparecerá aquí.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = orders, key = { it.orderId }) { order ->
                            PendingOrderCard(
                                order = order,
                                onDispatchClick = { dispatchingOrder = order }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    val activeOrder = dispatchingOrder
    if (activeOrder != null) {
        DispatchOrderPhotoDialog(
            order = activeOrder,
            onMarkOrderShipped = { saleIds ->
                onMarkOrderShipped(saleIds)
                dispatchingOrder = null
            },
            onDismiss = { dispatchingOrder = null }
        )
    }
}

@Composable
private fun PendingOrderCard(
    order: PendingShipmentOrder,
    onDispatchClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val dateLabel = remember(order.soldAtMillis, order.sales.firstOrNull()?.dayKey) {
        formatOrderDateTime(order.soldAtMillis, order.sales.firstOrNull()?.dayKey.orEmpty())
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_order_card_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = order.customerName ?: "Cliente sin nombre",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!order.customerPhone.isNullOrBlank()) {
                        Text(
                            text = order.customerPhone,
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ext.surfaceInput,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChannelBrandBadgeIcon(channel = order.channel, modifier = Modifier.size(16.dp))
                        Text(
                            text = order.channel.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                order.sales.forEach { sale ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${sale.quantity}x",
                            style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = sale.productTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = ShareListingHelper.formatUsd(sale.totalRevenueUsd),
                            style = OneStockMonoSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!order.extraNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.surfaceInput,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nota: ${order.extraNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    val unitsText = if (order.totalUnits == 1L) "1 unidad" else "${order.totalUnits} unidades"
                    Text(
                        text = "Total · $unitsText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ShareListingHelper.formatUsd(order.totalRevenueUsd),
                        style = OneStockMonoMedium.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = onDispatchClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.success,
                        contentColor = ext.onSuccess
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mark_order_shipped_${order.orderId}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enviado",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun DispatchOrderPhotoDialog(
    order: PendingShipmentOrder,
    onMarkOrderShipped: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val scope = rememberCoroutineScope()

    var pendingCameraUriStr by rememberSaveable(order.orderId) { mutableStateOf<String?>(null) }
    var selectedProofUriStr by rememberSaveable(order.orderId) { mutableStateOf<String?>(null) }
    var phoneInput by rememberSaveable(order.orderId) { mutableStateOf(order.customerPhone.orEmpty()) }
    var isSharing by remember { mutableStateOf(false) }

    val selectedProofUri = remember(selectedProofUriStr) {
        selectedProofUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUriStr
        if (success && !captured.isNullOrBlank()) {
            selectedProofUriStr = captured
        }
        pendingCameraUriStr = null
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedProofUriStr = uri.toString()
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val uri = ShareListingHelper.createCameraCaptureUri(context)
            pendingCameraUriStr = uri.toString()
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraUriStr = null
            Toast.makeText(context, "No se pudo abrir la cámara.", Toast.LENGTH_SHORT).show()
        }
    }

    val launchGallery: () -> Unit = {
        runCatching {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            Toast.makeText(context, "No se pudo abrir la galería.", Toast.LENGTH_SHORT).show()
        }
    }

    val normalizedDigits = remember(phoneInput) {
        ShareListingHelper.normalizeWhatsAppPhone(phoneInput)
    }

    Dialog(onDismissRequest = { if (!isSharing) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ext.topBarSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Comprobante de envío",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val unitsLabel = if (order.totalUnits == 1L) "1 unidad" else "${order.totalUnits} unidades"
                        Text(
                            text = "${order.customerName ?: "Cliente"} · $unitsLabel · ${ShareListingHelper.formatUsd(order.totalRevenueUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { if (!isSharing) onDismiss() },
                        enabled = !isSharing
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (selectedProofUri == null) {
                    Text(
                        text = "Agrega la foto del comprobante para enviarla al cliente junto con su recibo de envío en JPG.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = launchCamera,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .testTag("dispatch_camera_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = "Tomar foto con la cámara",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = "Cámara",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Surface(
                            onClick = launchGallery,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .testTag("dispatch_gallery_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "Agregar foto desde la galería",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = "Galería",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 250.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.mediaSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = selectedProofUri,
                            contentDescription = "Vista previa del comprobante de envío",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = launchCamera,
                            enabled = !isSharing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cámara", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = launchGallery,
                            enabled = !isSharing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galería", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        enabled = !isSharing,
                        label = { Text("Teléfono WhatsApp (opcional)") },
                        placeholder = { Text("04141234567") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = DispatchWhatsAppGreen
                            )
                        },
                        supportingText = {
                            val hint = when {
                                normalizedDigits.isNotEmpty() -> "Se abrirá WhatsApp directo a este número."
                                phoneInput.isBlank() -> "Sin número: elegirás el contacto en WhatsApp."
                                else -> "Número incompleto: elegirás el contacto en WhatsApp."
                            }
                            Text(hint)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dispatch_phone_input")
                    )

                    Text(
                        text = "Se compartirán 2 imágenes: el recibo de envío JPG de Marauno Parts C.A y la foto del comprobante.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            if (isSharing) return@Button
                            isSharing = true
                            val receiptInput = ShipmentReceiptInput(
                                dateText = BusinessDocumentPdfGenerator.defaultDateText(),
                                customerName = order.customerName,
                                customerPhone = phoneInput.trim().takeIf { it.isNotEmpty() } ?: order.customerPhone,
                                channelLabel = order.channel.label,
                                note = order.extraNote,
                                items = order.sales.map { sale ->
                                    BusinessDocumentLineItem(
                                        description = sale.productTitle,
                                        quantity = sale.quantity.toInt().coerceAtLeast(1),
                                        unitPriceUsd = sale.unitSalePriceUsd
                                    )
                                },
                                totalUsd = order.totalRevenueUsd
                            )
                            scope.launch {
                                ShipmentReceiptGenerator.shareReceiptAndProofViaWhatsApp(
                                    context = context,
                                    input = receiptInput,
                                    proofPhotoUri = selectedProofUri,
                                    rawPhone = phoneInput
                                ).fold(
                                    onSuccess = {
                                        isSharing = false
                                        onMarkOrderShipped(order.sales.map { it.id })
                                    },
                                    onFailure = { err ->
                                        isSharing = false
                                        Toast.makeText(
                                            context,
                                            err.message ?: "No se pudo compartir el comprobante.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        },
                        enabled = !isSharing,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DispatchWhatsAppGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("share_shipment_whatsapp_button")
                    ) {
                        if (isSharing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Preparando recibo...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Compartir por WhatsApp",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { onMarkOrderShipped(order.sales.map { it.id }) },
                    enabled = !isSharing,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .testTag("mark_shipped_without_share_button")
                ) {
                    Text(
                        text = "Solo marcar enviado",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatOrderDateTime(soldAtMillis: Long, fallbackDayKey: String): String {
    if (soldAtMillis > 0L) {
        val fmt = SimpleDateFormat("dd/MM/yyyy · hh:mm a", Locale("es", "VE")).apply {
            timeZone = TimeZone.getTimeZone("America/Caracas")
        }
        return fmt.format(Date(soldAtMillis))
    }
    val parts = fallbackDayKey.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else fallbackDayKey.ifBlank { "Reciente" }
}
