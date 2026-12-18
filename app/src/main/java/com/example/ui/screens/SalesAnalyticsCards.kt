package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.EXPENSE_CATEGORIES
import com.example.data.model.ExpenseRecord
import com.example.data.model.ProductProfitRank
import com.example.data.model.StagnantProductInfo
import com.example.data.share.ShareListingHelper
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.DailyProfitBucket
import com.example.ui.viewmodel.SalesViewModel
import kotlin.math.abs

private enum class TrendMetric(val label: String) {
    PROFIT("Ganancia"),
    REVENUE("Ingresos")
}

@Composable
internal fun DailyTrendBarChartCard(
    buckets: List<DailyProfitBucket>,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val chronological = remember(buckets) {
        buckets.sortedBy { it.dayKey }.takeLast(14)
    }
    if (chronological.size < 2) return

    var metric by remember { mutableStateOf(TrendMetric.PROFIT) }
    var selectedIndex by remember(chronological.size) {
        mutableIntStateOf((chronological.size - 1).coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, chronological.lastIndex)
    val selected = chronological[safeIndex]

    val positiveColor = if (metric == TrendMetric.PROFIT) ext.success else MaterialTheme.colorScheme.primary
    val negativeColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_trend_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tendencia diaria",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ext.surfaceInput)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TrendMetric.entries.forEach { candidate ->
                        val isSel = metric == candidate
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(30.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                                )
                                .clickable { metric = candidate }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = candidate.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Selected day readout
            val selectedValue = if (metric == TrendMetric.PROFIT) selected.profitUsd else selected.revenueUsd
            val salesLabel = if (selected.salesCount == 1) "1 venta" else "${selected.salesCount} ventas"
            val unitsLabel = if (selected.unitsSold == 1L) "1 ud" else "${selected.unitsSold} uds"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ext.surfaceInput)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = selected.displayLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$salesLabel · $unitsLabel",
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (metric == TrendMetric.PROFIT) {
                        ShareListingHelper.formatSignedUsd(selectedValue)
                    } else {
                        ShareListingHelper.formatUsd(selectedValue)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = InstrumentSansFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selectedValue >= 0.0) positiveColor else negativeColor
                )
            }

            val values = remember(chronological, metric) {
                chronological.map { if (metric == TrendMetric.PROFIT) it.profitUsd else it.revenueUsd }
            }
            val maxAbs = remember(values) {
                values.maxOfOrNull { abs(it) }?.takeIf { it > 0.005 } ?: 1.0
            }
            val hasNegative = remember(values) { values.any { it < -0.005 } }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(chronological.size) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && chronological.isNotEmpty()) {
                                val slot = size.width.toFloat() / chronological.size
                                val tapped = (offset.x / slot).toInt().coerceIn(0, chronological.lastIndex)
                                selectedIndex = tapped
                            }
                        }
                    }
            ) {
                val count = values.size
                if (count == 0) return@Canvas
                val padTop = 8.dp.toPx()
                val padBottom = 8.dp.toPx()
                val chartHeight = (size.height - padTop - padBottom).coerceAtLeast(10f)
                val baselineY = if (hasNegative) padTop + chartHeight * 0.65f else padTop + chartHeight

                // Baseline and midpoint guideline
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(0f, baselineY),
                    end = Offset(size.width, baselineY),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = gridColor.copy(alpha = 0.3f),
                    start = Offset(0f, padTop),
                    end = Offset(size.width, padTop),
                    strokeWidth = 1.dp.toPx()
                )

                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceIn(8.dp.toPx(), 28.dp.toPx())
                val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                values.forEachIndexed { idx, value ->
                    val ratio = (abs(value) / maxAbs).toFloat().coerceIn(0f, 1f)
                    val maxSpan = if (value >= 0.0) (baselineY - padTop) else (padTop + chartHeight - baselineY)
                    val barHeight = (maxSpan * ratio).coerceAtLeast(if (abs(value) > 0.005) 4.dp.toPx() else 2.dp.toPx())
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = if (value >= 0.0) baselineY - barHeight else baselineY
                    val baseColor = if (value >= 0.0) positiveColor else negativeColor
                    val alpha = if (idx == safeIndex) 1f else 0.42f
                    drawRoundRect(
                        color = baseColor.copy(alpha = alpha),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = radius
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = SalesViewModel.formatDayKeyShort(chronological.first().dayKey),
                    style = OneStockMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Toca una barra para inspeccionar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = SalesViewModel.formatDayKeyShort(chronological.last().dayKey),
                    style = OneStockMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun TopProfitProductsCard(
    topProducts: List<ProductProfitRank>,
    onOpenProduct: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (topProducts.isEmpty()) return
    val ext = LocalOneStockColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_profit_products_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = ext.warning,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Más rentables del período",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            topProducts.take(5).forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = item.productId.isNotBlank()) {
                            onOpenProduct(item.productId)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (idx == 0) ext.warningContainer else ext.surfaceInput,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (idx == 0) ext.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.productTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val unitsLabel = if (item.unitsSold == 1L) "1 ud" else "${item.unitsSold} uds"
                        Text(
                            text = "$unitsLabel · Venta ${ShareListingHelper.formatUsd(item.revenueUsd)}",
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = ShareListingHelper.formatSignedUsd(item.profitUsd),
                        style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (item.profitUsd >= 0.0) ext.success else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
internal fun StagnantInventoryCard(
    stagnant: List<StagnantProductInfo>,
    onOpenProduct: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (stagnant.isEmpty()) return
    val ext = LocalOneStockColors.current
    var expanded by remember { mutableStateOf(false) }
    val totalLocked = remember(stagnant) { stagnant.sumOf { it.capitalUsd } }
    val visible = if (expanded) stagnant else stagnant.take(5)

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stagnant_inventory_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HourglassBottom,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Sin movimiento (+30 días)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stagnant.size} publicaciones con stock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (totalLocked > 0.005) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.warningContainer
                    ) {
                        Text(
                            text = ShareListingHelper.formatUsd(totalLocked),
                            style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.onWarningContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            visible.forEachIndexed { idx, info ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenProduct(info.product.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = info.product.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val ageLabel = info.daysSinceLastSale?.let { "Hace $it días" } ?: "Sin ventas"
                        Text(
                            text = "Stock: ${info.stock} · $ageLabel",
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = ShareListingHelper.formatUsd(info.capitalUsd),
                        style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.warning
                    )
                }
            }

            if (stagnant.size > 5) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (expanded) "Mostrar menos" else "Ver todos (${stagnant.size})")
                }
            }
        }
    }
}

@Composable
internal fun OperatingExpensesCard(
    expenses: List<ExpenseRecord>,
    totalExpensesUsd: Double,
    realNetProfitUsd: Double,
    onAddExpenseClick: () -> Unit,
    onDeleteExpense: (ExpenseRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("operating_expenses_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Gastos operativos",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FilledTonalButton(
                    onClick = onAddExpenseClick,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_expense_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Agregar", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (expenses.isEmpty()) {
                Text(
                    text = "Sin gastos registrados en este período. Agrega envíos, embalaje o alquiler para calcular tu ganancia real.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ext.surfaceInput)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total gastos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "-${ShareListingHelper.formatUsd(totalExpensesUsd)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Ganancia real",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ShareListingHelper.formatSignedUsd(realNetProfitUsd),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (realNetProfitUsd >= 0.0) ext.success else MaterialTheme.colorScheme.error
                        )
                    }
                }

                var pendingDeleteExpense by remember { mutableStateOf<ExpenseRecord?>(null) }

                expenses.forEachIndexed { idx, expense ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expense.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${expense.category} · ${SalesViewModel.formatDayKeyShort(expense.dayKey)}",
                                style = OneStockMonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "-${ShareListingHelper.formatUsd(expense.amountUsd)}",
                            style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error
                        )
                        IconButton(
                            onClick = { pendingDeleteExpense = expense },
                            modifier = Modifier.testTag("delete_expense_button_${expense.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar gasto",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                val targetExpense = pendingDeleteExpense
                if (targetExpense != null) {
                    AlertDialog(
                        onDismissRequest = { pendingDeleteExpense = null },
                        title = { Text("Eliminar gasto") },
                        text = {
                            Text(
                                "¿Seguro que deseas eliminar \"${targetExpense.title}\" por ${ShareListingHelper.formatUsd(targetExpense.amountUsd)}? Esta acción actualizará tu ganancia real."
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    pendingDeleteExpense = null
                                    onDeleteExpense(targetExpense)
                                },
                                modifier = Modifier.testTag("confirm_delete_expense_button")
                            ) {
                                Text("Eliminar")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDeleteExpense = null }) {
                                Text("Cancelar")
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddExpenseDialog(
    onSave: (ExpenseRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(EXPENSE_CATEGORIES.first()) }
    var note by remember { mutableStateOf("") }

    val amount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val isValid = title.trim().isNotEmpty() && amount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.topBarSurface,
        title = { Text("Agregar gasto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Descripción") },
                    placeholder = { Text("Ej: Cajas y cinta") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val clean = raw.replace(',', '.')
                        if (clean.isEmpty() || clean.matches(Regex("^\\d{0,7}(\\.\\d{0,2})?$"))) {
                            amountText = raw
                        }
                    },
                    label = { Text("Monto (USD)") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    EXPENSE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Nota (opcional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) {
                        onSave(
                            ExpenseRecord(
                                title = title.trim(),
                                category = category,
                                amountUsd = amount,
                                dayKey = RepuestoRepository.currentVenezuelaDayKey(),
                                note = note.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                        onDismiss()
                    }
                },
                enabled = isValid,
                modifier = Modifier.testTag("expense_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
