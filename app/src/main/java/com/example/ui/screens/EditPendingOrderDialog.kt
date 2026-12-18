package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.currency.BsExchangeRateType
import com.example.data.currency.VenezuelaExchangeRateService
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BusinessProfile
import com.example.data.model.CustomerSummary
import com.example.data.model.OrderLineEditInput
import com.example.data.model.PAYMENT_METHODS
import com.example.data.model.Product
import com.example.data.model.SHIPPING_CARRIERS
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.PendingShipmentOrder
import java.util.Locale
import java.util.UUID

private data class EditablePendingLine(
    val localKey: String,
    val existingSale: SaleRecord?,
    val product: Product?,
    val productId: String,
    val title: String,
    val thumbUrl: String?,
    val unitCostUsd: Double,
    val quantity: Int,
    val unitPriceText: String
)

@Composable
internal fun PaidStatusTogglePill(
    isPaid: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPartiallyPaid: Boolean = false,
    paidAmountUsd: Double = 0.0
) {
    val ext = LocalOneStockColors.current
    val showPartial = !isPaid && isPartiallyPaid && paidAmountUsd > 0.005
    val bgColor by animateColorAsState(
        targetValue = when {
            isPaid -> ext.success
            showPartial -> ext.warningContainer
            else -> MaterialTheme.colorScheme.error
        },
        label = "paid_toggle_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isPaid -> ext.onSuccess
            showPartial -> ext.onWarningContainer
            else -> MaterialTheme.colorScheme.onError
        },
        label = "paid_toggle_fg"
    )
    val label = when {
        isPaid -> "Pagado"
        showPartial -> "Abono ${ShareListingHelper.formatUsd(paidAmountUsd)}"
        else -> "Por pagar"
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        contentColor = fgColor,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { stateDescription = label }
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, role = Role.Switch, onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .height(30.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isPaid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditPendingOrderDialog(
    order: PendingShipmentOrder,
    allProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    isSaving: Boolean,
    customers: List<CustomerSummary> = emptyList(),
    defaultMlCommissionPercent: Double = BusinessProfile.DEFAULT_ML_COMMISSION_PERCENT,
    businessProfile: BusinessProfile = BusinessProfile.DEFAULT,
    onOpenBusinessProfile: (() -> Unit)? = null,
    onSave: (
        updatedItems: List<OrderLineEditInput>,
        channel: SaleChannel,
        customerName: String?,
        customerPhone: String?,
        extraNote: String?,
        isPaid: Boolean,
        isPendingShipment: Boolean,
        extras: SaleOrderExtras
    ) -> Unit,
    onCancelOrder: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current
    val productsById = remember(allProducts) { allProducts.associateBy { it.id } }
    val originalQtyByProductId = remember(order) {
        order.sales.groupBy { it.productId }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    var lines by remember(order.orderId) {
        mutableStateOf(
            order.sales.map { sale ->
                val prod = productsById[sale.productId]
                EditablePendingLine(
                    localKey = sale.id.ifBlank { UUID.randomUUID().toString() },
                    existingSale = sale,
                    product = prod,
                    productId = sale.productId,
                    title = sale.productTitle,
                    thumbUrl = sale.productThumbUrl ?: prod?.photoUrls?.firstOrNull(),
                    unitCostUsd = sale.unitCostUsd,
                    quantity = sale.quantity.toInt().coerceAtLeast(1),
                    unitPriceText = String.format(Locale.US, "%.2f", sale.unitSalePriceUsd)
                )
            }
        )
    }
    var channel by remember(order.orderId) { mutableStateOf(order.channel) }
    val initialMlPct = remember(order.orderId, defaultMlCommissionPercent) {
        order.commissionRate?.let { (it * 100.0).coerceIn(0.0, 100.0) }
            ?: defaultMlCommissionPercent.coerceIn(0.0, 100.0)
    }
    var mlCommissionText by remember(order.orderId, initialMlPct) {
        mutableStateOf(formatPercentLabel(initialMlPct))
    }
    var customerName by remember(order.orderId) { mutableStateOf(order.customerName.orEmpty()) }
    var customerPhone by remember(order.orderId) { mutableStateOf(order.customerPhone.orEmpty()) }
    val parsedShipping = remember(order.orderId) { ShippingNoteCodec.parse(order.extraNote) }
    var customerIdNumber by remember(order.orderId) { mutableStateOf(parsedShipping.customerIdNumber) }
    var destinationAgency by remember(order.orderId) { mutableStateOf(parsedShipping.destinationAgency) }
    var suppressCustomerSuggestions by remember(order.orderId) { mutableStateOf(true) }
    var extraNote by remember(order.orderId) { mutableStateOf(parsedShipping.plainNote) }
    var isPaid by remember(order.orderId) { mutableStateOf(order.isPaid) }
    var paymentMethod by remember(order.orderId) { mutableStateOf(order.paymentMethod) }
    var partialPaidText by remember(order.orderId) {
        val current = if (!order.isPaid && order.isPartiallyPaid) order.paidAmountUsd else 0.0
        mutableStateOf(
            if (current > 0.005) String.format(Locale.US, "%.2f", current).trimEnd('0').trimEnd('.') else ""
        )
    }
    var isPendingShipment by remember(order.orderId) { mutableStateOf(order.isPendingShipment) }
    var shippingCarrier by remember(order.orderId) { mutableStateOf(order.shippingCarrier) }
    var trackingNumber by remember(order.orderId) { mutableStateOf(order.trackingNumber.orEmpty()) }
    var showAddProductPicker by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }
    val initialBsRateType = remember(order.orderId, order.bsRateType) {
        when (order.bsRateType?.trim()?.uppercase(Locale.ROOT)) {
            "USDT" -> BsExchangeRateType.USDT_P2P
            else -> BsExchangeRateType.EURO_OFICIAL
        }
    }
    var selectedBsRateType by remember(order.orderId) { mutableStateOf(initialBsRateType) }
    val liveRates by VenezuelaExchangeRateService.ratesFlow.collectAsState()
    var exchangeRates by remember { mutableStateOf(VenezuelaExchangeRateService.getCached()) }
    val effectiveRates = liveRates ?: exchangeRates
    var isLoadingRates by remember { mutableStateOf(false) }
    val isBolivaresPayment = VenezuelaExchangeRateService.isBolivaresPaymentMethod(paymentMethod)
    val fallbackRateForSelected = remember(selectedBsRateType, initialBsRateType, order.bsRateValue) {
        if (selectedBsRateType == initialBsRateType) {
            order.bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
        } else {
            null
        }
    }
    val activeBsRate = effectiveRates?.quoteFor(selectedBsRateType)?.rateBsPerUnit ?: fallbackRateForSelected

    LaunchedEffect(isBolivaresPayment) {
        if (isBolivaresPayment && (effectiveRates == null || !effectiveRates.hasAnyRate || effectiveRates.isFromOfflineCache)) {
            isLoadingRates = true
            exchangeRates = VenezuelaExchangeRateService.fetchRates()
            isLoadingRates = false
        }
    }

    val mlCommissionPercent = remember(mlCommissionText, initialMlPct) {
        mlCommissionText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: initialMlPct
    }
    val mlCommissionRateOverride = remember(channel, mlCommissionPercent) {
        if (channel == SaleChannel.ML) (mlCommissionPercent / 100.0).coerceIn(0.0, 1.0) else null
    }
    val mlPercentLabel = remember(mlCommissionPercent) { formatPercentLabel(mlCommissionPercent) }

    val parsedInputs = remember(lines) {
        lines.mapNotNull { line ->
            val price = parseUsdInput(line.unitPriceText) ?: return@mapNotNull null
            if (line.quantity < 1 || price < 0.0 || price > 1_000_000.0) return@mapNotNull null
            OrderLineEditInput(
                existingSale = line.existingSale,
                product = productsById[line.productId] ?: line.product,
                quantity = line.quantity,
                unitSalePriceUsd = price
            )
        }
    }
    val hasValidPrices = lines.isNotEmpty() && parsedInputs.size == lines.size

    val totalUnits = remember(lines) { lines.sumOf { it.quantity } }
    val totalRevenue = remember(lines) {
        lines.sumOf { (parseUsdInput(it.unitPriceText) ?: 0.0).coerceAtLeast(0.0) * it.quantity }
    }
    val mlCommission = remember(lines, channel, mlCommissionRateOverride) {
        lines.sumOf {
            channel.calculateCommissionUsd(
                unitSalePriceUsd = (parseUsdInput(it.unitPriceText) ?: 0.0).coerceAtLeast(0.0),
                quantity = it.quantity,
                commissionRateOverride = mlCommissionRateOverride
            )
        }
    }
    val totalProfit = remember(lines, channel, mlCommissionRateOverride) {
        lines.sumOf {
            channel.calculateNetProfitUsd(
                unitCostUsd = it.unitCostUsd,
                unitSalePriceUsd = (parseUsdInput(it.unitPriceText) ?: 0.0).coerceAtLeast(0.0),
                quantity = it.quantity,
                commissionRateOverride = mlCommissionRateOverride
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
                    .widthIn(max = 640.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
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
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (order.isPendingShipment) "Modificar pedido" else "Editar venta",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "El inventario se ajustará automáticamente",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("close_edit_pending_order_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar edición",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Line items
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Artículos (${lines.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        lines.forEach { line ->
                            val currentProd = productsById[line.productId]
                            val origQty = originalQtyByProductId[line.productId] ?: 0L
                            val otherLinesQty = lines
                                .filter { it.productId == line.productId && it.localKey != line.localKey }
                                .sumOf { it.quantity }
                            val pool = (currentProd?.stock ?: 0L) + origQty
                            val maxQty = (pool - otherLinesQty).toInt().coerceAtLeast(line.quantity.coerceAtLeast(1))
                            val localThumb = localPhotosByProduct[line.productId]?.firstOrNull()?.imageBase64
                            val parsedPrice = parseUsdInput(line.unitPriceText)
                            val subtotal = (parsedPrice ?: 0.0).coerceAtLeast(0.0) * line.quantity

                            EditableOrderLineCard(
                                line = line,
                                localThumbBase64 = localThumb,
                                maxQty = maxQty,
                                subtotalUsd = subtotal,
                                isPriceInvalid = parsedPrice == null || parsedPrice < 0.0,
                                canRemove = lines.size > 1,
                                enabled = !isSaving,
                                onDecrement = {
                                    if (line.quantity > 1) {
                                        lines = lines.map {
                                            if (it.localKey == line.localKey) it.copy(quantity = it.quantity - 1) else it
                                        }
                                    }
                                },
                                onIncrement = {
                                    if (line.quantity < maxQty) {
                                        lines = lines.map {
                                            if (it.localKey == line.localKey) it.copy(quantity = it.quantity + 1) else it
                                        }
                                    }
                                },
                                onPriceChange = { next ->
                                    val filtered = next.filter { it.isDigit() || it == '.' || it == ',' }
                                    lines = lines.map {
                                        if (it.localKey == line.localKey) it.copy(unitPriceText = filtered) else it
                                    }
                                },
                                onRemove = {
                                    if (lines.size > 1) {
                                        lines = lines.filterNot { it.localKey == line.localKey }
                                    }
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = { showAddProductPicker = true },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("edit_order_add_product_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Agregar otro artículo")
                        }
                    }

                    // Channel selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Canal de venta",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SaleChannel.entries.forEach { candidate ->
                                SaleChannelBrandButton(
                                    channel = candidate,
                                    selected = channel == candidate,
                                    onClick = { if (!isSaving) channel = candidate },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_order_channel_${candidate.name.lowercase()}")
                                )
                            }
                        }
                        if (channel == SaleChannel.ML) {
                            OutlinedTextField(
                                value = mlCommissionText,
                                onValueChange = { raw ->
                                    val clean = raw.replace(',', '.')
                                    if (clean.isEmpty() || clean.matches(Regex("^\\d{0,3}(\\.\\d{0,2})?$"))) {
                                        mlCommissionText = raw
                                    }
                                },
                                enabled = !isSaving,
                                label = { Text("Comisión ML (%)") },
                                suffix = { Text("%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_order_ml_commission_input")
                            )
                        }
                    }

                    // Customer details
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Datos del cliente",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = {
                                if (it.length <= 120) {
                                    customerName = it
                                    suppressCustomerSuggestions = false
                                }
                            },
                            enabled = !isSaving,
                            label = { Text("Nombre del cliente (opcional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_order_customer_name")
                        )
                        if (!suppressCustomerSuggestions) {
                            CustomerAutocompleteSuggestions(
                                query = customerName,
                                customers = customers,
                                onSelect = { chosen ->
                                    customerName = chosen.name
                                    if (!chosen.phone.isNullOrBlank()) {
                                        customerPhone = chosen.phone
                                    }
                                    if (customerIdNumber.isBlank() && !chosen.taxId.isNullOrBlank()) {
                                        customerIdNumber = chosen.taxId
                                    }
                                    if (destinationAgency.isBlank() && !chosen.address.isNullOrBlank()) {
                                        destinationAgency = chosen.address
                                    }
                                    suppressCustomerSuggestions = true
                                }
                            )
                        }
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { if (it.length <= 40) customerPhone = it },
                            enabled = !isSaving,
                            label = { Text("Teléfono / WhatsApp (opcional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_order_customer_phone")
                        )
                        OutlinedTextField(
                            value = extraNote,
                            onValueChange = { if (it.length <= 240) extraNote = it },
                            enabled = !isSaving,
                            label = { Text("Nota adicional (opcional)") },
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_order_note")
                        )
                    }

                    // Pending shipment status toggle (allows returning shipped sales to Pedidos por enviar)
                    Surface(
                        onClick = { if (!isSaving) isPendingShipment = !isPendingShipment },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPendingShipment) ext.warningContainer else ext.cardSurface,
                        border = BorderStroke(
                            width = if (isPendingShipment) 1.5.dp else 1.dp,
                            color = if (isPendingShipment) ext.warning else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .semantics { role = Role.Switch }
                            .testTag("edit_order_pending_shipment_toggle")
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
                                    text = "Por enviar",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isPendingShipment) ext.onWarningContainer else MaterialTheme.colorScheme.onSurface
                                )
                                val shipmentHint = when {
                                    isPendingShipment && !order.isPendingShipment ->
                                        "Se devolverá a Pedidos por enviar al guardar"
                                    isPendingShipment ->
                                        "Activo en Pedidos por enviar"
                                    order.isPendingShipment ->
                                        "Se moverá a Ventas concretadas al guardar"
                                    order.wasShipped ->
                                        "Pedido enviado · activa para devolverlo a por enviar"
                                    else ->
                                        "Venta concretada · activa para pasarlo a por enviar"
                                }
                                Text(
                                    text = shipmentHint,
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
                                enabled = !isSaving,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ext.onWarning,
                                    checkedTrackColor = ext.warning
                                )
                            )
                        }
                    }

                    // Shipping carrier & tracking
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Agencia y datos de envío (opcional)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SHIPPING_CARRIERS.forEach { carrier ->
                                FilterChip(
                                    selected = shippingCarrier == carrier,
                                    onClick = {
                                        if (!isSaving) {
                                            shippingCarrier = if (shippingCarrier == carrier) null else carrier
                                        }
                                    },
                                    label = { Text(carrier, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        val isPersonalDelivery = shippingCarrier == "Entrega personal"
                        if (shippingCarrier != null || isPendingShipment || customerIdNumber.isNotBlank() || destinationAgency.isNotBlank()) {
                            OutlinedTextField(
                                value = customerIdNumber,
                                onValueChange = { if (it.length <= 32) customerIdNumber = it },
                                enabled = !isSaving,
                                label = { Text("Cédula / RIF del destinatario (opcional)") },
                                placeholder = { Text("Ej: V-12345678") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_order_customer_id_input")
                            )
                            OutlinedTextField(
                                value = destinationAgency,
                                onValueChange = { if (it.length <= 160) destinationAgency = it },
                                enabled = !isSaving,
                                label = {
                                    Text(
                                        if (isPersonalDelivery) "Dirección de entrega (opcional)"
                                        else "Agencia / sucursal de destino (opcional)"
                                    )
                                },
                                placeholder = {
                                    Text(
                                        if (isPersonalDelivery) "Ej: Centro, Av. Bolívar"
                                        else "Ej: ${shippingCarrier ?: "MRW"} Av. Bolívar Norte, Valencia"
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                maxLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_order_destination_agency_input")
                            )
                        }
                        OutlinedTextField(
                            value = trackingNumber,
                            onValueChange = { if (it.length <= 80) trackingNumber = it },
                            enabled = !isSaving,
                            label = { Text("Número de guía (opcional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_order_tracking_input")
                        )
                    }

                    // Payment status + method + optional partial amount
                    val enteredPartial = partialPaidText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val isPartialNow = !isPaid && enteredPartial > 0.005 && enteredPartial < totalRevenue - 0.005
                    val remainingUsd = (totalRevenue - enteredPartial).coerceAtLeast(0.0)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Estado de pago",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            isPaid && order.isPendingShipment -> "Este pedido ya fue pagado"
                                            isPaid -> "Esta venta ya fue pagada"
                                            isPartialNow -> "Resta por pagar: ${ShareListingHelper.formatUsd(remainingUsd)}"
                                            else -> "Aún pendiente de pago"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PaidStatusTogglePill(
                                    isPaid = isPaid,
                                    isPartiallyPaid = isPartialNow,
                                    paidAmountUsd = enteredPartial,
                                    enabled = !isSaving,
                                    onToggle = {
                                        isPaid = !isPaid
                                        if (isPaid) partialPaidText = ""
                                    },
                                    modifier = Modifier.testTag("edit_order_paid_toggle")
                                )
                            }
                            if (!isPaid) {
                                OutlinedTextField(
                                    value = partialPaidText,
                                    onValueChange = { raw ->
                                        val clean = raw.replace(',', '.')
                                        if (clean.isEmpty() || clean.matches(Regex("^\\d{0,7}(\\.\\d{0,2})?$"))) {
                                            partialPaidText = raw
                                        }
                                    },
                                    enabled = !isSaving,
                                    label = { Text("Monto abonado (USD, opcional)") },
                                    prefix = { Text("$") },
                                    supportingText = {
                                        if (enteredPartial > 0.005) {
                                            Text("Resta: ${ShareListingHelper.formatUsd(remainingUsd)}")
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_order_partial_paid_input")
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                PAYMENT_METHODS.forEach { method ->
                                    FilterChip(
                                        selected = paymentMethod == method,
                                        onClick = {
                                            if (!isSaving) {
                                                paymentMethod = if (paymentMethod == method) null else method
                                            }
                                        },
                                        label = { Text(method, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                            val requiresPaymentAccount = paymentMethod?.let { m ->
                                val key = m.lowercase(Locale.ROOT)
                                key.contains("móvil") || key.contains("movil") ||
                                    key.contains("transferencia") || key.contains("binance")
                            } == true
                            AnimatedVisibility(
                                visible = requiresPaymentAccount &&
                                    businessProfile.formatPaymentInfoForMessage(paymentMethod).isEmpty()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.warningContainer,
                                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "No tienes datos guardados para $paymentMethod en Datos de la empresa.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.onWarningContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (onOpenBusinessProfile != null) {
                                            TextButton(
                                                onClick = onOpenBusinessProfile,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("edit_order_configure_payment_button")
                                            ) {
                                                Text(
                                                    text = "Configurar",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.warning
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(visible = isBolivaresPayment) {
                                BolivaresRateSelectorPanel(
                                    amountUsdToPay = if (isPartialNow) remainingUsd else totalRevenue,
                                    selectedRateType = selectedBsRateType,
                                    ratesSnapshot = exchangeRates,
                                    isLoading = isLoadingRates,
                                    onSelectRateType = { selectedBsRateType = it },
                                    onRefresh = {
                                        scope.launch {
                                            isLoadingRates = true
                                            exchangeRates = VenezuelaExchangeRateService.fetchRates(forceRefresh = true)
                                            isLoadingRates = false
                                        }
                                    },
                                    testTagPrefix = "edit_order",
                                    amountLabel = if (isPartialNow) "Resta por pagar (Bs.)" else "Total a pagar (Bs.)",
                                    fallbackRateValue = fallbackRateForSelected
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val receiptItems = lines.map { line ->
                                        ShareListingHelper.ReceiptLineItem(
                                            title = line.title,
                                            quantity = line.quantity,
                                            unitPriceUsd = parseUsdInput(line.unitPriceText)?.coerceAtLeast(0.0) ?: 0.0
                                        )
                                    }
                                    val receipt = ShareListingHelper.buildWhatsAppReceiptText(
                                        items = receiptItems,
                                        channel = channel,
                                        customerName = customerName,
                                        customerPhone = customerPhone,
                                        note = extraNote,
                                        paymentMethod = paymentMethod,
                                        paymentInfoText = businessProfile.formatPaymentInfoForMessage(paymentMethod).takeIf { it.isNotBlank() },
                                        shippingCarrier = shippingCarrier,
                                        shippingDestination = destinationAgency,
                                        customerIdNumber = customerIdNumber,
                                        trackingNumber = trackingNumber,
                                        isPendingShipment = isPendingShipment,
                                        companyName = businessProfile.displayCompanyName,
                                        paidAmountUsd = enteredPartial.takeIf { isPartialNow },
                                        bsRateLabel = if (isBolivaresPayment && activeBsRate != null) selectedBsRateType.label else null,
                                        bsRateValue = if (isBolivaresPayment) activeBsRate else null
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
                                enabled = !isSaving && lines.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_order_share_receipt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar recibo por WhatsApp")
                            }
                        }
                    }

                    // Live summary card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceInput,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total ($totalUnits ${if (totalUnits == 1) "unidad" else "unidades"})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${ShareListingHelper.formatUsd(totalRevenue)} USD",
                                    style = OneStockMonoMedium.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (mlCommission > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Comisión ML (${mlPercentLabel}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.warning
                                    )
                                    Text(
                                        text = "-${ShareListingHelper.formatUsd(mlCommission)}",
                                        style = OneStockMonoSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ext.warning
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Ganancia neta",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${ShareListingHelper.formatSignedUsd(totalProfit)} USD",
                                    style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (totalProfit >= 0.0) ext.success else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = { showCancelConfirm = true },
                        enabled = !isSaving,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 48.dp)
                            .testTag("cancel_pending_order_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                order.isPendingShipment -> "Anular pedido completo"
                                order.sales.size > 1 -> "Anular venta completa"
                                else -> "Anular venta"
                            },
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = {
                            if (hasValidPrices && !isSaving) {
                                val enteredPaid = partialPaidText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                val effectivePaid = isPaid || (enteredPaid > 0.005 && enteredPaid >= totalRevenue - 0.005)
                                val effectivePartial = if (!effectivePaid && enteredPaid > 0.005) enteredPaid else null
                                val composedNote = ShippingNoteCodec.compose(
                                    customerIdNumber = customerIdNumber,
                                    destinationAgency = destinationAgency,
                                    shippingCarrier = shippingCarrier,
                                    plainNote = extraNote
                                )
                                onSave(
                                    parsedInputs,
                                    channel,
                                    customerName.trim().takeIf { it.isNotEmpty() },
                                    customerPhone.trim().takeIf { it.isNotEmpty() },
                                    composedNote,
                                    effectivePaid,
                                    isPendingShipment,
                                    SaleOrderExtras(
                                        paymentMethod = paymentMethod,
                                        paidAmountUsd = effectivePartial,
                                        commissionRate = mlCommissionRateOverride,
                                        shippingCarrier = shippingCarrier,
                                        trackingNumber = trackingNumber.trim().takeIf { it.isNotEmpty() },
                                        bsRateType = if (isBolivaresPayment && activeBsRate != null) selectedBsRateType else null,
                                        bsRateValue = if (isBolivaresPayment) activeBsRate else null
                                    )
                                )
                            }
                        },
                        enabled = hasValidPrices && !isSaving,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("save_pending_order_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Guardando...")
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Guardar cambios",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddProductPicker) {
        val pickerProducts = remember(allProducts, originalQtyByProductId) {
            allProducts.map { prod ->
                val orig = originalQtyByProductId[prod.id] ?: 0L
                prod.copy(stock = prod.stock + orig)
            }
        }
        val selectedCounts = remember(lines) {
            lines.groupBy { it.productId }.mapValues { (_, list) -> list.sumOf { it.quantity } }
        }
        AddSaleProductPickerDialog(
            availableProducts = pickerProducts,
            alreadySelectedCounts = selectedCounts,
            localPhotosByProduct = localPhotosByProduct,
            onPickProduct = { chosen ->
                val existingLine = lines.firstOrNull { it.productId == chosen.id }
                val maxPool = chosen.stock.toInt().coerceAtLeast(1)
                if (existingLine != null) {
                    val currentTotal = lines.filter { it.productId == chosen.id }.sumOf { it.quantity }
                    if (currentTotal < maxPool) {
                        lines = lines.map {
                            if (it.localKey == existingLine.localKey) it.copy(quantity = it.quantity + 1) else it
                        }
                    }
                } else {
                    val realProd = productsById[chosen.id] ?: chosen
                    lines = lines + EditablePendingLine(
                        localKey = UUID.randomUUID().toString(),
                        existingSale = null,
                        product = realProd,
                        productId = realProd.id,
                        title = realProd.title,
                        thumbUrl = realProd.photoUrls.firstOrNull(),
                        unitCostUsd = realProd.costUsd,
                        quantity = 1,
                        unitPriceText = String.format(Locale.US, "%.2f", realProd.salePriceUsd)
                    )
                }
                showAddProductPicker = false
            },
            onDismiss = { showAddProductPicker = false }
        )
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            containerColor = ext.topBarSurface,
            title = { Text(if (order.isPendingShipment) "Anular pedido" else "Anular venta") },
            text = {
                val subject = if (order.isPendingShipment) "este pedido completo" else if (order.sales.size > 1) "esta venta completa" else "esta venta"
                Text("¿Deseas anular $subject (${order.totalUnits} ${if (order.totalUnits == 1L) "unidad" else "unidades"})? Todas las unidades volverán al inventario.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelConfirm = false
                        onCancelOrder()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (order.isPendingShipment) "Anular pedido" else "Anular venta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EditableOrderLineCard(
    line: EditablePendingLine,
    localThumbBase64: String?,
    maxQty: Int,
    subtotalUsd: Double,
    isPriceInvalid: Boolean,
    canRemove: Boolean,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onPriceChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val ext = LocalOneStockColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            1.dp,
            if (isPriceInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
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
                    remoteUrl = line.thumbUrl,
                    localBase64 = localThumbBase64,
                    contentDescription = line.title,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Máx. $maxQty · Subtotal ${ShareListingHelper.formatUsd(subtotalUsd)}",
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        enabled = enabled,
                        modifier = Modifier.testTag("remove_order_line_${line.localKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Quitar artículo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceInput,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onDecrement,
                            enabled = enabled && line.quantity > 1
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Disminuir cantidad",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${line.quantity}",
                            style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = onIncrement,
                            enabled = enabled && line.quantity < maxQty
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Aumentar cantidad",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = line.unitPriceText,
                    onValueChange = onPriceChange,
                    enabled = enabled,
                    isError = isPriceInvalid,
                    label = { Text("Precio USD") },
                    prefix = { Text("$") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun parseUsdInput(raw: String): Double? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty()) return null
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}
