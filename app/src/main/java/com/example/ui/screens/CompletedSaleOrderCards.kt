package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.PendingShipmentOrder

private val OrderCardShape = RoundedCornerShape(14.dp)
private val OrderThumbShape = RoundedCornerShape(10.dp)
private val PillShape = RoundedCornerShape(999.dp)
private val NoteBoxShape = RoundedCornerShape(10.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompletedSaleOrderCard(
    order: PendingShipmentOrder,
    productsById: Map<String, Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onEditClick: () -> Unit,
    onVoidClick: () -> Unit,
    onRecordPaymentClick: () -> Unit = {},
    onShareReceiptClick: () -> Unit = {},
    onCreateDeliveryNoteClick: () -> Unit = {},
    onViewProofClick: () -> Unit = {},
    onWhatsAppClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val dateLabel = remember(order.soldAtMillis, order.sales.firstOrNull()?.dayKey) {
        formatOrderDateTime(order.soldAtMillis, order.sales.firstOrNull()?.dayKey.orEmpty())
    }

    EnsureOrderThumbnailsLoaded(
        order = order,
        productsById = productsById,
        localPhotosByProduct = localPhotosByProduct,
        onEnsurePhotosLoaded = onEnsurePhotosLoaded
    )

    Surface(
        shape = OrderCardShape,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("completed_sale_card_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (order.sales.size == 1) {
                val sale = order.sales.first()
                val product = productsById[sale.productId]
                val localThumb = localPhotosByProduct[sale.productId]?.firstOrNull()?.imageBase64
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProductThumbnailImage(
                        remoteUrl = sale.productThumbUrl ?: product?.photoUrls?.firstOrNull(),
                        localBase64 = localThumb,
                        contentDescription = sale.productTitle,
                        targetSizePx = 160,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(OrderThumbShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
                            text = "${sale.quantity} x ${ShareListingHelper.formatUsd(sale.unitSalePriceUsd)}$commissionTag",
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = buildString {
                            if (!order.customerName.isNullOrBlank()) {
                                append(order.customerName)
                                append(" · ")
                            }
                            append(dateLabel)
                        }
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChannelBrandBadgeIcon(
                        channel = order.channel,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = order.customerName ?: "Venta (${order.sales.size} artículos)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = buildString {
                            if (!order.customerPhone.isNullOrBlank()) {
                                append(order.customerPhone)
                                append(" · ")
                            }
                            append(dateLabel)
                        }
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    order.sales.forEach { sale ->
                        OrderLineItemRow(
                            sale = sale,
                            product = productsById[sale.productId],
                            localThumb = localPhotosByProduct[sale.productId]?.firstOrNull()?.imageBase64
                        )
                    }
                }
            }

            if (!order.extraNote.isNullOrBlank()) {
                Text(
                    text = "Nota: ${order.extraNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val trackingLabel = listOfNotNull(
                order.shippingCarrier,
                order.trackingNumber?.let { "Guía $it" }
            ).joinToString(" · ")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (order.wasShipped) {
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        ShippedStatusBadge()
                    }
                }
                val isPartial = !order.isPaid && order.isPartiallyPaid && order.paidAmountUsd > 0.005
                Surface(
                    shape = PillShape,
                    color = when {
                        order.isPaid -> ext.successContainer
                        isPartial -> ext.warningContainer
                        else -> MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = when {
                            order.isPaid -> "Pagado"
                            isPartial -> "Abono ${ShareListingHelper.formatUsd(order.paidAmountUsd)}"
                            else -> "Por pagar"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            order.isPaid -> ext.onSuccessContainer
                            isPartial -> ext.onWarningContainer
                            else -> MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (!order.paymentMethod.isNullOrBlank()) {
                    OrderMetaChip(
                        text = order.paymentMethod,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                if (trackingLabel.isNotEmpty()) {
                    OrderMetaChip(
                        text = trackingLabel,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!order.isPaid) {
                    OrderQuickActionChip(
                        label = if (order.isPartiallyPaid) "Abonar más" else "Abono",
                        icon = Icons.Outlined.Payments,
                        onClick = onRecordPaymentClick,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                OrderQuickActionChip(
                    label = "Recibo",
                    icon = Icons.Outlined.ReceiptLong,
                    onClick = onShareReceiptClick,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                OrderQuickActionChip(
                    label = "Nota PDF",
                    icon = Icons.Outlined.Description,
                    onClick = onCreateDeliveryNoteClick,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (!order.dispatchProofBase64.isNullOrBlank()) {
                    OrderQuickActionChip(
                        label = "Comprobante",
                        icon = Icons.Outlined.Image,
                        onClick = onViewProofClick,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ShareListingHelper.formatSignedUsd(order.totalProfitUsd),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (order.totalProfitUsd >= 0.0) ext.success else MaterialTheme.colorScheme.error
                    )
                    val unitsTag = if (order.totalUnits == 1L) "1 ud" else "${order.totalUnits} uds"
                    Text(
                        text = "Cobro: ${ShareListingHelper.formatUsd(order.totalRevenueUsd)} · $unitsTag",
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!order.customerPhone.isNullOrBlank()) {
                        IconButton(
                            onClick = onWhatsAppClick,
                            modifier = Modifier
                                .semantics { contentDescription = "Escribir por WhatsApp" }
                                .testTag("whatsapp_sale_${order.orderId}")
                        ) {
                            ChannelBrandBadgeIcon(
                                channel = SaleChannel.DIRECT,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_sale_${order.orderId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Editar venta",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onVoidClick,
                        modifier = Modifier.testTag("void_sale_${order.orderId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestoreFromTrash,
                            contentDescription = "Anular venta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShippedOrderCard(
    order: PendingShipmentOrder,
    productsById: Map<String, Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onEnsurePhotosLoaded: (Product) -> Unit,
    onTogglePaid: () -> Unit,
    onEditClick: () -> Unit,
    onReturnToPendingClick: () -> Unit,
    onRecordPaymentClick: () -> Unit = {},
    onShareReceiptClick: () -> Unit = {},
    onCreateDeliveryNoteClick: () -> Unit = {},
    onViewProofClick: () -> Unit = {},
    onWhatsAppClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val dateLabel = remember(order.soldAtMillis, order.sales.firstOrNull()?.dayKey) {
        formatOrderDateTime(order.soldAtMillis, order.sales.firstOrNull()?.dayKey.orEmpty())
    }

    EnsureOrderThumbnailsLoaded(
        order = order,
        productsById = productsById,
        localPhotosByProduct = localPhotosByProduct,
        onEnsurePhotosLoaded = onEnsurePhotosLoaded
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("shipped_order_card_${order.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = order.customerName ?: "Cliente sin nombre",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!order.customerPhone.isNullOrBlank()) {
                        Text(
                            text = order.customerPhone,
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!order.customerPhone.isNullOrBlank()) {
                    IconButton(
                        onClick = onWhatsAppClick,
                        modifier = Modifier
                            .semantics { contentDescription = "Escribir por WhatsApp" }
                            .testTag("whatsapp_shipped_order_${order.orderId}")
                    ) {
                        ChannelBrandBadgeIcon(
                            channel = SaleChannel.DIRECT,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_shipped_order_${order.orderId}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar pedido enviado",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                    ShippedStatusBadge(verticalPaddingDp = 5)
                }
                PaidStatusTogglePill(
                    isPaid = order.isPaid,
                    isPartiallyPaid = order.isPartiallyPaid,
                    paidAmountUsd = order.paidAmountUsd,
                    onToggle = onTogglePaid,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag("toggle_shipped_paid_${order.orderId}")
                )
                Surface(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    shape = PillShape,
                    color = ext.surfaceInput,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChannelBrandBadgeIcon(channel = order.channel, modifier = Modifier.size(16.dp))
                        Text(
                            text = order.channel.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (!order.paymentMethod.isNullOrBlank()) {
                    OrderMetaChip(
                        text = order.paymentMethod,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                val trackingLabel = listOfNotNull(
                    order.shippingCarrier,
                    order.trackingNumber?.let { "Guía $it" }
                ).joinToString(" · ")
                if (trackingLabel.isNotEmpty()) {
                    OrderMetaChip(
                        text = trackingLabel,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                order.sales.forEach { sale ->
                    OrderLineItemRow(
                        sale = sale,
                        product = productsById[sale.productId],
                        localThumb = localPhotosByProduct[sale.productId]?.firstOrNull()?.imageBase64
                    )
                }
            }

            if (!order.extraNote.isNullOrBlank()) {
                Surface(
                    shape = NoteBoxShape,
                    color = ext.surfaceInput,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nota: ${order.extraNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!order.isPaid) {
                    OrderQuickActionChip(
                        label = if (order.isPartiallyPaid) "Abonar más" else "Abono",
                        icon = Icons.Outlined.Payments,
                        onClick = onRecordPaymentClick,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                OrderQuickActionChip(
                    label = "Recibo",
                    icon = Icons.Outlined.ReceiptLong,
                    onClick = onShareReceiptClick,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                OrderQuickActionChip(
                    label = "Nota PDF",
                    icon = Icons.Outlined.Description,
                    onClick = onCreateDeliveryNoteClick,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (!order.dispatchProofBase64.isNullOrBlank()) {
                    OrderQuickActionChip(
                        label = "Ver comprobante",
                        icon = Icons.Outlined.Image,
                        onClick = onViewProofClick,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val unitsText = if (order.totalUnits == 1L) "1 unidad" else "${order.totalUnits} unidades"
                    Text(
                        text = "Total · $unitsText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ShareListingHelper.formatUsd(order.totalRevenueUsd),
                        style = OneStockMonoMedium.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedButton(
                    onClick = onReturnToPendingClick,
                    shape = PillShape,
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("return_shipped_order_${order.orderId}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Por enviar",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.onWarningContainer,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShippedStatusBadge(verticalPaddingDp: Int = 2) {
    val ext = LocalOneStockColors.current
    Surface(
        shape = PillShape,
        color = ext.successContainer,
        border = BorderStroke(0.75.dp, ext.success.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = verticalPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalShipping,
                contentDescription = null,
                tint = ext.onSuccessContainer,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Enviado",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ext.onSuccessContainer
            )
        }
    }
}

@Composable
internal fun OrderMetaChip(
    text: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Surface(
        shape = PillShape,
        color = ext.surfaceInput,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun OrderQuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = ext.surfaceInput,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EnsureOrderThumbnailsLoaded(
    order: PendingShipmentOrder,
    productsById: Map<String, Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onEnsurePhotosLoaded: (Product) -> Unit
) {
    LaunchedEffect(order.sales, productsById, localPhotosByProduct) {
        for (sale in order.sales) {
            if (!sale.productThumbUrl.isNullOrBlank()) continue
            val product = productsById[sale.productId] ?: continue
            if (product.localPhotoIds.isNotEmpty() && localPhotosByProduct[product.id].isNullOrEmpty()) {
                onEnsurePhotosLoaded(product)
            }
        }
    }
}
