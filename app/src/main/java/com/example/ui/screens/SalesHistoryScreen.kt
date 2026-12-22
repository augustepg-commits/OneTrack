package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessProfile
import com.example.data.model.CustomerSummary
import com.example.data.model.OrderLineEditInput
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.BusinessDocumentDraft
import com.example.data.share.CsvExportHelper
import com.example.data.share.ShareListingHelper
import com.example.data.share.ShipmentReceiptGenerator
import com.example.ui.components.rememberSkeletonPulseAlpha
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.viewmodel.PendingShipmentOrder
import com.example.ui.viewmodel.SalesPeriod
import com.example.ui.viewmodel.SalesViewModel
import kotlinx.coroutines.launch

private val HISTORY_PERIODS = listOf(
    SalesPeriod.ALL,
    SalesPeriod.TODAY,
    SalesPeriod.YESTERDAY,
    SalesPeriod.LAST_7_DAYS,
    SalesPeriod.THIS_MONTH,
    SalesPeriod.LAST_MONTH
)

private enum class CompletedSalesSection(val label: String) {
    ALL("Concretadas"),
    SHIPPED("Pedidos enviados")
}

private val HistoryPillShape = RoundedCornerShape(999.dp)

@Composable
fun SalesHistoryScreen(
    salesState: UiState<List<SaleRecord>>,
    completedOrders: List<PendingShipmentOrder>,
    allProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    isUpdatingOrder: Boolean,
    businessProfile: BusinessProfile = BusinessProfile.DEFAULT,
    customers: List<CustomerSummary> = emptyList(),
    onEnsurePhotosLoaded: (Product) -> Unit,
    onToggleOrderPaid: (List<String>, Boolean) -> Unit,
    onRecordOrderPayment: (PendingShipmentOrder, Boolean, Double?, String?) -> Unit = { _, _, _, _ -> },
    onCreateDeliveryNote: (BusinessDocumentDraft) -> Unit = {},
    onReturnOrderToPending: (List<String>) -> Unit,
    onSaveEditedOrder: (
        PendingShipmentOrder,
        List<OrderLineEditInput>,
        SaleChannel,
        String?,
        String?,
        String?,
        Boolean,
        Boolean,
        SaleOrderExtras,
        () -> Unit
    ) -> Unit,
    onVoidOrder: (PendingShipmentOrder, () -> Unit) -> Unit,
    onOpenBusinessProfile: (() -> Unit)? = null,
    onCreateSaleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current
    val productsById = remember(allProducts) { allProducts.associateBy { it.id } }

    var selectedSection by rememberSaveable { mutableStateOf(CompletedSalesSection.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPeriod by rememberSaveable { mutableStateOf(SalesPeriod.ALL) }
    var selectedChannel by rememberSaveable { mutableStateOf<SaleChannel?>(null) }
    var onlyUnpaid by rememberSaveable { mutableStateOf(false) }

    var editingOrder by remember { mutableStateOf<PendingShipmentOrder?>(null) }
    var payingOrder by remember { mutableStateOf<PendingShipmentOrder?>(null) }
    var viewingProofOrder by remember { mutableStateOf<PendingShipmentOrder?>(null) }
    var orderToVoid by remember { mutableStateOf<PendingShipmentOrder?>(null) }
    var orderToReturn by remember { mutableStateOf<PendingShipmentOrder?>(null) }

    val baseFilteredCompletedOrders = remember(completedOrders, searchQuery, selectedPeriod, selectedChannel) {
        val q = searchQuery.trim()
        if (q.isEmpty() && selectedPeriod == SalesPeriod.ALL && selectedChannel == null) {
            return@remember completedOrders
        }
        completedOrders.filter { order ->
            val matchesChannel = selectedChannel == null || order.channel == selectedChannel
            val matchesPeriod = selectedPeriod == SalesPeriod.ALL ||
                order.sales.any { SalesViewModel.matchesPeriod(it.dayKey, selectedPeriod) }
            val matchesQuery = q.isEmpty() ||
                order.customerName?.contains(q, ignoreCase = true) == true ||
                order.customerPhone?.contains(q, ignoreCase = true) == true ||
                order.shippingCarrier?.contains(q, ignoreCase = true) == true ||
                order.paymentMethod?.contains(q, ignoreCase = true) == true ||
                order.extraNote?.contains(q, ignoreCase = true) == true ||
                order.trackingNumber?.contains(q, ignoreCase = true) == true ||
                order.sales.any { sale ->
                    sale.productTitle.contains(q, ignoreCase = true) ||
                        sale.customerNote?.contains(q, ignoreCase = true) == true
                }
            matchesChannel && matchesPeriod && matchesQuery
        }
    }

    val unpaidCountInScope = remember(baseFilteredCompletedOrders, selectedSection) {
        baseFilteredCompletedOrders.count { order ->
            !order.isPaid && (selectedSection == CompletedSalesSection.ALL || order.wasShipped)
        }
    }

    val filteredCompletedOrders = remember(baseFilteredCompletedOrders, onlyUnpaid) {
        if (onlyUnpaid) baseFilteredCompletedOrders.filter { !it.isPaid } else baseFilteredCompletedOrders
    }

    val filteredShippedOrders = remember(filteredCompletedOrders) {
        filteredCompletedOrders.filter { it.wasShipped }
    }

    val totalShippedAllTime = remember(completedOrders) {
        completedOrders.count { it.wasShipped }
    }

    val visibleOrders = if (selectedSection == CompletedSalesSection.SHIPPED) {
        filteredShippedOrders
    } else {
        filteredCompletedOrders
    }

    val totalRevenue = remember(visibleOrders) { visibleOrders.sumOf { it.totalRevenueUsd } }
    val totalCollected = remember(visibleOrders) { visibleOrders.sumOf { it.paidAmountUsd } }
    val totalPending = remember(visibleOrders) { visibleOrders.sumOf { it.pendingAmountUsd } }
    val totalProfit = remember(visibleOrders) { visibleOrders.sumOf { it.totalProfitUsd } }
    val totalUnits = remember(visibleOrders) { visibleOrders.sumOf { it.totalUnits } }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ventas concretadas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when (salesState) {
                        is UiState.Success -> {
                            if (visibleOrders.isEmpty()) {
                                "Sin ventas en esta vista"
                            } else {
                                "Vendido: ${ShareListingHelper.formatUsd(totalRevenue)} · Cobrado: ${ShareListingHelper.formatUsd(totalCollected)}"
                            }
                        }
                        else -> "Historial de ventas concretadas"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (visibleOrders.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                CsvExportHelper.exportSalesAndExpensesCsv(
                                    context = context,
                                    periodLabel = "${selectedSection.label}_${selectedPeriod.label}",
                                    sales = visibleOrders.flatMap { it.sales }
                                ).onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "No se pudo exportar el archivo CSV.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("sales_history_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Exportar ventas CSV",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onCreateSaleClick,
                    shape = HistoryPillShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sales_history_new_sale_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Vender", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Section switcher: Concretadas vs Pedidos enviados
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(HistoryPillShape)
                    .background(ext.surfaceInput)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, HistoryPillShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompletedSalesSection.entries.forEach { section ->
                    val selected = selectedSection == section
                    val count = if (section == CompletedSalesSection.SHIPPED) {
                        filteredShippedOrders.size
                    } else {
                        filteredCompletedOrders.size
                    }
                    Surface(
                        onClick = { selectedSection = section },
                        shape = HistoryPillShape,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        modifier = Modifier
                            .weight(if (section == CompletedSalesSection.SHIPPED) 1.15f else 1f)
                            .heightIn(min = 48.dp)
                            .testTag("sales_history_section_${section.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = HistoryPillShape,
                                color = when {
                                    selected && section == CompletedSalesSection.SHIPPED -> ext.successContainer
                                    selected -> MaterialTheme.colorScheme.primary
                                    else -> ext.cardSurface
                                }
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        selected && section == CompletedSalesSection.SHIPPED -> ext.onSuccessContainer
                                        selected -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar producto, cliente, agencia o pago...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar búsqueda"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = HistoryPillShape,
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("sales_history_search_input")
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Period chips (default: Todo)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HISTORY_PERIODS.forEach { period ->
                    val selected = period == selectedPeriod
                    FilterChip(
                        selected = selected,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label) },
                        modifier = Modifier.testTag("sales_history_period_${period.name.lowercase()}")
                    )
                }
            }

            // Channel & payment filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedChannel == null,
                    onClick = { selectedChannel = null },
                    label = { Text("Todos") },
                    modifier = Modifier.testTag("sales_history_channel_all")
                )
                SaleChannel.entries.forEach { ch ->
                    val selected = selectedChannel == ch
                    FilterChip(
                        selected = selected,
                        onClick = { selectedChannel = if (selected) null else ch },
                        leadingIcon = {
                            ChannelBrandBadgeIcon(channel = ch, modifier = Modifier.size(14.dp))
                        },
                        label = { Text(ch.label) },
                        modifier = Modifier.testTag("sales_history_channel_${ch.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = onlyUnpaid,
                    onClick = { onlyUnpaid = !onlyUnpaid },
                    label = { Text("Por pagar ($unpaidCountInScope)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.testTag("sales_history_filter_unpaid")
                )
            }

            when (salesState) {
                is UiState.Loading -> {
                    SalesHistoryLoadingSkeleton()
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = salesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    AnimatedContent(
                        targetState = selectedSection,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 8 * dir })
                                .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 10 * dir })
                        },
                        label = "sales_history_section_anim",
                        modifier = Modifier.fillMaxSize()
                    ) { activeSection ->
                        val sectionOrders = if (activeSection == CompletedSalesSection.SHIPPED) {
                            filteredShippedOrders
                        } else {
                            filteredCompletedOrders
                        }
                        val secRevenue = sectionOrders.sumOf { it.totalRevenueUsd }
                        val secCollected = sectionOrders.sumOf { it.paidAmountUsd }
                        val secPending = sectionOrders.sumOf { it.pendingAmountUsd }
                        val secProfit = sectionOrders.sumOf { it.totalProfitUsd }
                        val secUnits = sectionOrders.sumOf { it.totalUnits }
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (sectionOrders.isNotEmpty()) {
                                item(key = "history_summary") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .testTag("sales_history_summary_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                if (activeSection == CompletedSalesSection.ALL) {
                                                    HistoryMetric(
                                                        label = "Ventas concretadas",
                                                        value = sectionOrders.size.toString()
                                                    )
                                                    HistoryMetric(
                                                        label = "Pedidos enviados",
                                                        value = filteredShippedOrders.size.toString()
                                                    )
                                                } else {
                                                    HistoryMetric(
                                                        label = "Pedidos enviados",
                                                        value = sectionOrders.size.toString()
                                                    )
                                                    HistoryMetric(
                                                        label = "Total concretadas",
                                                        value = filteredCompletedOrders.size.toString()
                                                    )
                                                }
                                            }
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                HistoryMetric("Total", ShareListingHelper.formatUsd(secRevenue))
                                                HistoryMetric(
                                                    label = "Ganancia",
                                                    value = ShareListingHelper.formatSignedUsd(secProfit),
                                                    isPositive = secProfit >= 0.0,
                                                    highlight = true
                                                )
                                                HistoryMetric(
                                                    label = "Unidades",
                                                    value = if (secUnits == 1L) "1 ud" else "$secUnits uds"
                                                )
                                            }
                                            if (secPending > 0.005) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    HistoryMetric(
                                                        label = "Cobrado",
                                                        value = ShareListingHelper.formatUsd(secCollected),
                                                        isPositive = true,
                                                        highlight = true
                                                    )
                                                    HistoryMetric(
                                                        label = "Por cobrar",
                                                        value = ShareListingHelper.formatUsd(secPending),
                                                        isPositive = false,
                                                        highlight = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (sectionOrders.isEmpty()) {
                                item(key = "history_empty") {
                                    val isShippedTab = activeSection == CompletedSalesSection.SHIPPED
                                    val hasAnyBase = if (isShippedTab) totalShippedAllTime > 0 else completedOrders.isNotEmpty()
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = ext.surfaceInput,
                                                modifier = Modifier.size(54.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (isShippedTab) {
                                                            Icons.Outlined.LocalShipping
                                                        } else {
                                                            Icons.Outlined.CheckCircleOutline
                                                        },
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = when {
                                                    hasAnyBase && isShippedTab -> "Sin pedidos enviados que coincidan"
                                                    hasAnyBase -> "Sin ventas que coincidan"
                                                    isShippedTab -> "Aún no tienes pedidos enviados"
                                                    else -> "Aún no tienes ventas concretadas"
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                            if (!hasAnyBase) {
                                                Text(
                                                    text = if (isShippedTab) {
                                                        "Cuando marques un pedido como enviado en Pedidos por enviar, aparecerá aquí."
                                                    } else {
                                                        "Aquí verás tus ventas directas y los pedidos que marques como enviados."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (activeSection == CompletedSalesSection.SHIPPED) {
                                items(sectionOrders, key = { "ship_${it.orderId}" }) { order ->
                                    Box(modifier = Modifier.animateItem()) {
                                        ShippedOrderCard(
                                            order = order,
                                            productsById = productsById,
                                            localPhotosByProduct = localPhotosByProduct,
                                            onEnsurePhotosLoaded = onEnsurePhotosLoaded,
                                            onTogglePaid = {
                                                onToggleOrderPaid(order.sales.map { it.id }, !order.isPaid)
                                            },
                                            onEditClick = { editingOrder = order },
                                            onReturnToPendingClick = { orderToReturn = order },
                                            onRecordPaymentClick = { payingOrder = order },
                                            onShareReceiptClick = {
                                                scope.launch {
                                                    ShipmentReceiptGenerator.shareReceiptAndOptionalProofBase64(
                                                        context = context,
                                                        input = order.toReceiptInput(businessProfile),
                                                        proofBase64 = order.dispatchProofBase64,
                                                        rawPhone = order.customerPhone,
                                                        profile = businessProfile
                                                    ).onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "No se pudo compartir el recibo.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            },
                                            onCreateDeliveryNoteClick = {
                                                onCreateDeliveryNote(order.toDeliveryNoteDraft(businessProfile))
                                            },
                                            onViewProofClick = { viewingProofOrder = order },
                                            onWhatsAppClick = {
                                                val phone = order.customerPhone ?: return@ShippedOrderCard
                                                ShareListingHelper.openWhatsAppChat(
                                                    context = context,
                                                    rawPhone = phone,
                                                    message = order.buildWhatsAppQuickMessage(businessProfile)
                                                ).onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "No se pudo abrir WhatsApp.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        )
                                    }
                                }
                            } else {
                                items(sectionOrders, key = { it.orderId }) { order ->
                                    Box(modifier = Modifier.animateItem()) {
                                        CompletedSaleOrderCard(
                                            order = order,
                                            productsById = productsById,
                                            localPhotosByProduct = localPhotosByProduct,
                                            onEnsurePhotosLoaded = onEnsurePhotosLoaded,
                                            onEditClick = { editingOrder = order },
                                            onVoidClick = { orderToVoid = order },
                                            onRecordPaymentClick = { payingOrder = order },
                                            onShareReceiptClick = {
                                                scope.launch {
                                                    ShipmentReceiptGenerator.shareReceiptAndOptionalProofBase64(
                                                        context = context,
                                                        input = order.toReceiptInput(businessProfile),
                                                        proofBase64 = order.dispatchProofBase64,
                                                        rawPhone = order.customerPhone,
                                                        profile = businessProfile
                                                    ).onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "No se pudo compartir el recibo.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            },
                                            onCreateDeliveryNoteClick = {
                                                onCreateDeliveryNote(order.toDeliveryNoteDraft(businessProfile))
                                            },
                                            onViewProofClick = { viewingProofOrder = order },
                                            onWhatsAppClick = {
                                                val phone = order.customerPhone ?: return@CompletedSaleOrderCard
                                                ShareListingHelper.openWhatsAppChat(
                                                    context = context,
                                                    rawPhone = phone,
                                                    message = order.buildWhatsAppQuickMessage(businessProfile)
                                                ).onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "No se pudo abrir WhatsApp.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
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

    val activeEdit = editingOrder
    if (activeEdit != null) {
        EditPendingOrderDialog(
            order = activeEdit,
            allProducts = allProducts,
            localPhotosByProduct = localPhotosByProduct,
            isSaving = isUpdatingOrder,
            customers = customers,
            defaultMlCommissionPercent = businessProfile.mlCommissionPercent,
            businessProfile = businessProfile,
            onOpenBusinessProfile = onOpenBusinessProfile,
            onSave = { items, channel, name, phone, note, isPaid, isPendingShipment, extras ->
                onSaveEditedOrder(activeEdit, items, channel, name, phone, note, isPaid, isPendingShipment, extras) {
                    editingOrder = null
                }
            },
            onCancelOrder = {
                onVoidOrder(activeEdit) {
                    editingOrder = null
                }
            },
            onDismiss = { editingOrder = null }
        )
    }

    val activePayment = payingOrder
    if (activePayment != null) {
        RecordPartialPaymentDialog(
            order = activePayment,
            onSavePayment = { isPaid, totalPaid, method ->
                onRecordOrderPayment(activePayment, isPaid, totalPaid, method)
            },
            onDismiss = { payingOrder = null }
        )
    }

    val activeProof = viewingProofOrder
    val activeProofBase64 = activeProof?.dispatchProofBase64
    if (activeProof != null && !activeProofBase64.isNullOrBlank()) {
        DispatchProofViewerDialog(
            order = activeProof,
            proofBase64 = activeProofBase64,
            businessProfile = businessProfile,
            onDismiss = { viewingProofOrder = null }
        )
    }

    val voidTarget = orderToVoid
    if (voidTarget != null) {
        val label = if (voidTarget.sales.size == 1) {
            "\"${voidTarget.sales.first().productTitle}\""
        } else {
            "${voidTarget.sales.size} artículos (${voidTarget.customerName ?: "cliente"})"
        }
        AlertDialog(
            onDismissRequest = { if (!isUpdatingOrder) orderToVoid = null },
            containerColor = ext.topBarSurface,
            title = { Text("Anular venta") },
            text = {
                val unitsText = if (voidTarget.totalUnits == 1L) "1 unidad" else "${voidTarget.totalUnits} unidades"
                Text("¿Anular la venta de $label ($unitsText)? Se devolverán las unidades al inventario.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVoidOrder(voidTarget) {
                            orderToVoid = null
                        }
                    },
                    enabled = !isUpdatingOrder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Anular y devolver stock")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { orderToVoid = null },
                    enabled = !isUpdatingOrder
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    val returnTarget = orderToReturn
    if (returnTarget != null) {
        AlertDialog(
            onDismissRequest = { orderToReturn = null },
            containerColor = ext.topBarSurface,
            title = { Text("Devolver a por enviar") },
            text = {
                val who = returnTarget.customerName ?: "este cliente"
                Text("¿Quieres devolver el pedido de $who a Pedidos por enviar?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = returnTarget.sales.map { it.id }
                        orderToReturn = null
                        onReturnOrderToPending(ids)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.warning,
                        contentColor = ext.onWarning
                    )
                ) {
                    Text("Devolver")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToReturn = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SalesHistoryLoadingSkeleton() {
    val ext = LocalOneStockColors.current
    val alpha = rememberSkeletonPulseAlpha("sales_history_skeleton")
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.cardSurface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(width = 110.dp, height = 18.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                    Box(Modifier.size(width = 90.dp, height = 18.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(width = 80.dp, height = 16.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                    Box(Modifier.size(width = 92.dp, height = 16.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                    Box(Modifier.size(width = 58.dp, height = 16.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                }
            }
        }
        items(4) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.cardSurface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.fillMaxWidth(0.56f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                    Box(Modifier.size(width = 72.dp, height = 22.dp).clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                }
                Box(Modifier.fillMaxWidth(0.42f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
                Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)))
            }
        }
    }
}

@Composable
private fun HistoryMetric(
    label: String,
    value: String,
    isPositive: Boolean = true,
    highlight: Boolean = false
) {
    val ext = LocalOneStockColors.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = InstrumentSansFontFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = when {
                !highlight -> MaterialTheme.colorScheme.onSurface
                isPositive -> ext.success
                else -> MaterialTheme.colorScheme.error
            }
        )
    }
}

