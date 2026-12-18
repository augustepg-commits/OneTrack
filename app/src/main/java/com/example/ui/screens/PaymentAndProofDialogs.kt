package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.currency.BsExchangeRateType
import com.example.data.currency.ExchangeRatesSnapshot
import com.example.data.currency.VenezuelaExchangeRateService
import com.example.data.model.BusinessProfile
import com.example.data.model.PAYMENT_METHODS
import com.example.data.share.BusinessDocumentDraft
import com.example.data.share.BusinessDocumentLineItem
import com.example.data.share.BusinessDocumentPdfGenerator
import com.example.data.share.BusinessDocumentType
import com.example.data.share.ShareListingHelper
import com.example.data.share.ShipmentReceiptGenerator
import com.example.data.share.ShipmentReceiptInput
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.viewmodel.PendingShipmentOrder
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class SaleOrderExtras(
    val paymentMethod: String? = null,
    val paidAmountUsd: Double? = null,
    val commissionRate: Double? = null,
    val shippingCarrier: String? = null,
    val trackingNumber: String? = null,
    val bsRateType: BsExchangeRateType? = null,
    val bsRateValue: Double? = null
)

internal fun formatPercentLabel(percent: Double): String {
    val clean = percent.coerceIn(0.0, 100.0)
    return if (abs(clean - clean.roundToLong()) < 0.005) {
        clean.roundToLong().toString()
    } else {
        String.format(Locale.US, "%.1f", clean).trimEnd('0').trimEnd('.')
    }
}

fun PendingShipmentOrder.toReceiptInput(profile: BusinessProfile = BusinessProfile.DEFAULT): ShipmentReceiptInput =
    ShipmentReceiptInput(
        dateText = BusinessDocumentPdfGenerator.defaultDateText(
            nowMillis = soldAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            city = profile.displayCity
        ),
        customerName = customerName,
        customerPhone = customerPhone,
        channelLabel = channel.label,
        note = extraNote,
        items = sales.map {
            BusinessDocumentLineItem(
                description = it.productTitle,
                quantity = it.quantity.toInt().coerceAtLeast(1),
                unitPriceUsd = it.unitSalePriceUsd
            )
        },
        totalUsd = totalRevenueUsd,
        shippingCarrier = shippingCarrier,
        trackingNumber = trackingNumber,
        isShipped = !isPendingShipment && wasShipped,
        paymentMethod = paymentMethod,
        paidAmountUsd = if (isPartiallyPaid) paidAmountUsd else null,
        bsRateLabel = bsRateType?.let { code ->
            when (code.uppercase(Locale.ROOT)) {
                "EUR" -> BsExchangeRateType.EURO_OFICIAL.label
                "USDT" -> BsExchangeRateType.USDT_P2P.label
                else -> null
            }
        },
        bsRateValue = bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
    )

fun PendingShipmentOrder.toDeliveryNoteDraft(profile: BusinessProfile = BusinessProfile.DEFAULT): BusinessDocumentDraft =
    BusinessDocumentDraft(
        type = BusinessDocumentType.DELIVERY_NOTE,
        dateText = BusinessDocumentPdfGenerator.defaultDateText(
            nowMillis = soldAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            city = profile.displayCity
        ),
        customerName = customerName.orEmpty(),
        customerAddress = "",
        customerPhone = customerPhone.orEmpty(),
        customerTaxId = "",
        items = sales.map {
            BusinessDocumentLineItem(
                description = it.productTitle,
                quantity = it.quantity.toInt().coerceAtLeast(1),
                unitPriceUsd = it.unitSalePriceUsd
            )
        },
        discountUsd = 0.0,
        note = profile.defaultDeliveryNote.ifBlank { extraNote.orEmpty() }
    )

fun PendingShipmentOrder.buildWhatsAppQuickMessage(
    profile: BusinessProfile = BusinessProfile.DEFAULT
): String {
    val cleanName = customerName?.trim().orEmpty()
    val greeting = if (cleanName.isNotEmpty()) "¡Hola $cleanName!" else "¡Hola!"
    val totalStr = ShareListingHelper.formatUsd(totalRevenueUsd)
    val rateLabel = bsRateType?.let { code ->
        when (code.uppercase(Locale.ROOT)) {
            "EUR" -> BsExchangeRateType.EURO_OFICIAL.label
            "USDT" -> BsExchangeRateType.USDT_P2P.label
            else -> null
        }
    }
    val validRate = bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
    val bsSuffix = if (validRate != null && rateLabel != null) {
        val bsAmount = VenezuelaExchangeRateService.formatBs(
            (if (!isPaid && isPartiallyPaid) pendingAmountUsd else totalRevenueUsd).coerceAtLeast(0.0) * validRate
        )
        " ($bsAmount · $rateLabel)"
    } else {
        ""
    }
    val base = when {
        !isPaid && isPartiallyPaid ->
            "$greeting Te escribimos sobre tu pedido (total $totalStr). Queda un saldo pendiente de ${ShareListingHelper.formatUsd(pendingAmountUsd)}$bsSuffix."
        !isPaid ->
            "$greeting Te escribimos sobre tu pedido por $totalStr$bsSuffix. Avísanos cuando realices el pago para coordinar."
        isPendingShipment ->
            "$greeting Tu pedido por $totalStr está en preparación para envío."
        !trackingNumber.isNullOrBlank() ->
            "$greeting Te compartimos la guía de tu pedido${shippingCarrier?.let { " por $it" }.orEmpty()}: $trackingNumber."
        else ->
            "$greeting ¡Gracias por tu compra de $totalStr!"
    }
    if (!isPaid) {
        val paymentBlock = profile.formatPaymentInfoForMessage(paymentMethod)
        if (paymentBlock.isNotEmpty()) {
            return "$base\n\n*Datos de pago:*\n$paymentBlock"
        }
    }
    return base
}

/**
 * Encodes/decodes customer shipping fields (C.I./RIF and destination branch/address) inside the
 * existing `extraNote` / `customerNote` segment list without breaking legacy Firestore documents.
 */
data class ParsedShippingNote(
    val customerIdNumber: String,
    val destinationAgency: String,
    val plainNote: String
)

object ShippingNoteCodec {
    private const val ID_PREFIX = "C.I.:"
    private const val AGENCY_PREFIX = "Agencia destino:"
    private const val ADDRESS_PREFIX = "Dirección:"

    fun parse(extraNote: String?): ParsedShippingNote {
        if (extraNote.isNullOrBlank()) {
            return ParsedShippingNote("", "", "")
        }
        var idNumber = ""
        var agency = ""
        val remaining = mutableListOf<String>()
        for (rawPart in extraNote.split(" · ")) {
            val part = rawPart.trim()
            if (part.isEmpty()) continue
            when {
                part.startsWith(ID_PREFIX, ignoreCase = true) && idNumber.isEmpty() ->
                    idNumber = part.substringAfter(":").trim()
                part.startsWith(AGENCY_PREFIX, ignoreCase = true) && agency.isEmpty() ->
                    agency = part.substringAfter(":").trim()
                part.startsWith(ADDRESS_PREFIX, ignoreCase = true) && agency.isEmpty() ->
                    agency = part.substringAfter(":").trim()
                else -> remaining.add(part)
            }
        }
        return ParsedShippingNote(
            customerIdNumber = idNumber,
            destinationAgency = agency,
            plainNote = remaining.joinToString(" · ")
        )
    }

    fun compose(
        customerIdNumber: String?,
        destinationAgency: String?,
        shippingCarrier: String?,
        plainNote: String?
    ): String? {
        val cleanId = customerIdNumber?.trim().orEmpty()
        val cleanDest = destinationAgency?.trim().orEmpty()
        val cleanNote = plainNote?.trim().orEmpty()
        val destLabel = if (shippingCarrier.equals("Entrega personal", ignoreCase = true)) {
            ADDRESS_PREFIX
        } else {
            AGENCY_PREFIX
        }
        return listOfNotNull(
            cleanId.takeIf { it.isNotEmpty() }?.let { "$ID_PREFIX $it" },
            cleanDest.takeIf { it.isNotEmpty() }?.let { "$destLabel $it" },
            cleanNote.takeIf { it.isNotEmpty() }
        ).joinToString(" · ").take(240).takeIf { it.isNotEmpty() }
    }
}

@Composable
internal fun ParsedShippingNoteBlock(
    extraNote: String?,
    shippingCarrier: String? = null,
    modifier: Modifier = Modifier
) {
    val parsed = remember(extraNote) { ShippingNoteCodec.parse(extraNote) }
    val hasId = parsed.customerIdNumber.isNotBlank()
    val hasDest = parsed.destinationAgency.isNotBlank()
    val hasNote = parsed.plainNote.isNotBlank()
    if (!hasId && !hasDest && !hasNote) return

    val ext = LocalOneStockColors.current
    val destLabel = if (shippingCarrier.equals("Entrega personal", ignoreCase = true)) {
        "Dirección"
    } else {
        "Agencia"
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.surfaceInput,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (hasId) {
                Text(
                    text = "C.I./RIF: ${parsed.customerIdNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasDest) {
                Text(
                    text = "$destLabel: ${parsed.destinationAgency}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasNote) {
                Text(
                    text = "Nota: ${parsed.plainNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

data class SaleCompletedShareData(
    val items: List<ShareListingHelper.ReceiptLineItem>,
    val channel: com.example.data.model.SaleChannel,
    val customerName: String?,
    val customerIdNumber: String?,
    val customerPhone: String?,
    val note: String?,
    val paymentMethod: String?,
    val isPaid: Boolean,
    val shippingCarrier: String?,
    val shippingDestination: String?,
    val trackingNumber: String?,
    val isPendingShipment: Boolean,
    val paidAmountUsd: Double? = null,
    val bsRateType: BsExchangeRateType? = null,
    val bsRateValue: Double? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BolivaresRateSelectorPanel(
    amountUsdToPay: Double,
    selectedRateType: BsExchangeRateType,
    ratesSnapshot: ExchangeRatesSnapshot?,
    isLoading: Boolean,
    onSelectRateType: (BsExchangeRateType) -> Unit,
    onRefresh: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    amountLabel: String = "Total a pagar (Bs.)",
    fallbackRateValue: Double? = null
) {
    val ext = LocalOneStockColors.current
    val scope = rememberCoroutineScope()
    val liveRates by VenezuelaExchangeRateService.ratesFlow.collectAsState()
    val activeSnapshot = liveRates ?: ratesSnapshot
    val euroQuote = activeSnapshot?.euroRate
    val usdtQuote = activeSnapshot?.usdtRate
    val selectedQuote = activeSnapshot?.quoteFor(selectedRateType)
    val effectiveRate = selectedQuote?.rateBsPerUnit
        ?: fallbackRateValue?.takeIf { !it.isNaN() && it > 0.0 }
    val amountBs = effectiveRate?.let { amountUsdToPay.coerceAtLeast(0.0) * it }

    var showManualRateDialog by remember { mutableStateOf(false) }
    var manualRateInput by remember { mutableStateOf("") }
    var manualRateError by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceInput,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tasa de cambio en Bolívares",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val savedAtLabel = VenezuelaExchangeRateService.formatSavedTimestamp(
                        selectedQuote?.savedAtMillis?.takeIf { it > 0L }
                            ?: activeSnapshot?.fetchedAtMillis
                            ?: 0L
                    )
                    val sourceText = when {
                        selectedQuote?.isManual == true -> buildString {
                            append("Tasa manual")
                            if (savedAtLabel.isNotEmpty()) append(" · $savedAtLabel")
                        }
                        selectedQuote?.sourceLabel?.isNotBlank() == true -> buildString {
                            append(selectedQuote.sourceLabel)
                            if (activeSnapshot?.isFromOfflineCache == true) {
                                append(" (guardada")
                                if (savedAtLabel.isNotEmpty()) append(" $savedAtLabel")
                                append(")")
                            } else if (savedAtLabel.isNotEmpty()) {
                                append(" · $savedAtLabel")
                            }
                        }
                        fallbackRateValue != null && fallbackRateValue > 0.0 -> "Tasa guardada en la venta"
                        isLoading -> "Consultando tasa en vivo..."
                        else -> "Elige Euro oficial o USDT P2P"
                    }
                    Text(
                        text = sourceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedQuote?.isManual == true || activeSnapshot?.isFromOfflineCache == true) {
                            ext.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            manualRateInput = effectiveRate?.let {
                                String.format(Locale.US, "%.2f", it)
                            }.orEmpty()
                            manualRateError = null
                            showManualRateDialog = true
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_manual_rate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Ingresar tasa manual",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("${testTagPrefix}_refresh_rate_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Actualizar tasas en Bolívares",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BsExchangeRateType.entries.forEach { rateType ->
                    val quote = when (rateType) {
                        BsExchangeRateType.EURO_OFICIAL -> euroQuote
                        BsExchangeRateType.USDT_P2P -> usdtQuote
                    }
                    val rateSuffix = when {
                        quote != null -> {
                            val prefix = if (quote.isManual) "Manual " else ""
                            "$prefix${VenezuelaExchangeRateService.formatRate(quote.rateBsPerUnit)}"
                        }
                        isLoading -> "..."
                        else -> "Sin tasa"
                    }
                    FilterChip(
                        selected = selectedRateType == rateType,
                        onClick = { onSelectRateType(rateType) },
                        label = {
                            Text(
                                text = "${rateType.label} · $rateSuffix",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("${testTagPrefix}_rate_chip_${rateType.code.lowercase(Locale.ROOT)}")
                    )
                }
            }

            if (!isLoading && activeSnapshot?.errorMessage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = activeSnapshot.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (effectiveRate == null) MaterialTheme.colorScheme.error else ext.warning,
                        modifier = Modifier.weight(1f)
                    )
                    if (effectiveRate == null) {
                        TextButton(
                            onClick = {
                                manualRateInput = ""
                                manualRateError = null
                                showManualRateDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("${testTagPrefix}_set_manual_rate_inline")
                        ) {
                            Text("Fijar manual", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = amountLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = if (amountBs != null) {
                            VenezuelaExchangeRateService.formatBs(amountBs)
                        } else {
                            "—"
                        },
                        style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("${testTagPrefix}_bs_total_text")
                    )
                }
            }
        }
    }

    if (showManualRateDialog) {
        AlertDialog(
            onDismissRequest = { showManualRateDialog = false },
            title = { Text("Tasa manual · ${selectedRateType.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Úsala si estás sin conexión o necesitas cobrar con una tasa personalizada en bolívares.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = manualRateInput,
                        onValueChange = {
                            manualRateInput = it
                            manualRateError = null
                        },
                        label = { Text("Bolívares por 1 ${selectedRateType.shortLabel}") },
                        placeholder = { Text("Ej: 95,50") },
                        singleLine = true,
                        isError = manualRateError != null,
                        supportingText = manualRateError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_manual_rate_input")
                    )
                    if (selectedQuote?.isManual == true) {
                        TextButton(
                            onClick = {
                                showManualRateDialog = false
                                scope.launch {
                                    VenezuelaExchangeRateService.clearManualRateAndRefresh(selectedRateType)
                                }
                            },
                            modifier = Modifier.testTag("${testTagPrefix}_reset_auto_rate_button")
                        ) {
                            Text("Volver a tasa automática")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = VenezuelaExchangeRateService.parseRateInput(manualRateInput)
                        if (parsed == null) {
                            manualRateError = "Ingresa un número mayor a 0."
                        } else {
                            VenezuelaExchangeRateService.setManualRate(selectedRateType, parsed)
                            showManualRateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_save_manual_rate_button")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualRateDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordPartialPaymentDialog(
    order: PendingShipmentOrder,
    onSavePayment: (isPaid: Boolean, totalPaidAmountUsd: Double?, paymentMethod: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var selectedMethod by remember(order.orderId) { mutableStateOf(order.paymentMethod) }
    var amountText by remember(order.orderId) {
        val current = order.paidAmountUsd
        val formatted = if (current > 0.005) {
            if (abs(current - current.roundToLong()) < 0.005) current.roundToLong().toString()
            else String.format(Locale.US, "%.2f", current)
        } else {
            ""
        }
        mutableStateOf(formatted)
    }

    val entered = amountText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val remaining = (order.totalRevenueUsd - entered).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar pago / abono") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Total del pedido: ${ShareListingHelper.formatUsd(order.totalRevenueUsd)}",
                    style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val clean = raw.replace(',', '.')
                        if (clean.isEmpty() || clean.matches(Regex("^\\d{0,7}(\\.\\d{0,2})?$"))) {
                            amountText = raw
                        }
                    },
                    label = { Text("Monto total abonado (USD)") },
                    supportingText = {
                        Text(
                            if (entered >= order.totalRevenueUsd - 0.005) {
                                "Se marcará como pagado completo."
                            } else {
                                "Resta por pagar: ${ShareListingHelper.formatUsd(remaining)}"
                            }
                        )
                    },
                    singleLine = true,
                    textStyle = OneStockMonoMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partial_payment_amount_input")
                )

                Text(
                    text = "Método de pago",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PAYMENT_METHODS.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = if (selectedMethod == method) null else method },
                            label = { Text(method, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSavePayment(true, null, selectedMethod)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("partial_payment_mark_full_button")
                    ) {
                        Text("Pagado 100%", color = ext.success, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            onSavePayment(false, null, selectedMethod)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("partial_payment_mark_unpaid_button")
                    ) {
                        Text("Por pagar", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val isFull = entered >= order.totalRevenueUsd - 0.005
                    onSavePayment(
                        isFull,
                        if (isFull || entered <= 0.005) null else entered,
                        selectedMethod
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("partial_payment_save_button")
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

@Composable
fun DispatchProofViewerDialog(
    order: PendingShipmentOrder,
    proofBase64: String,
    businessProfile: BusinessProfile,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bitmap = remember(proofBase64) {
        runCatching {
            val bytes = Base64.decode(proofBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = "Comprobante de envío",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    val subtitle = listOfNotNull(
                        order.shippingCarrier,
                        order.trackingNumber?.let { "Guía: $it" }
                    ).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("proof_viewer_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar comprobante", tint = Color.White)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Foto del comprobante de envío",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "No se pudo cargar la imagen del comprobante.",
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            ShipmentReceiptGenerator.shareProofBase64ViaWhatsApp(
                                context = context,
                                proofBase64 = proofBase64,
                                caption = order.buildWhatsAppQuickMessage(businessProfile),
                                rawPhone = order.customerPhone,
                                profile = businessProfile
                            ).onFailure {
                                Toast.makeText(context, "No se pudo compartir el comprobante.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("proof_viewer_share_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reenviar por WhatsApp")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaleCompletedShareDialog(
    data: SaleCompletedShareData,
    businessProfile: BusinessProfile,
    onOpenBusinessProfile: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalOneStockColors.current
    val scope = rememberCoroutineScope()

    var sendAllAccounts by remember(data) {
        mutableStateOf(
            data.paymentMethod.isNullOrBlank() ||
                businessProfile.formatPaymentInfoForMessage(data.paymentMethod).isEmpty()
        )
    }
    val isBolivaresMethod = remember(data.paymentMethod) {
        VenezuelaExchangeRateService.isBolivaresPaymentMethod(data.paymentMethod)
    }
    var includeBsWhenAllAccounts by remember(data) {
        mutableStateOf(isBolivaresMethod || data.paymentMethod.isNullOrBlank() || data.bsRateValue != null)
    }
    val includeBsAmount = isBolivaresMethod || (sendAllAccounts && includeBsWhenAllAccounts)

    var selectedBsRateType by remember(data) {
        mutableStateOf(data.bsRateType ?: BsExchangeRateType.EURO_OFICIAL)
    }
    var ratesSnapshot by remember { mutableStateOf(VenezuelaExchangeRateService.getCached()) }
    var isLoadingRates by remember { mutableStateOf(false) }

    LaunchedEffect(includeBsAmount) {
        if (includeBsAmount && (ratesSnapshot == null || !ratesSnapshot!!.hasAnyRate)) {
            isLoadingRates = true
            ratesSnapshot = VenezuelaExchangeRateService.fetchRates()
            isLoadingRates = false
        }
    }

    val totalUsd = remember(data.items) { data.items.sumOf { it.unitPriceUsd * it.quantity } }
    val cleanPaidUsd = remember(data.paidAmountUsd, totalUsd) {
        data.paidAmountUsd?.takeIf { it > 0.005 && it < totalUsd - 0.005 }
    }
    val amountUsdToPay = remember(totalUsd, cleanPaidUsd) {
        if (cleanPaidUsd != null) (totalUsd - cleanPaidUsd).coerceAtLeast(0.0) else totalUsd
    }
    val fallbackRateForSelected = remember(selectedBsRateType, data.bsRateType, data.bsRateValue) {
        if (selectedBsRateType == (data.bsRateType ?: BsExchangeRateType.EURO_OFICIAL)) {
            data.bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
        } else {
            null
        }
    }
    val activeBsRate = remember(ratesSnapshot, selectedBsRateType, fallbackRateForSelected) {
        ratesSnapshot?.quoteFor(selectedBsRateType)?.rateBsPerUnit ?: fallbackRateForSelected
    }

    val paymentInfoText = remember(data.paymentMethod, sendAllAccounts, businessProfile) {
        if (sendAllAccounts) businessProfile.formatPaymentInfoForMessage(null)
        else businessProfile.formatPaymentInfoForMessage(data.paymentMethod)
    }

    val receiptMessage = remember(
        data,
        paymentInfoText,
        businessProfile,
        includeBsAmount,
        selectedBsRateType,
        activeBsRate
    ) {
        ShareListingHelper.buildWhatsAppReceiptText(
            items = data.items,
            channel = data.channel,
            customerName = data.customerName,
            customerPhone = data.customerPhone,
            note = data.note,
            paymentMethod = data.paymentMethod,
            paymentInfoText = paymentInfoText.takeIf { it.isNotBlank() },
            shippingCarrier = data.shippingCarrier,
            shippingDestination = data.shippingDestination,
            customerIdNumber = data.customerIdNumber,
            trackingNumber = data.trackingNumber,
            isPendingShipment = data.isPendingShipment,
            companyName = businessProfile.displayCompanyName,
            paidAmountUsd = data.paidAmountUsd,
            bsRateLabel = if (includeBsAmount && activeBsRate != null) selectedBsRateType.label else null,
            bsRateValue = if (includeBsAmount) activeBsRate else null
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = ext.success,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Venta registrada · ${ShareListingHelper.formatUsd(totalUsd)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (businessProfile.hasAnyPaymentInfo) {
                        "¿Deseas enviar el recibo y tus datos de pago al cliente?"
                    } else {
                        "¿Deseas enviar el recibo al cliente? Aún no has guardado tus datos de pago en Datos de la empresa."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!businessProfile.hasAnyPaymentInfo && onOpenBusinessProfile != null) {
                    TextButton(
                        onClick = onOpenBusinessProfile,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("sale_completed_configure_payments_button")
                    ) {
                        Text("Configurar datos de pago")
                    }
                }

                if ((businessProfile.hasAnyPaymentInfo && !data.paymentMethod.isNullOrBlank()) || (!isBolivaresMethod && sendAllAccounts)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (businessProfile.hasAnyPaymentInfo && !data.paymentMethod.isNullOrBlank()) {
                            FilterChip(
                                selected = !sendAllAccounts,
                                onClick = { sendAllAccounts = false },
                                label = { Text("Solo ${data.paymentMethod}") },
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            FilterChip(
                                selected = sendAllAccounts,
                                onClick = { sendAllAccounts = true },
                                label = { Text("Todas mis cuentas") },
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                        if (!isBolivaresMethod && sendAllAccounts) {
                            FilterChip(
                                selected = includeBsWhenAllAccounts,
                                onClick = { includeBsWhenAllAccounts = !includeBsWhenAllAccounts },
                                label = { Text("Incluir monto en Bs.") },
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("sale_completed_include_bs_chip")
                            )
                        }
                    }
                }

                if (includeBsAmount) {
                    BolivaresRateSelectorPanel(
                        amountUsdToPay = amountUsdToPay,
                        selectedRateType = selectedBsRateType,
                        ratesSnapshot = ratesSnapshot,
                        isLoading = isLoadingRates,
                        onSelectRateType = { selectedBsRateType = it },
                        onRefresh = {
                            scope.launch {
                                isLoadingRates = true
                                ratesSnapshot = VenezuelaExchangeRateService.fetchRates(forceRefresh = true)
                                isLoadingRates = false
                            }
                        },
                        testTagPrefix = "sale_completed",
                        amountLabel = if (cleanPaidUsd != null) "Resta por pagar (Bs.)" else "Total a pagar (Bs.)",
                        fallbackRateValue = fallbackRateForSelected
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceInput,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = receiptMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(receiptMessage))
                        Toast.makeText(context, "Datos copiados al portapapeles.", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sale_completed_copy_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copiar mensaje")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    ShareListingHelper.shareReceiptViaWhatsApp(
                        context = context,
                        rawPhone = data.customerPhone.orEmpty(),
                        receiptText = receiptMessage
                    ).onFailure {
                        Toast.makeText(context, "No se encontró una app para compartir.", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sale_completed_whatsapp_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Enviar por WhatsApp")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sale_completed_dismiss_button")
            ) {
                Text("Cerrar")
            }
        }
    )
}
