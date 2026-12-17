package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.share.ShareListingHelper
import com.example.ui.theme.ChartAmber
import com.example.ui.theme.ChartBlue
import com.example.ui.theme.ChartCoral
import com.example.ui.theme.ChartEmerald
import com.example.ui.theme.ChartFacebookBlue
import com.example.ui.theme.ChartMercadoYellow
import com.example.ui.theme.ChartRose
import com.example.ui.theme.ChartTeal
import com.example.ui.theme.ChartViolet
import com.example.ui.theme.ChartWhatsAppGreen
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.ProfitSummary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class PieChartMode(val label: String) {
    BREAKDOWN("Desglose"),
    CHANNEL("Canales"),
    PRODUCT("Productos")
}

data class PieChartSlice(
    val id: String,
    val label: String,
    val magnitude: Double,
    val displayAmountUsd: Double,
    val subtitle: String? = null,
    val color: Color,
    val channel: SaleChannel? = null
)

private val ChartProductPalette = listOf(
    ChartEmerald,
    ChartBlue,
    ChartAmber,
    ChartViolet,
    ChartRose,
    ChartTeal
)

fun computePieSlices(
    mode: PieChartMode,
    summary: ProfitSummary,
    sales: List<SaleRecord>
): List<PieChartSlice> {
    return when (mode) {
        PieChartMode.BREAKDOWN -> buildList {
            if (summary.totalProfitUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "profit",
                        label = "Ganancia neta",
                        magnitude = summary.totalProfitUsd,
                        displayAmountUsd = summary.totalProfitUsd,
                        color = ChartEmerald
                    )
                )
            } else if (summary.totalProfitUsd < -0.005) {
                add(
                    PieChartSlice(
                        id = "loss",
                        label = "Pérdida",
                        magnitude = abs(summary.totalProfitUsd),
                        displayAmountUsd = summary.totalProfitUsd,
                        color = ChartCoral
                    )
                )
            }
            if (summary.totalCostUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "cost",
                        label = "Costo",
                        magnitude = summary.totalCostUsd,
                        displayAmountUsd = summary.totalCostUsd,
                        color = ChartBlue
                    )
                )
            }
            if (summary.mlCommissionUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "ml_commission",
                        label = "Comisión ML 16%",
                        magnitude = summary.mlCommissionUsd,
                        displayAmountUsd = summary.mlCommissionUsd,
                        color = ChartAmber
                    )
                )
            }
        }

        PieChartMode.CHANNEL -> buildList {
            if (summary.mlRevenueUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "ch_ml",
                        label = SaleChannel.ML.label,
                        magnitude = summary.mlRevenueUsd,
                        displayAmountUsd = summary.mlRevenueUsd,
                        subtitle = "Gan. ${ShareListingHelper.formatSignedUsd(summary.mlProfitUsd)}",
                        color = ChartMercadoYellow,
                        channel = SaleChannel.ML
                    )
                )
            }
            if (summary.fbRevenueUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "ch_fb",
                        label = SaleChannel.FB.label,
                        magnitude = summary.fbRevenueUsd,
                        displayAmountUsd = summary.fbRevenueUsd,
                        subtitle = "Gan. ${ShareListingHelper.formatSignedUsd(summary.fbProfitUsd)}",
                        color = ChartFacebookBlue,
                        channel = SaleChannel.FB
                    )
                )
            }
            if (summary.directRevenueUsd > 0.005) {
                add(
                    PieChartSlice(
                        id = "ch_direct",
                        label = SaleChannel.DIRECT.label,
                        magnitude = summary.directRevenueUsd,
                        displayAmountUsd = summary.directRevenueUsd,
                        subtitle = "Gan. ${ShareListingHelper.formatSignedUsd(summary.directProfitUsd)}",
                        color = ChartWhatsAppGreen,
                        channel = SaleChannel.DIRECT
                    )
                )
            }
        }.sortedByDescending { it.magnitude }

        PieChartMode.PRODUCT -> {
            val grouped = sales
                .filter { it.totalRevenueUsd > 0.005 }
                .groupBy { it.productTitle.trim().ifBlank { "Sin título" }.lowercase(Locale.ROOT) }
                .values
                .map { group ->
                    val title = group.first().productTitle.trim().ifBlank { "Sin título" }
                    val revenue = group.sumOf { it.totalRevenueUsd }
                    val units = group.sumOf { it.quantity }
                    Triple(title, revenue, units)
                }
                .sortedByDescending { it.second }

            val top = grouped.take(5)
            val rest = grouped.drop(5)
            buildList {
                top.forEachIndexed { idx, (title, revenue, units) ->
                    val unitsText = if (units == 1L) "1 unidad" else "$units unidades"
                    add(
                        PieChartSlice(
                            id = "prod_$idx",
                            label = title,
                            magnitude = revenue,
                            displayAmountUsd = revenue,
                            subtitle = unitsText,
                            color = ChartProductPalette[idx % ChartProductPalette.size]
                        )
                    )
                }
                if (rest.isNotEmpty()) {
                    val otherRevenue = rest.sumOf { it.second }
                    val otherUnits = rest.sumOf { it.third }
                    add(
                        PieChartSlice(
                            id = "prod_other",
                            label = "Otros (${rest.size})",
                            magnitude = otherRevenue,
                            displayAmountUsd = otherRevenue,
                            subtitle = "$otherUnits unidades",
                            color = ChartProductPalette[5]
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun SalesPieChartCard(
    summary: ProfitSummary,
    filteredSales: List<SaleRecord>,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    var mode by remember { mutableStateOf(PieChartMode.BREAKDOWN) }
    var selectedSliceId by remember(mode, summary, filteredSales) { mutableStateOf<String?>(null) }

    val slices = remember(mode, summary, filteredSales) {
        computePieSlices(mode, summary, filteredSales)
    }
    val totalMagnitude = remember(slices) { slices.sumOf { it.magnitude } }
    val selectedSlice = remember(slices, selectedSliceId) {
        slices.firstOrNull { it.id == selectedSliceId }
    }

    val sweepProgress = remember { Animatable(0f) }
    val animationKey = remember(mode, slices) {
        "${mode.name}:${slices.joinToString { "${it.id}=${String.format(Locale.US, "%.2f", it.magnitude)}" }}"
    }
    LaunchedEffect(animationKey) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_pie_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Distribución",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Segmented mode selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(ext.surfaceInput)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PieChartMode.entries.forEach { candidate ->
                    val selected = mode == candidate
                    Surface(
                        onClick = { mode = candidate },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pie_mode_${candidate.name.lowercase()}")
                    ) {
                        Text(
                            text = candidate.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            if (slices.isEmpty() || totalMagnitude <= 0.005) {
                EmptyPiePlaceholder()
            } else {
                val centerTitle = selectedSlice?.label ?: when (mode) {
                    PieChartMode.BREAKDOWN -> "Ingresos"
                    PieChartMode.CHANNEL -> "Total"
                    PieChartMode.PRODUCT -> "Total"
                }
                val centerValue = if (selectedSlice != null) {
                    if (selectedSlice.displayAmountUsd < 0.0) {
                        ShareListingHelper.formatSignedUsd(selectedSlice.displayAmountUsd)
                    } else {
                        ShareListingHelper.formatUsd(selectedSlice.displayAmountUsd)
                    }
                } else {
                    ShareListingHelper.formatUsd(summary.totalRevenueUsd)
                }
                val centerSubtitle = if (selectedSlice != null) {
                    val pct = (selectedSlice.magnitude / totalMagnitude) * 100.0
                    String.format(Locale.US, "%.1f%%", pct)
                } else {
                    when (mode) {
                        PieChartMode.BREAKDOWN -> if (summary.salesCount == 1) "1 venta" else "${summary.salesCount} ventas"
                        PieChartMode.CHANNEL -> if (slices.size == 1) "1 canal" else "${slices.size} canales"
                        PieChartMode.PRODUCT -> if (summary.unitsSold == 1L) "1 unidad" else "${summary.unitsSold} uds"
                    }
                }

                val chartDescription = remember(slices, totalMagnitude) {
                    slices.joinToString(", ") { slice ->
                        val pct = ((slice.magnitude / totalMagnitude) * 100.0).toInt()
                        "${slice.label} $pct por ciento"
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 500.dp
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            InteractivePieRing(
                                slices = slices,
                                totalMagnitude = totalMagnitude,
                                selectedSliceId = selectedSliceId,
                                progress = sweepProgress.value,
                                centerTitle = centerTitle,
                                centerValue = centerValue,
                                centerSubtitle = centerSubtitle,
                                centerAccent = selectedSlice?.color,
                                accessibilitySummary = chartDescription,
                                onToggleSlice = { id ->
                                    selectedSliceId = if (selectedSliceId == id) null else id
                                },
                                modifier = Modifier
                                    .size(216.dp)
                                    .testTag("stats_pie_canvas")
                            )
                            PieLegendColumn(
                                slices = slices,
                                totalMagnitude = totalMagnitude,
                                selectedSliceId = selectedSliceId,
                                onToggleSlice = { id ->
                                    selectedSliceId = if (selectedSliceId == id) null else id
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            InteractivePieRing(
                                slices = slices,
                                totalMagnitude = totalMagnitude,
                                selectedSliceId = selectedSliceId,
                                progress = sweepProgress.value,
                                centerTitle = centerTitle,
                                centerValue = centerValue,
                                centerSubtitle = centerSubtitle,
                                centerAccent = selectedSlice?.color,
                                accessibilitySummary = chartDescription,
                                onToggleSlice = { id ->
                                    selectedSliceId = if (selectedSliceId == id) null else id
                                },
                                modifier = Modifier
                                    .size(216.dp)
                                    .testTag("stats_pie_canvas")
                            )
                            PieLegendColumn(
                                slices = slices,
                                totalMagnitude = totalMagnitude,
                                selectedSliceId = selectedSliceId,
                                onToggleSlice = { id ->
                                    selectedSliceId = if (selectedSliceId == id) null else id
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractivePieRing(
    slices: List<PieChartSlice>,
    totalMagnitude: Double,
    selectedSliceId: String?,
    progress: Float,
    centerTitle: String,
    centerValue: String,
    centerSubtitle: String,
    centerAccent: Color?,
    accessibilitySummary: String,
    onToggleSlice: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    val arcRanges = remember(slices, totalMagnitude) {
        var cursor = 0f
        slices.map { slice ->
            val sweep = ((slice.magnitude / totalMagnitude) * 360.0).toFloat().coerceAtLeast(0.5f)
            val start = cursor
            cursor += sweep
            Triple(slice, start, sweep)
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "Gráfico circular: $accessibilitySummary" }
            .pointerInput(arcRanges) {
                detectTapGestures { offset ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    val outerRadius = minOf(size.width, size.height) / 2f
                    val innerRadius = outerRadius * 0.44f
                    if (dist < innerRadius) {
                        onToggleSlice(null)
                    } else if (dist <= outerRadius + 16f) {
                        val angle = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0 + 360.0) % 360.0).toFloat()
                        val hit = arcRanges.firstOrNull { (_, start, sweep) ->
                            angle >= start && angle <= start + sweep
                        }?.first
                        onToggleSlice(hit?.id)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = minOf(size.width, size.height)
            val baseStroke = minDim * 0.21f
            val selectedExtra = minDim * 0.032f
            val padding = baseStroke / 2f + selectedExtra
            val arcDiameter = (minDim - padding * 2f).coerceAtLeast(1f)
            val topLeft = Offset((size.width - arcDiameter) / 2f, (size.height - arcDiameter) / 2f)
            val arcSize = Size(arcDiameter, arcDiameter)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = baseStroke)
            )

            val useGap = arcRanges.size >= 2
            arcRanges.forEach { (slice, startDeg, rawSweep) ->
                val animatedSweep = rawSweep * progress
                if (animatedSweep <= 0.1f) return@forEach
                val gap = if (useGap) minOf(2.4f, animatedSweep * 0.3f) else 0f
                val isSelected = selectedSliceId == slice.id
                val alpha = when {
                    selectedSliceId == null -> 1f
                    isSelected -> 1f
                    else -> 0.38f
                }
                val strokeW = if (isSelected) baseStroke + selectedExtra else baseStroke
                drawArc(
                    color = slice.color.copy(alpha = alpha),
                    startAngle = -90f + startDeg + gap / 2f,
                    sweepAngle = (animatedSweep - gap).coerceAtLeast(0.4f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 104.dp)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = centerValue,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = centerAccent ?: MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = centerSubtitle,
                style = OneStockMonoSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PieLegendColumn(
    slices: List<PieChartSlice>,
    totalMagnitude: Double,
    selectedSliceId: String?,
    onToggleSlice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        slices.forEach { slice ->
            val pct = (slice.magnitude / totalMagnitude) * 100.0
            val selected = selectedSliceId == slice.id
            Surface(
                onClick = { onToggleSlice(slice.id) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) ext.surfaceInput else Color.Transparent,
                border = if (selected) BorderStroke(1.dp, slice.color.copy(alpha = 0.65f)) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pie_legend_${slice.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                    if (slice.channel != null) {
                        ChannelBrandBadgeIcon(channel = slice.channel, modifier = Modifier.size(16.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!slice.subtitle.isNullOrBlank()) {
                            Text(
                                text = slice.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val amountText = if (slice.displayAmountUsd < 0.0) {
                            ShareListingHelper.formatSignedUsd(slice.displayAmountUsd)
                        } else {
                            ShareListingHelper.formatUsd(slice.displayAmountUsd)
                        }
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f%%", pct),
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPiePlaceholder() {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = minOf(size.width, size.height) * 0.2f
                val diameter = (minOf(size.width, size.height) - stroke).coerceAtLeast(1f)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f),
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke)
                )
            }
            Text(
                text = "$0.00",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Sin ventas en este período",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
