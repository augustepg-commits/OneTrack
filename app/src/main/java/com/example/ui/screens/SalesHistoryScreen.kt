package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.SalesPeriod
import com.example.ui.viewmodel.SalesViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val HISTORY_PERIODS = listOf(
    SalesPeriod.ALL,
    SalesPeriod.TODAY,
    SalesPeriod.YESTERDAY,
    SalesPeriod.LAST_7_DAYS,
    SalesPeriod.THIS_MONTH
)

@Composable
fun SalesHistoryScreen(
    salesState: UiState<List<SaleRecord>>,
    onVoidSale: (SaleRecord) -> Unit,
    onCreateSaleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPeriod by rememberSaveable { mutableStateOf(SalesPeriod.ALL) }
    var selectedChannel by rememberSaveable { mutableStateOf<SaleChannel?>(null) }
    var saleToVoid by remember { mutableStateOf<SaleRecord?>(null) }

    val allSales = (salesState as? UiState.Success)?.data.orEmpty()
    val filteredSales = remember(allSales, searchQuery, selectedPeriod, selectedChannel) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        allSales.filter { sale ->
            val matchesPeriod = SalesViewModel.matchesPeriod(sale.dayKey, selectedPeriod)
            val matchesChannel = selectedChannel == null || sale.saleChannel == selectedChannel
            val matchesQuery = q.isEmpty() ||
                sale.productTitle.lowercase(Locale.ROOT).contains(q) ||
                sale.customerName.orEmpty().lowercase(Locale.ROOT).contains(q) ||
                sale.customerPhone.orEmpty().lowercase(Locale.ROOT).contains(q) ||
                sale.customerNote.orEmpty().lowercase(Locale.ROOT).contains(q)
            matchesPeriod && matchesChannel && matchesQuery
        }
    }

    val totalRevenue = remember(filteredSales) { filteredSales.sumOf { it.totalRevenueUsd } }
    val totalProfit = remember(filteredSales) { filteredSales.sumOf { it.totalProfitUsd } }
    val totalUnits = remember(filteredSales) { filteredSales.sumOf { it.quantity } }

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
                        text = "Ventas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val subtitle = when (salesState) {
                        is UiState.Success -> {
                            val label = if (filteredSales.size == 1) "1 venta" else "${filteredSales.size} ventas"
                            "$label · ${selectedPeriod.label}"
                        }
                        else -> "Historial de ventas"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onCreateSaleClick,
                    shape = RoundedCornerShape(999.dp),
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
                    Text("Nueva", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar producto, cliente o teléfono...") },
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
                shape = RoundedCornerShape(999.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("sales_history_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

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
                    Surface(
                        onClick = { selectedPeriod = period },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else ext.cardSurface,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .testTag("sales_history_period_${period.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Channel filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = selectedChannel == null
                Surface(
                    onClick = { selectedChannel = null },
                    shape = RoundedCornerShape(999.dp),
                    color = if (allSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardSurface,
                    border = if (allSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("sales_history_channel_all")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Todos",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (allSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                SaleChannel.entries.forEach { ch ->
                    val selected = selectedChannel == ch
                    Surface(
                        onClick = { selectedChannel = if (selected) null else ch },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else ext.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("sales_history_channel_${ch.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ChannelBrandBadgeIcon(channel = ch, modifier = Modifier.size(14.dp))
                            Text(
                                text = ch.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            when (salesState) {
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
                        Text(text = salesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredSales.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        HistoryMetric("Cobrado", ShareListingHelper.formatUsd(totalRevenue))
                                        HistoryMetric(
                                            label = "Ganancia",
                                            value = ShareListingHelper.formatSignedUsd(totalProfit),
                                            isPositive = totalProfit >= 0.0,
                                            highlight = true
                                        )
                                        HistoryMetric("Unidades", "$totalUnits uds")
                                    }
                                }
                            }
                        }

                        if (filteredSales.isEmpty()) {
                            item {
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
                                                    imageVector = Icons.Outlined.ReceiptLong,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (allSales.isEmpty()) {
                                                "Aún no tienes ventas registradas"
                                            } else {
                                                "Sin ventas que coincidan"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredSales, key = { it.id }) { sale ->
                                SaleRowCard(
                                    sale = sale,
                                    onVoidClick = { saleToVoid = sale }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val target = saleToVoid
    if (target != null) {
        AlertDialog(
            onDismissRequest = { saleToVoid = null },
            containerColor = ext.topBarSurface,
            title = { Text("Anular venta") },
            text = {
                Text("¿Anular la venta de \"${target.productTitle}\" (${target.quantity} uds)? Se devolverán las unidades al inventario.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        saleToVoid = null
                        onVoidSale(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Anular y devolver stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { saleToVoid = null }) {
                    Text("Cancelar")
                }
            }
        )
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

@Composable
internal fun SaleRowCard(
    sale: SaleRecord,
    onVoidClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val timeText = remember(sale.soldAt, sale.dayKey) {
        val date = sale.soldAt?.toDate() ?: return@remember sale.dayKey
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Caracas")
        }
        fmt.format(date)
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProductThumbnailImage(
                remoteUrl = sale.productThumbUrl,
                localBase64 = null,
                contentDescription = sale.productTitle,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ChannelBrandBadgeIcon(
                        channel = sale.saleChannel,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = sale.productTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                val commissionTag = if (sale.saleChannel == SaleChannel.ML && sale.inferredCommissionUsd > 0.0) {
                    " · Com.ML -${ShareListingHelper.formatUsd(sale.inferredCommissionUsd)}"
                } else {
                    ""
                }
                Text(
                    text = "${sale.quantity} x ${ShareListingHelper.formatUsd(sale.unitSalePriceUsd)}$commissionTag · $timeText",
                    style = OneStockMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!sale.customerNote.isNullOrBlank()) {
                    Text(
                        text = sale.customerNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (sale.isPendingShipment) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.warningContainer
                    ) {
                        Text(
                            text = "Para enviar",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.onWarningContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = ShareListingHelper.formatSignedUsd(sale.totalProfitUsd),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = InstrumentSansFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (sale.totalProfitUsd >= 0) ext.success else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Cobro: ${ShareListingHelper.formatUsd(sale.totalRevenueUsd)}",
                    style = OneStockMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onVoidClick,
                modifier = Modifier.testTag("void_sale_${sale.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestoreFromTrash,
                    contentDescription = "Anular venta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
