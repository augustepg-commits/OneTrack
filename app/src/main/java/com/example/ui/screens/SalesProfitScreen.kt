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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.DailyProfitBucket
import com.example.ui.viewmodel.ProfitSummary
import com.example.ui.viewmodel.SalesPeriod
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun SalesProfitScreen(
    salesState: UiState<List<SaleRecord>>,
    selectedPeriod: SalesPeriod,
    selectedChannel: SaleChannel?,
    summary: ProfitSummary,
    filteredSales: List<SaleRecord>,
    onPeriodChange: (SalesPeriod) -> Unit,
    onChannelChange: (SaleChannel?) -> Unit,
    onVoidSale: (SaleRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    var saleToVoid by remember { mutableStateOf<SaleRecord?>(null) }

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Ganancias",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Resumen en USD · Venezuela",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SalesPeriod.entries.forEach { period ->
                    val selected = period == selectedPeriod
                    Surface(
                        onClick = { onPeriodChange(period) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            ext.cardSurface
                        },
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .testTag("period_${period.name.lowercase()}")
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

            Spacer(modifier = Modifier.height(8.dp))

            // Channel filter chips (Todos / Mercado Libre / Facebook / WhatsApp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = selectedChannel == null
                Surface(
                    onClick = { onChannelChange(null) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (allSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardSurface,
                    border = if (allSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("stats_channel_all")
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
                            color = if (allSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SaleChannel.entries.forEach { ch ->
                    val selected = selectedChannel == ch
                    Surface(
                        onClick = { onChannelChange(if (selected) null else ch) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else ext.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("stats_channel_${ch.name.lowercase()}")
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
                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
                        Text(
                            text = salesState.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            HeroProfitCard(
                                periodLabel = selectedPeriod.label,
                                summary = summary
                            )
                        }

                        if (summary.dailyBreakdown.size > 1) {
                            item {
                                Text(
                                    text = "Por día",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(summary.dailyBreakdown, key = { it.dayKey }) { dayBucket ->
                                        DailyBucketCard(dayBucket)
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Ventas (${filteredSales.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (filteredSales.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoGraph,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = "Sin ventas",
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

    if (saleToVoid != null) {
        val target = saleToVoid!!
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
private fun HeroProfitCard(
    periodLabel: String,
    summary: ProfitSummary
) {
    val ext = LocalOneStockColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.32f)),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            ext.successContainer,
                            ext.cardSurface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ganancia Neta · $periodLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.onSuccessContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${ShareListingHelper.formatSignedUsd(summary.totalProfitUsd)} USD",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (summary.totalProfitUsd >= 0) ext.success else MaterialTheme.colorScheme.error
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.successContainer,
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.0f", summary.marginPercent)}% margen",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = ext.onSuccessContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SmallStat("Ingresos", ShareListingHelper.formatUsd(summary.totalRevenueUsd))
                    SmallStat("Costo", ShareListingHelper.formatUsd(summary.totalCostUsd))
                    if (summary.mlCommissionUsd > 0.0) {
                        SmallStat("Com. ML 16%", "-${ShareListingHelper.formatUsd(summary.mlCommissionUsd)}")
                    }
                    SmallStat("Unidades", "${summary.unitsSold} uds")
                }
            }
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String) {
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
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DailyBucketCard(bucket: DailyProfitBucket) {
    val ext = LocalOneStockColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = bucket.displayLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = ShareListingHelper.formatSignedUsd(bucket.profitUsd),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = if (bucket.profitUsd >= 0) ext.success else MaterialTheme.colorScheme.error
            )
            Text(
                text = "${bucket.salesCount} vtas · ${bucket.unitsSold} uds",
                style = OneStockMonoSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SaleRowCard(
    sale: SaleRecord,
    onVoidClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val timeText = remember(sale.soldAt) {
        val date = sale.soldAt?.toDate() ?: return@remember sale.dayKey
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.US).apply {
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
                        overflow = TextOverflow.Ellipsis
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
