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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    val trackingNumber: String? = null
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
        paidAmountUsd = if (isPartiallyPaid) paidAmountUsd else null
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

fun PendingShipmentOrder.buildWhatsAppQuickMessage(): String {
    val cleanName = customerName?.trim().orEmpty()
    val greeting = if (cleanName.isNotEmpty()) "¡Hola $cleanName!" else "¡Hola!"
    val totalStr = ShareListingHelper.formatUsd(totalRevenueUsd)
    return when {
        !isPaid && isPartiallyPaid ->
            "$greeting Te escribimos sobre tu pedido (total $totalStr). Queda un saldo pendiente de ${ShareListingHelper.formatUsd(pendingAmountUsd)}."
        !isPaid ->
            "$greeting Te escribimos sobre tu pedido por $totalStr. Avísanos cuando realices el pago para coordinar."
        isPendingShipment ->
            "$greeting Tu pedido por $totalStr está en preparación para envío."
        !trackingNumber.isNullOrBlank() ->
            "$greeting Te compartimos la guía de tu pedido${shippingCarrier?.let { " por $it" }.orEmpty()}: $trackingNumber."
        else ->
            "$greeting ¡Gracias por tu compra de $totalStr!"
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
                                caption = order.buildWhatsAppQuickMessage(),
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
