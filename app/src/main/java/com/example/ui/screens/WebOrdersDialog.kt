package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Product
import com.example.data.model.WebOrderRecord
import com.example.data.share.ShareListingHelper
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private enum class WebOrderFilter(val label: String) {
    ALL("Todos"),
    NEW("Nuevos"),
    CONFIRMED("Confirmados"),
    CONVERTED("Vendidos")
}

@Composable
fun WebOrdersDialog(
    orders: List<WebOrderRecord>,
    allProducts: List<Product>,
    livePortalEnabled: Boolean,
    onOpenLivePortalSettings: () -> Unit,
    onConvertToSale: (WebOrderRecord) -> Unit,
    onUpdateStatus: (orderId: String, newStatus: String) -> Unit,
    onDeleteOrder: (orderId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf(WebOrderFilter.ALL) }
    var pendingDeleteOrder by remember { mutableStateOf<WebOrderRecord?>(null) }

    val productsById = remember(allProducts) {
        allProducts.associateBy { it.id }
    }

    val filteredOrders = remember(orders, selectedFilter) {
        when (selectedFilter) {
            WebOrderFilter.ALL -> orders
            WebOrderFilter.NEW -> orders.filter { it.isNew }
            WebOrderFilter.CONFIRMED -> orders.filter { it.isConfirmed }
            WebOrderFilter.CONVERTED -> orders.filter { it.isConverted }
        }
    }

    val newCount = remember(orders) { orders.count { it.isNew } }
    val confirmedCount = remember(orders) { orders.count { it.isConfirmed } }
    val convertedCount = remember(orders) { orders.count { it.isConverted } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ShoppingBag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pedidos web",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (newCount > 0) {
                                "$newCount nuevo${if (newCount == 1) "" else "s"} · ${orders.size} en total"
                            } else {
                                "${orders.size} pedido${if (orders.size == 1) "" else "s"} recibidos"
                            },
                            style = OneStockMonoSmall,
                            color = if (newCount > 0) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("web_orders_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar pedidos web"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WebOrderFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            WebOrderFilter.ALL -> orders.size
                            WebOrderFilter.NEW -> newCount
                            WebOrderFilter.CONFIRMED -> confirmedCount
                            WebOrderFilter.CONVERTED -> convertedCount
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = if (count > 0) "${filter.label} ($count)" else filter.label,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("web_orders_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                if (!livePortalEnabled && orders.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Tu portal web aún está apagado",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Actívalo en Catálogo web para compartir un enlace en vivo y recibir pedidos directamente aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenLivePortalSettings()
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("web_orders_activate_portal_button")
                        ) {
                            Text("Configurar catálogo web")
                        }
                    }
                } else if (filteredOrders.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (orders.isEmpty()) "Aún no hay pedidos web" else "Sin pedidos en este filtro",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (orders.isEmpty()) {
                                "Cuando un cliente arme su carrito y envíe su pedido desde tu catálogo en vivo, aparecerá aquí al instante."
                            } else {
                                "Prueba con otro filtro para revisar el resto de los pedidos."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredOrders, key = { it.id }) { order ->
                            WebOrderCard(
                                order = order,
                                productsById = productsById,
                                onWhatsApp = {
                                    openWhatsAppForWebOrder(context, order)
                                },
                                onConvertToSale = { onConvertToSale(order) },
                                onConfirm = {
                                    onUpdateStatus(order.id, WebOrderRecord.STATUS_CONFIRMED)
                                },
                                onCancel = {
                                    onUpdateStatus(order.id, WebOrderRecord.STATUS_CANCELLED)
                                },
                                onDeleteClick = { pendingDeleteOrder = order }
                            )
                        }
                    }
                }
            }
        }
    }

    val orderToDelete = pendingDeleteOrder
    if (orderToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteOrder = null },
            title = { Text("Eliminar pedido #${orderToDelete.shortRef}") },
            text = {
                Text("Se borrará el pedido de ${orderToDelete.customerName}. Esta acción no afecta tu inventario ni tus ventas registradas.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteOrder(orderToDelete.id)
                        pendingDeleteOrder = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteOrder = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun WebOrderCard(
    order: WebOrderRecord,
    productsById: Map<String, Product>,
    onWhatsApp: () -> Unit,
    onConvertToSale: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val (badgeBg, badgeFg) = when (order.status) {
        WebOrderRecord.STATUS_NEW -> ext.warningContainer to ext.onWarningContainer
        WebOrderRecord.STATUS_CONFIRMED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        WebOrderRecord.STATUS_CONVERTED -> ext.successContainer to ext.onSuccessContainer
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    val timestampLabel = remember(order.createdAt) {
        val date = order.createdAt?.toDate() ?: return@remember "Recién recibido"
        val fmt = SimpleDateFormat("dd/MM · hh:mm a", Locale.forLanguageTag("es-VE"))
        fmt.timeZone = TimeZone.getTimeZone("America/Caracas")
        fmt.format(date)
    }

    val verifiedTotalUsd = remember(order.items, productsById) {
        order.items.sumOf { item ->
            val realProduct = productsById[item.productId]
            val unitPrice = realProduct?.salePriceUsd ?: item.unitPriceUsd
            unitPrice * item.quantity.coerceAtLeast(1L)
        }
    }

    val hasStockIssue = remember(order.items, productsById) {
        order.items.any { item ->
            val prod = productsById[item.productId]
            prod == null || prod.stock < item.quantity
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.topBarSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("web_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = order.customerName.ifBlank { "Cliente web" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = order.statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "#${order.shortRef} · ${order.customerPhone} · $timestampLabel",
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("web_order_delete_${order.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Eliminar pedido",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.surfaceInput,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    order.items.forEach { item ->
                        val realProduct = productsById[item.productId]
                        val unitPrice = realProduct?.salePriceUsd ?: item.unitPriceUsd
                        val lineTotal = unitPrice * item.quantity.coerceAtLeast(1L)
                        val shortStock = realProduct == null || realProduct.stock < item.quantity
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.quantity}x ${realProduct?.title ?: item.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (shortStock) {
                                    Text(
                                        text = if (realProduct == null) {
                                            "Producto no encontrado en inventario"
                                        } else {
                                            "Stock actual: ${realProduct.stock} disp."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.warning
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ShareListingHelper.formatUsd(lineTotal),
                                style = OneStockMonoSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total con precios actuales",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${ShareListingHelper.formatUsd(verifiedTotalUsd)} USD",
                            style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (order.customerNote.isNotBlank()) {
                Text(
                    text = "Nota: ${order.customerNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (hasStockIssue && !order.isConverted && !order.isCancelled) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Revisa el stock disponible antes de convertir este pedido en venta.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onWarningContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onWhatsApp,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("web_order_wa_${order.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }

                if (!order.isConverted && !order.isCancelled) {
                    Button(
                        onClick = onConvertToSale,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("web_order_convert_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Convertir en venta", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (order.isNew || order.isConfirmed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (order.isNew) {
                        TextButton(
                            onClick = onConfirm,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Confirmar")
                        }
                    }
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancelar pedido", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private fun openWhatsAppForWebOrder(context: android.content.Context, order: WebOrderRecord) {
    val digits = order.customerPhone.filter { it.isDigit() }
    val waPhone = when {
        digits.length == 11 && digits.startsWith("0") -> "58${digits.drop(1)}"
        digits.length >= 10 -> digits
        else -> {
            Toast.makeText(context, "Teléfono no válido para WhatsApp.", Toast.LENGTH_SHORT).show()
            return
        }
    }
    val msg = "Hola ${order.customerName}, recibimos tu pedido web #${order.shortRef} (${order.itemsSummary}). Te escribo para confirmar disponibilidad y forma de entrega."
    val url = "https://wa.me/$waPhone?text=${Uri.encode(msg)}"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "No se pudo abrir WhatsApp.", Toast.LENGTH_SHORT).show()
    }
}
