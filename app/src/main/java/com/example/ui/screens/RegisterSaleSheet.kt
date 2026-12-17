package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.InventoryViewModel
import java.util.Locale

private val BrandMercadoYellow = Color(0xFFFFE600)
private val BrandMercadoNavy = Color(0xFF2D3277)
private val BrandFacebookBlue = Color(0xFF1877F2)
private val BrandWhatsAppGreen = Color(0xFF25D366)
private val BrandWhatsAppDark = Color(0xFF075E54)

private data class SaleEditableLine(
    val product: Product,
    val quantity: Int,
    val unitPriceText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterSaleSheet(
    initialItems: List<Pair<Product, Int>>,
    availableProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    isSaving: Boolean,
    onUpdateExternalQuantity: ((productId: String, nextQty: Int) -> Unit)? = null,
    onRemoveExternalItem: ((productId: String) -> Unit)? = null,
    onConfirmSale: (
        items: List<InventoryViewModel.MultiSaleItemInput>,
        channel: SaleChannel,
        customerNote: String?,
        customerName: String?,
        customerPhone: String?,
        isPendingShipment: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var lines by remember {
        mutableStateOf(
            initialItems.map { (product, qty) ->
                SaleEditableLine(
                    product = product,
                    quantity = qty.coerceIn(1, product.stock.toInt().coerceAtLeast(1)),
                    unitPriceText = if (product.salePriceUsd > 0.0) {
                        String.format(Locale.US, "%.2f", product.salePriceUsd)
                    } else {
                        "0.00"
                    }
                )
            }
        )
    }

    LaunchedEffect(availableProducts) {
        if (availableProducts.isEmpty()) return@LaunchedEffect
        val freshById = availableProducts.associateBy { it.id }
        var changed = false
        val updated = lines.map { line ->
            val fresh = freshById[line.product.id]
            if (fresh != null && fresh != line.product) {
                changed = true
                val maxQty = fresh.stock.toInt().coerceAtLeast(1)
                line.copy(product = fresh, quantity = line.quantity.coerceIn(1, maxQty))
            } else {
                line
            }
        }
        if (changed) {
            lines = updated
        }
    }

    var selectedChannel by remember { mutableStateOf(SaleChannel.DIRECT) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var extraNote by remember { mutableStateOf("") }
    var isPendingShipment by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }

    val parsedLines = remember(lines, selectedChannel) {
        lines.map { line ->
            val unitPrice = line.unitPriceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val gross = unitPrice * line.quantity
            val commission = selectedChannel.calculateCommissionUsd(unitPrice, line.quantity)
            val netProfit = selectedChannel.calculateNetProfitUsd(
                unitCostUsd = line.product.costUsd,
                unitSalePriceUsd = unitPrice,
                quantity = line.quantity
            )
            Triple(line, unitPrice, gross to (commission to netProfit))
        }
    }

    val grandTotalRevenue = parsedLines.sumOf { it.third.first }
    val grandTotalCommission = parsedLines.sumOf { it.third.second.first }
    val grandTotalProfit = parsedLines.sumOf { it.third.second.second }
    val totalUnits = lines.sumOf { it.quantity }
    val allValid = lines.isNotEmpty() && lines.all { line ->
        val parsed = line.unitPriceText.replace(",", ".").toDoubleOrNull()
        parsed != null && parsed >= 0.0 && line.quantity in 1..line.product.stock.toInt()
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Registrar venta",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (lines.size == 1) {
                            "${lines.first().product.title}"
                        } else {
                            "${lines.size} artículos · $totalUnits unidades"
                        },
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ext.successContainer,
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = ShareListingHelper.formatUsd(grandTotalRevenue),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = ext.onSuccessContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Items list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { line ->
                    val product = line.product
                    val maxQty = product.stock.toInt().coerceAtLeast(1)
                    val unitPrice = line.unitPriceText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val lineSubtotal = unitPrice * line.quantity
                    val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceInput,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ProductThumbnailImage(
                                    remoteUrl = product.photoUrls.firstOrNull(),
                                    localBase64 = localThumb,
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = product.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val codeAndStock = listOfNotNull(
                                        product.sku.takeIf { it.isNotBlank() },
                                        "Stock: ${product.stock}"
                                    ).joinToString(" · ")
                                    Text(
                                        text = codeAndStock,
                                        style = OneStockMonoSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (lines.size > 1) {
                                    Surface(
                                        onClick = {
                                            onRemoveExternalItem?.invoke(product.id)
                                            val remaining = lines.filterNot { it.product.id == product.id }
                                            lines = remaining
                                            if (remaining.isEmpty()) onDismiss()
                                        },
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Quitar artículo",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            if (line.quantity > 1) {
                                                val next = line.quantity - 1
                                                onUpdateExternalQuantity?.invoke(product.id, next)
                                                lines = lines.map {
                                                    if (it.product.id == product.id) it.copy(quantity = next) else it
                                                }
                                            }
                                        },
                                        enabled = line.quantity > 1,
                                        shape = CircleShape,
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Disminuir", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = "${line.quantity}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = InstrumentSansFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    Surface(
                                        onClick = {
                                            if (line.quantity < maxQty) {
                                                val next = line.quantity + 1
                                                onUpdateExternalQuantity?.invoke(product.id, next)
                                                lines = lines.map {
                                                    if (it.product.id == product.id) it.copy(quantity = next) else it
                                                }
                                            }
                                        },
                                        enabled = line.quantity < maxQty,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Aumentar", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = line.unitPriceText,
                                    onValueChange = { raw ->
                                        lines = lines.map {
                                            if (it.product.id == product.id) it.copy(unitPriceText = raw) else it
                                        }
                                    },
                                    label = { Text("Precio USD") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sale_unit_price_input_${product.id}")
                                )

                                Text(
                                    text = ShareListingHelper.formatUsd(lineSubtotal),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // + Add another article button
            val canAddMore = availableProducts.any { candidate ->
                candidate.stock > 0L && lines.none { it.product.id == candidate.id && it.quantity >= candidate.stock.toInt() }
            }
            OutlinedButton(
                onClick = { showAddProductDialog = true },
                enabled = canAddMore,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_another_sale_item_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Agregar otro artículo",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Channel Selector: 3 small brand-colored buttons (Mercado Libre, Facebook, WhatsApp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Canal de venta",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaleChannelBrandButton(
                        channel = SaleChannel.ML,
                        selected = selectedChannel == SaleChannel.ML,
                        onClick = { selectedChannel = SaleChannel.ML },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("channel_ml")
                    )
                    SaleChannelBrandButton(
                        channel = SaleChannel.FB,
                        selected = selectedChannel == SaleChannel.FB,
                        onClick = { selectedChannel = SaleChannel.FB },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("channel_fb")
                    )
                    SaleChannelBrandButton(
                        channel = SaleChannel.DIRECT,
                        selected = selectedChannel == SaleChannel.DIRECT,
                        onClick = { selectedChannel = SaleChannel.DIRECT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("channel_direct")
                    )
                }
                if (selectedChannel == SaleChannel.ML) {
                    Text(
                        text = "Mercado Libre descuenta 16% de comisión en la ganancia neta.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning
                    )
                }
            }

            // Customer info + WhatsApp Receipt share button
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Nombre del cliente (opcional)") },
                    placeholder = { Text("Ej: Carlos Pérez") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sale_customer_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Teléfono WhatsApp (opcional)") },
                        placeholder = { Text("04141234567") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = BrandWhatsAppGreen
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sale_customer_phone_input")
                    )

                    Surface(
                        onClick = {
                            val receiptItems = parsedLines.map { (line, unitPrice, _) ->
                                ShareListingHelper.ReceiptLineItem(
                                    title = line.product.title,
                                    quantity = line.quantity,
                                    unitPriceUsd = unitPrice
                                )
                            }
                            val receipt = ShareListingHelper.buildWhatsAppReceiptText(
                                items = receiptItems,
                                channel = selectedChannel,
                                customerName = customerName,
                                customerPhone = customerPhone,
                                note = extraNote
                            )
                            ShareListingHelper.shareReceiptViaWhatsApp(
                                context = context,
                                rawPhone = customerPhone,
                                receiptText = receipt
                            ).onFailure {
                                Toast.makeText(
                                    context,
                                    "No se encontró una app para enviar el recibo.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = BrandWhatsAppGreen,
                        contentColor = Color.White,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(54.dp)
                            .testTag("send_whatsapp_receipt_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Enviar recibo por WhatsApp",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Recibo",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = extraNote,
                    onValueChange = { extraNote = it },
                    label = { Text("Nota de envío o pago (opcional)") },
                    placeholder = { Text("Ej: Envío MRW / Pago móvil") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    onClick = { isPendingShipment = !isPendingShipment },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isPendingShipment) ext.warningContainer else ext.surfaceInput,
                    border = BorderStroke(
                        width = if (isPendingShipment) 1.5.dp else 1.dp,
                        color = if (isPendingShipment) ext.warning else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics { role = Role.Switch }
                        .testTag("sale_pending_shipment_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = if (isPendingShipment) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "Para enviar",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isPendingShipment) ext.onWarningContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isPendingShipment) {
                                    "Se guardará en Pedidos por enviar"
                                } else {
                                    "Activar si esta venta requiere envío"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPendingShipment) {
                                    ext.onWarningContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Switch(
                            checked = isPendingShipment,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ext.onWarning,
                                checkedTrackColor = ext.warning
                            )
                        )
                    }
                }
            }

            // Financial summary card (includes 16% ML commission breakdown if ML selected)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.successContainer,
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Total venta",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.onSuccessContainer
                            )
                            Text(
                                text = ShareListingHelper.formatUsd(grandTotalRevenue),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = InstrumentSansFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ext.onSuccessContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (selectedChannel == SaleChannel.ML) "Ganancia neta (-16%)" else "Ganancia neta",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.onSuccessContainer
                            )
                            Text(
                                text = ShareListingHelper.formatSignedUsd(grandTotalProfit),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = InstrumentSansFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (grandTotalProfit >= 0) ext.success else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (selectedChannel == SaleChannel.ML && grandTotalCommission > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Comisión Mercado Libre (16%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.warning
                            )
                            Text(
                                text = "-${ShareListingHelper.formatUsd(grandTotalCommission)}",
                                style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                                color = ext.warning
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val inputs = parsedLines.map { (line, unitPrice, _) ->
                        InventoryViewModel.MultiSaleItemInput(
                            product = line.product,
                            quantity = line.quantity,
                            finalUnitPriceUsd = unitPrice
                        )
                    }
                    val combinedNote = listOfNotNull(
                        customerName.trim().takeIf { it.isNotEmpty() },
                        customerPhone.trim().takeIf { it.isNotEmpty() },
                        extraNote.trim().takeIf { it.isNotEmpty() }
                    ).joinToString(" · ").take(300).takeIf { it.isNotEmpty() }

                    val cleanName = customerName.trim().take(120).takeIf { it.isNotEmpty() }
                    val cleanPhone = customerPhone.trim().take(40).takeIf { it.isNotEmpty() }
                    onConfirmSale(
                        inputs,
                        selectedChannel,
                        combinedNote,
                        cleanName,
                        cleanPhone,
                        isPendingShipment
                    )
                },
                enabled = !isSaving && allValid,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.success,
                    contentColor = ext.onSuccess
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_sale_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ext.onSuccess,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Registrando...")
                } else {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val prefix = if (lines.size > 1) "Confirmar ${lines.size} art." else "Confirmar"
                    Text("$prefix (${ShareListingHelper.formatSignedUsd(grandTotalProfit)})")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAddProductDialog) {
        AddSaleProductPickerDialog(
            availableProducts = availableProducts,
            alreadySelectedCounts = lines.associate { it.product.id to it.quantity },
            localPhotosByProduct = localPhotosByProduct,
            onPickProduct = { chosen ->
                val existing = lines.firstOrNull { it.product.id == chosen.id }
                val maxQty = chosen.stock.toInt().coerceAtLeast(1)
                if (existing != null) {
                    val next = (existing.quantity + 1).coerceAtMost(maxQty)
                    onUpdateExternalQuantity?.invoke(chosen.id, next)
                    lines = lines.map {
                        if (it.product.id == chosen.id) it.copy(quantity = next) else it
                    }
                } else {
                    onUpdateExternalQuantity?.invoke(chosen.id, 1)
                    lines = lines + SaleEditableLine(
                        product = chosen,
                        quantity = 1,
                        unitPriceText = if (chosen.salePriceUsd > 0.0) {
                            String.format(Locale.US, "%.2f", chosen.salePriceUsd)
                        } else {
                            "0.00"
                        }
                    )
                }
                showAddProductDialog = false
            },
            onDismiss = { showAddProductDialog = false }
        )
    }
}

@Composable
private fun SaleChannelBrandButton(
    channel: SaleChannel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val (bg, fg, border) = when (channel) {
        SaleChannel.ML -> if (selected) {
            Triple(BrandMercadoYellow, BrandMercadoNavy, BrandMercadoNavy)
        } else {
            Triple(ext.surfaceInput, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outlineVariant)
        }
        SaleChannel.FB -> if (selected) {
            Triple(BrandFacebookBlue, Color.White, BrandFacebookBlue)
        } else {
            Triple(ext.surfaceInput, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outlineVariant)
        }
        SaleChannel.DIRECT -> if (selected) {
            Triple(BrandWhatsAppGreen, Color.White, BrandWhatsAppDark)
        } else {
            Triple(ext.surfaceInput, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outlineVariant)
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        contentColor = fg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(52.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ChannelBrandBadgeIcon(channel = channel, modifier = Modifier.size(18.dp))
                Text(
                    text = when (channel) {
                        SaleChannel.ML -> "MercadoL"
                        SaleChannel.FB -> "Facebook"
                        SaleChannel.DIRECT -> "WhatsApp"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (channel == SaleChannel.ML) {
                Text(
                    text = "-16% com.",
                    style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) BrandMercadoNavy else ext.warning,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ChannelBrandBadgeIcon(
    channel: SaleChannel,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (channel) {
            SaleChannel.ML -> {
                // Yellow rounded badge with navy Mercado Libre handshake/parcel stroke
                drawRoundRect(
                    color = BrandMercadoYellow,
                    cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
                    size = Size(w, h)
                )
                drawRoundRect(
                    color = BrandMercadoNavy,
                    cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
                    size = Size(w, h),
                    style = Stroke(width = w * 0.08f)
                )
                val handshake = Path().apply {
                    moveTo(w * 0.22f, h * 0.56f)
                    lineTo(w * 0.42f, h * 0.40f)
                    lineTo(w * 0.56f, h * 0.54f)
                    lineTo(w * 0.78f, h * 0.36f)
                }
                drawPath(
                    handshake,
                    color = BrandMercadoNavy,
                    style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            SaleChannel.FB -> {
                // Classic Facebook blue circle with crisp white 'f'
                drawCircle(color = BrandFacebookBlue)
                val fStem = Path().apply {
                    moveTo(w * 0.56f, h * 0.84f)
                    lineTo(w * 0.56f, h * 0.34f)
                    quadraticTo(w * 0.56f, h * 0.22f, w * 0.70f, h * 0.22f)
                }
                drawPath(
                    fStem,
                    color = Color.White,
                    style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.40f, h * 0.50f),
                    end = Offset(w * 0.68f, h * 0.50f),
                    strokeWidth = w * 0.13f,
                    cap = StrokeCap.Round
                )
            }
            SaleChannel.DIRECT -> {
                // WhatsApp green circle with white chat tail & phone receiver arc
                drawCircle(color = BrandWhatsAppGreen)
                val bubble = Path().apply {
                    moveTo(w * 0.22f, h * 0.78f)
                    lineTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.40f, h * 0.72f)
                    close()
                }
                drawPath(bubble, color = Color.White)
                drawCircle(
                    color = Color.White,
                    radius = w * 0.30f,
                    style = Stroke(width = w * 0.10f)
                )
                val phoneArc = Path().apply {
                    moveTo(w * 0.37f, h * 0.38f)
                    quadraticTo(w * 0.44f, h * 0.62f, w * 0.64f, h * 0.63f)
                }
                drawPath(
                    phoneArc,
                    color = Color.White,
                    style = Stroke(width = w * 0.12f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
private fun AddSaleProductPickerDialog(
    availableProducts: List<Product>,
    alreadySelectedCounts: Map<String, Int>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onPickProduct: (Product) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(availableProducts, query) {
        val q = query.trim().lowercase()
        val inStock = availableProducts.filter { it.stock > 0L }
        if (q.isEmpty()) inStock
        else inStock.filter {
            it.title.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.vehicleCompatibility.lowercase().contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ext.topBarSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Agregar artículo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por título o SKU...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = "No hay artículos disponibles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { prod ->
                            val currentQty = alreadySelectedCounts[prod.id] ?: 0
                            val canAdd = currentQty < prod.stock.toInt()
                            val thumb = localPhotosByProduct[prod.id]?.firstOrNull()?.imageBase64
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.surfaceInput,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = canAdd) { onPickProduct(prod) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ProductThumbnailImage(
                                        remoteUrl = prod.photoUrls.firstOrNull(),
                                        localBase64 = thumb,
                                        contentDescription = prod.title,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Stock: ${prod.stock} · ${ShareListingHelper.formatUsd(prod.salePriceUsd)}" +
                                                if (currentQty > 0) " (En venta: $currentQty)" else "",
                                            style = OneStockMonoSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Agregar",
                                        tint = if (canAdd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
