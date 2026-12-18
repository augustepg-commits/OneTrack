package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseRecord
import com.example.data.model.Product
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.CsvExportHelper
import com.example.data.share.ShareListingHelper
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.viewmodel.CatalogFilter
import com.example.ui.viewmodel.CatalogSummary
import com.example.ui.viewmodel.ProfitSummary
import com.example.ui.viewmodel.SalesPeriod
import com.example.ui.viewmodel.SalesViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesProfitScreen(
    salesState: UiState<List<SaleRecord>>,
    selectedPeriod: SalesPeriod,
    selectedChannel: SaleChannel?,
    summary: ProfitSummary,
    filteredSales: List<SaleRecord>,
    catalogSummary: CatalogSummary = CatalogSummary(),
    allProducts: List<Product> = emptyList(),
    filteredExpenses: List<ExpenseRecord> = emptyList(),
    customDateRange: Pair<String, String>? = null,
    onPeriodChange: (SalesPeriod) -> Unit,
    onCustomDateRangeChange: (String, String) -> Unit = { _, _ -> },
    onChannelChange: (SaleChannel?) -> Unit,
    onSaveExpense: (ExpenseRecord) -> Unit = {},
    onDeleteExpense: (ExpenseRecord) -> Unit = {},
    onOpenProduct: (String) -> Unit = {},
    onOpenCatalogWithFilter: (CatalogFilter) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current

    var showDateRangePicker by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }

    val customRangeLabel = remember(customDateRange) {
        if (customDateRange != null) {
            "${SalesViewModel.formatDayKeyShort(customDateRange.first)} - ${SalesViewModel.formatDayKeyShort(customDateRange.second)}"
        } else {
            SalesPeriod.CUSTOM.label
        }
    }
    val activePeriodLabel = if (selectedPeriod == SalesPeriod.CUSTOM) customRangeLabel else selectedPeriod.label

    val lastUnitCount = remember(allProducts) { allProducts.count { it.stock == 1L } }
    val allSales = (salesState as? UiState.Success)?.data.orEmpty()
    val stagnantProducts = remember(allProducts, allSales) {
        SalesViewModel.computeStagnantProducts(allProducts, allSales)
    }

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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estadísticas",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Resumen de ganancias e inventario en USD",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (filteredSales.isNotEmpty() || filteredExpenses.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                CsvExportHelper.exportSalesAndExpensesCsv(
                                    context = context,
                                    periodLabel = activePeriodLabel,
                                    sales = filteredSales,
                                    expenses = filteredExpenses
                                ).onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "No se pudo exportar el archivo CSV.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("stats_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Exportar ventas CSV",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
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
                    val chipText = if (period == SalesPeriod.CUSTOM && selected && customDateRange != null) {
                        customRangeLabel
                    } else {
                        period.label
                    }
                    Surface(
                        onClick = {
                            if (period == SalesPeriod.CUSTOM) {
                                showDateRangePicker = true
                            } else {
                                onPeriodChange(period)
                            }
                        },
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
                                text = chipText,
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
                        item(key = "hero_profit") {
                            HeroProfitCard(
                                periodLabel = activePeriodLabel,
                                summary = summary
                            )
                        }

                        item(key = "inventory_stats") {
                            InventoryStatsCard(
                                catalogSummary = catalogSummary,
                                lastUnitCount = lastUnitCount,
                                onOpenCatalogWithFilter = onOpenCatalogWithFilter
                            )
                        }

                        item(key = "sales_pie") {
                            SalesPieChartCard(
                                summary = summary,
                                filteredSales = filteredSales
                            )
                        }

                        if (summary.dailyBreakdown.size > 1) {
                            item(key = "daily_trend") {
                                DailyTrendBarChartCard(buckets = summary.dailyBreakdown)
                            }
                        }

                        if (summary.topProducts.isNotEmpty()) {
                            item(key = "top_products") {
                                TopProfitProductsCard(
                                    topProducts = summary.topProducts,
                                    onOpenProduct = onOpenProduct
                                )
                            }
                        }

                        item(key = "operating_expenses") {
                            OperatingExpensesCard(
                                expenses = filteredExpenses,
                                totalExpensesUsd = summary.expensesTotalUsd,
                                realNetProfitUsd = summary.realNetProfitUsd,
                                onAddExpenseClick = { showAddExpenseDialog = true },
                                onDeleteExpense = onDeleteExpense
                            )
                        }

                        if (stagnantProducts.isNotEmpty()) {
                            item(key = "stagnant_inventory") {
                                StagnantInventoryCard(
                                    stagnant = stagnantProducts,
                                    onOpenProduct = onOpenProduct
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val startMs = rangeState.selectedStartDateMillis
                        val endMs = rangeState.selectedEndDateMillis ?: startMs
                        if (startMs != null && endMs != null) {
                            onCustomDateRangeChange(
                                SalesViewModel.formatUtcMillisToDayKey(startMs),
                                SalesViewModel.formatUtcMillisToDayKey(endMs)
                            )
                        }
                        showDateRangePicker = false
                    },
                    enabled = rangeState.selectedStartDateMillis != null
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                title = {
                    Text(
                        text = "Seleccionar rango de fechas",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                showModeToggle = false,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onSave = onSaveExpense,
            onDismiss = { showAddExpenseDialog = false }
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

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmallStat(
                            label = "Ingresos",
                            value = ShareListingHelper.formatUsd(summary.totalRevenueUsd),
                            modifier = Modifier.weight(1f)
                        )
                        SmallStat(
                            label = "Costo",
                            value = ShareListingHelper.formatUsd(summary.totalCostUsd),
                            modifier = Modifier.weight(1f)
                        )
                        if (summary.mlCommissionUsd > 0.0) {
                            val mlLabel = summary.uniformMlCommissionPercent?.let {
                                "Com. ML ${formatPercentLabel(it)}%"
                            } ?: "Com. ML"
                            SmallStat(
                                label = mlLabel,
                                value = "-${ShareListingHelper.formatUsd(summary.mlCommissionUsd)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmallStat(
                            label = "Ventas",
                            value = if (summary.salesCount == 1) "1 venta" else "${summary.salesCount} ventas",
                            modifier = Modifier.weight(1f)
                        )
                        SmallStat(
                            label = "Unidades",
                            value = if (summary.unitsSold == 1L) "1 ud" else "${summary.unitsSold} uds",
                            modifier = Modifier.weight(1f)
                        )
                        if (summary.mlCommissionUsd > 0.0) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmallStat(
                            label = "Cobrado",
                            value = ShareListingHelper.formatUsd(summary.collectedRevenueUsd),
                            valueColor = if (summary.collectedRevenueUsd > 0.005) ext.success else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        val pendingLabel = if (summary.unpaidOrdersCount > 0) {
                            "Por cobrar (${summary.unpaidOrdersCount})"
                        } else {
                            "Por cobrar"
                        }
                        SmallStat(
                            label = pendingLabel,
                            value = ShareListingHelper.formatUsd(summary.pendingRevenueUsd),
                            valueColor = if (summary.pendingRevenueUsd > 0.005) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (summary.expensesTotalUsd > 0.005) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SmallStat(
                                label = "Gastos",
                                value = "-${ShareListingHelper.formatUsd(summary.expensesTotalUsd)}",
                                valueColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            SmallStat(
                                label = "Ganancia real",
                                value = ShareListingHelper.formatSignedUsd(summary.realNetProfitUsd),
                                valueColor = if (summary.realNetProfitUsd >= 0.0) ext.success else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InventoryStatsCard(
    catalogSummary: CatalogSummary,
    lastUnitCount: Int,
    onOpenCatalogWithFilter: (CatalogFilter) -> Unit
) {
    val potentialProfit = (catalogSummary.totalSaleValueUsd - catalogSummary.totalCostValueUsd).coerceAtLeast(0.0)
    val ext = LocalOneStockColors.current
    val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.testTag("inventory_stats_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.secondaryContainer,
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
                            text = "Inventario · Valor potencial",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${ShareListingHelper.formatUsd(catalogSummary.totalSaleValueUsd)} USD",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Stock actual",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallStat(
                        label = "Costo invertido",
                        value = ShareListingHelper.formatUsd(catalogSummary.totalCostValueUsd),
                        modifier = Modifier.weight(1f)
                    )
                    SmallStat(
                        label = "Ganancia potencial",
                        value = ShareListingHelper.formatSignedUsd(potentialProfit),
                        valueColor = ext.success,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallStat(
                        label = "Artículos disponibles",
                        value = numberFormatter.format(catalogSummary.totalUnits),
                        modifier = Modifier.weight(1f)
                    )
                    SmallStat(
                        label = "Publicaciones",
                        value = numberFormatter.format(catalogSummary.totalProducts),
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InventoryFilterShortcutPill(
                        label = "Stock bajo (${catalogSummary.lowStockCount})",
                        containerColor = ext.warningContainer,
                        contentColor = ext.onWarningContainer,
                        onClick = { onOpenCatalogWithFilter(CatalogFilter.LOW_STOCK) },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("stats_filter_low_stock")
                    )
                    InventoryFilterShortcutPill(
                        label = "Última unidad ($lastUnitCount)",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = { onOpenCatalogWithFilter(CatalogFilter.LAST_UNIT) },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("stats_filter_last_unit")
                    )
                    InventoryFilterShortcutPill(
                        label = "Agotados (${catalogSummary.outOfStockCount})",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        onClick = { onOpenCatalogWithFilter(CatalogFilter.OUT_OF_STOCK) },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("stats_filter_out_of_stock")
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryFilterShortcutPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SmallStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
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
            color = valueColor
        )
    }
}
