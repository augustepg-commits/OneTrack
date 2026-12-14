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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.IceBackground
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.SlateBorder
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
    var saleToVoid by remember { mutableStateOf<SaleRecord?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(IceBackground)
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
                    text = "Ganancias y Ventas",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Cálculo automático en USD • Hora de Venezuela",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Period Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SalesPeriod.entries.forEach { period ->
                    val selected = period == selectedPeriod
                    FilterChip(
                        selected = selected,
                        onClick = { onPeriodChange(period) },
                        label = { Text(period.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SlateBorder
                        ),
                        modifier = Modifier.testTag("period_${period.name.lowercase()}")
                    )
                }
            }

            when (salesState) {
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
                        // Hero Profit Card
                        item {
                            HeroProfitCard(
                                periodLabel = selectedPeriod.label,
                                summary = summary
                            )
                        }

                        // Daily summary strip when viewing multi-day periods
                        if (summary.dailyBreakdown.size > 1) {
                            item {
                                Text(
                                    text = "Resumen por día",
                                    style = MaterialTheme.typography.titleMedium,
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
                                text = "Movimientos (${filteredSales.size})",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (filteredSales.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoGraph,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Sin ventas en este período",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Registra una venta desde cualquier repuesto del catálogo para ver aquí tus ganancias netas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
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
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ProfitEmerald.copy(alpha = 0.25f)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFECFDF5),
                            Color(0xFFFFFFFF)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "Ganancia Neta • $periodLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = ProfitEmerald
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${if (summary.totalProfitUsd >= 0) "+" else ""}${ShareListingHelper.formatUsd(summary.totalProfitUsd)} USD",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (summary.totalProfitUsd >= 0) ProfitEmerald else MaterialTheme.colorScheme.error
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ProfitEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.0f", summary.marginPercent)}% margen",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ProfitEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SmallStat("Ingresos", ShareListingHelper.formatUsd(summary.totalRevenueUsd))
                    SmallStat("Costo Mercancía", ShareListingHelper.formatUsd(summary.totalCostUsd))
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
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DailyBucketCard(bucket: DailyProfitBucket) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder)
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
                text = "+${ShareListingHelper.formatUsd(bucket.profitUsd)}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = ProfitEmerald
            )
            Text(
                text = "${bucket.salesCount} vtas • ${bucket.unitsSold} uds",
                style = MaterialTheme.typography.labelSmall,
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
    val timeText = remember(sale.soldAt) {
        val date = sale.soldAt?.toDate() ?: return@remember sale.dayKey
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Caracas")
        }
        fmt.format(date)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SlateBorder)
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
                Text(
                    text = sale.productTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${sale.quantity} x ${ShareListingHelper.formatUsd(sale.unitSalePriceUsd)} • $timeText",
                    style = MaterialTheme.typography.bodySmall,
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
                    text = "+${ShareListingHelper.formatUsd(sale.totalProfitUsd)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (sale.totalProfitUsd >= 0) ProfitEmerald else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Cobro: ${ShareListingHelper.formatUsd(sale.totalRevenueUsd)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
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
