package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.CustomerSummary
import com.example.data.share.ShareListingHelper
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.PendingShipmentOrder
import com.example.ui.viewmodel.SalesViewModel

@Composable
internal fun CustomerAutocompleteSuggestions(
    query: String,
    customers: List<CustomerSummary>,
    onSelect: (CustomerSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalOneStockColors.current
    val matches = remember(query, customers) {
        val q = query.trim().lowercase()
        if (q.length < 2 || customers.isEmpty()) return@remember emptyList()
        customers.asSequence()
            .filter { c ->
                val sameExact = c.name.trim().equals(q, ignoreCase = true)
                !sameExact && (
                    c.name.lowercase().contains(q) ||
                        c.phone.orEmpty().contains(q)
                    )
            }
            .take(4)
            .toList()
    }
    if (matches.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceInput,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            matches.forEachIndexed { idx, customer ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelect(customer) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!customer.phone.isNullOrBlank()) {
                            Text(
                                text = customer.phone,
                                style = OneStockMonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (customer.ordersCount > 0) {
                        Text(
                            text = "${customer.ordersCount} ${if (customer.ordersCount == 1) "compra" else "compras"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < matches.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
fun CustomersDialog(
    customers: List<CustomerSummary>,
    allOrders: List<PendingShipmentOrder>,
    documents: List<BusinessDocumentRecord>,
    onOpenOrder: ((PendingShipmentOrder) -> Unit)? = null,
    onOpenDocument: ((BusinessDocumentRecord) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var onlyWithBalance by rememberSaveable { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<CustomerSummary?>(null) }

    val debtorsCount = remember(customers) {
        customers.count { it.pendingBalanceUsd > 0.01 }
    }

    val filtered = remember(customers, query, onlyWithBalance) {
        val q = query.trim().lowercase()
        customers.filter { customer ->
            val matchesDebt = !onlyWithBalance || customer.pendingBalanceUsd > 0.01
            val matchesQuery = q.isEmpty() ||
                customer.name.lowercase().contains(q) ||
                customer.phone.orEmpty().lowercase().contains(q) ||
                customer.taxId.orEmpty().lowercase().contains(q)
            matchesDebt && matchesQuery
        }
    }

    Dialog(
        onDismissRequest = {
            if (selectedCustomer != null) selectedCustomer = null else onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val active = selectedCustomer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (active != null) {
                        IconButton(
                            onClick = { selectedCustomer = null },
                            modifier = Modifier.testTag("customers_detail_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver a clientes")
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = active?.name ?: "Clientes",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (active != null) {
                                active.phone?.takeIf { it.isNotBlank() } ?: "Sin teléfono"
                            } else {
                                "${customers.size} ${if (customers.size == 1) "cliente registrado" else "clientes registrados"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("customers_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar clientes")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (active == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar cliente por nombre o teléfono...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                            .testTag("customers_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !onlyWithBalance,
                            onClick = { onlyWithBalance = false },
                            label = { Text("Todos (${customers.size})") },
                            modifier = Modifier.testTag("customers_filter_all")
                        )
                        FilterChip(
                            selected = onlyWithBalance,
                            onClick = { onlyWithBalance = !onlyWithBalance },
                            label = { Text("Por cobrar ($debtorsCount)") },
                            modifier = Modifier.testTag("customers_filter_debtors")
                        )
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    customers.isEmpty() -> "Aún no tienes clientes"
                                    onlyWithBalance && query.isBlank() -> "Todo cobrado"
                                    else -> "Sin resultados"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    customers.isEmpty() -> "Se agregan automáticamente cuando registras ventas o cotizaciones."
                                    onlyWithBalance && query.isBlank() -> "Ningún cliente tiene saldo pendiente por cobrar."
                                    else -> "Prueba con otro nombre, cédula o teléfono."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.key }) { customer ->
                                val initials = customer.name.trim().split(" ")
                                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                    .take(2)
                                    .joinToString("")
                                    .ifEmpty { "C" }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedCustomer = customer }
                                        .testTag("customer_card_${customer.key}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 64.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = initials,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = customer.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${customer.ordersCount} ${if (customer.ordersCount == 1) "pedido" else "pedidos"}")
                                                    if (customer.documentsCount > 0) {
                                                        append(" · ${customer.documentsCount} docs")
                                                    }
                                                    if (!customer.phone.isNullOrBlank()) {
                                                        append(" · ${customer.phone}")
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = ShareListingHelper.formatUsd(customer.totalSpentUsd),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = InstrumentSansFontFamily,
                                                    fontFeatureSettings = "tnum",
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (customer.pendingBalanceUsd > 0.005) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.errorContainer
                                                ) {
                                                    Text(
                                                        text = "Debe ${ShareListingHelper.formatUsd(customer.pendingBalanceUsd)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val customerOrders = remember(active.key, allOrders) {
                        allOrders.filter {
                            SalesViewModel.customerKeyFor(it.customerName, it.customerPhone) == active.key
                        }
                    }
                    val customerDocs = remember(active.key, documents) {
                        documents.filter {
                            SalesViewModel.customerKeyFor(it.customerName, it.customerPhone) == active.key
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CustomerStatCol("Pedidos", active.ordersCount.toString())
                                        CustomerStatCol("Total comprado", ShareListingHelper.formatUsd(active.totalSpentUsd))
                                        CustomerStatCol(
                                            "Por cobrar",
                                            ShareListingHelper.formatUsd(active.pendingBalanceUsd),
                                            highlightError = active.pendingBalanceUsd > 0.005
                                        )
                                    }
                                    if (!active.address.isNullOrBlank()) {
                                        Text(
                                            text = "Dirección: ${active.address}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!active.taxId.isNullOrBlank()) {
                                        Text(
                                            text = "RIF/Cédula: ${active.taxId}",
                                            style = OneStockMonoSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!active.phone.isNullOrBlank()) {
                                        Button(
                                            onClick = {
                                                val msg = if (active.pendingBalanceUsd > 0.005) {
                                                    "¡Hola ${active.name}! Te escribimos para coordinar tu saldo pendiente de ${ShareListingHelper.formatUsd(active.pendingBalanceUsd)}."
                                                } else {
                                                    "¡Hola ${active.name}!"
                                                }
                                                ShareListingHelper.openWhatsAppChat(context, active.phone, msg).onFailure {
                                                    Toast.makeText(context, "No se pudo abrir WhatsApp.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ext.success,
                                                contentColor = ext.onSuccess
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("customer_whatsapp_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Escribir por WhatsApp")
                                        }
                                    }
                                }
                            }
                        }

                        if (customerOrders.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Pedidos (${customerOrders.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            items(customerOrders, key = { "ord_${it.orderId}" }) { order ->
                                val day = order.sales.firstOrNull()?.dayKey.orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (onOpenOrder != null) {
                                                Modifier.clickable { onOpenOrder(order) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("customer_order_card_${order.orderId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = order.sales.joinToString(", ") { "${it.quantity}x ${it.productTitle}" },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(SalesViewModel.formatDayKeyShort(day))
                                                    append(" · ").append(order.channel.shortLabel)
                                                    if (order.isPendingShipment) append(" · Por enviar")
                                                    else if (order.wasShipped) append(" · Enviado")
                                                    if (!order.shippingCarrier.isNullOrBlank()) append(" (${order.shippingCarrier})")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = ShareListingHelper.formatUsd(order.totalRevenueUsd),
                                                style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            val (label, bg, fg) = when {
                                                order.isPaid -> Triple("Pagado", ext.successContainer, ext.onSuccessContainer)
                                                order.isPartiallyPaid -> Triple(
                                                    "Abono ${ShareListingHelper.formatUsd(order.paidAmountUsd)}",
                                                    ext.warningContainer,
                                                    ext.onWarningContainer
                                                )
                                                else -> Triple("Por pagar", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                                            }
                                            Surface(shape = RoundedCornerShape(999.dp), color = bg) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (customerDocs.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Documentos (${customerDocs.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            items(customerDocs, key = { "doc_${it.id}" }) { doc ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (onOpenDocument != null) {
                                                Modifier.clickable { onOpenDocument(doc) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("customer_doc_card_${doc.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${doc.docNumber} · ${if (doc.isQuotation) "Cotización" else "Nota de entrega"}",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = doc.dateText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = ShareListingHelper.formatUsd(doc.totalUsd),
                                            style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerStatCol(
    label: String,
    value: String,
    highlightError: Boolean = false
) {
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
            color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}
