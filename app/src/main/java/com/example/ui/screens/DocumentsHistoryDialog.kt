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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.model.BusinessProfile
import com.example.data.share.BusinessDocumentDraft
import com.example.data.share.BusinessDocumentLineItem
import com.example.data.share.BusinessDocumentPdfGenerator
import com.example.data.share.BusinessDocumentType
import com.example.data.share.ShareListingHelper
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import kotlinx.coroutines.launch

private enum class DocHistoryFilter(val label: String) {
    ALL("Todos"),
    QUOTATIONS("Cotizaciones"),
    DELIVERY_NOTES("Notas de entrega")
}

fun BusinessDocumentRecord.toDraft(overrideType: BusinessDocumentType? = null): BusinessDocumentDraft {
    val resolvedType = overrideType ?: if (type == BusinessDocumentRecord.TYPE_DELIVERY_NOTE) {
        BusinessDocumentType.DELIVERY_NOTE
    } else {
        BusinessDocumentType.QUOTATION
    }
    return BusinessDocumentDraft(
        type = resolvedType,
        dateText = dateText,
        customerName = customerName,
        customerAddress = customerAddress,
        customerPhone = customerPhone,
        customerTaxId = customerTaxId,
        items = decodedItems.map {
            BusinessDocumentLineItem(
                description = it.description,
                quantity = it.quantity,
                unitPriceUsd = it.unitPriceUsd
            )
        },
        discountUsd = discountUsd,
        note = note,
        docNumber = if (overrideType == null) docNumber else ""
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentsHistoryDialog(
    documents: List<BusinessDocumentRecord>,
    businessProfile: BusinessProfile,
    onEditDocument: (BusinessDocumentRecord) -> Unit,
    onConvertToDeliveryNote: (BusinessDocumentRecord) -> Unit,
    onConvertToSale: (BusinessDocumentRecord) -> Unit,
    onDeleteDocument: (BusinessDocumentRecord, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current

    var filter by rememberSaveable { mutableStateOf(DocHistoryFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var deletingDoc by remember { mutableStateOf<BusinessDocumentRecord?>(null) }

    val filtered = remember(documents, filter, query) {
        val q = query.trim().lowercase()
        documents.filter { doc ->
            val matchesType = when (filter) {
                DocHistoryFilter.ALL -> true
                DocHistoryFilter.QUOTATIONS -> doc.isQuotation
                DocHistoryFilter.DELIVERY_NOTES -> !doc.isQuotation
            }
            val matchesQuery = q.isEmpty() ||
                doc.docNumber.lowercase().contains(q) ||
                doc.customerName.lowercase().contains(q) ||
                doc.customerPhone.lowercase().contains(q) ||
                doc.dateText.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Historial de documentos",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${documents.size} ${if (documents.size == 1) "documento guardado" else "documentos guardados"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("docs_history_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar historial")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar por cliente, número o teléfono...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("docs_history_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DocHistoryFilter.entries.forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("docs_history_filter_${option.name.lowercase()}")
                            )
                        }
                    }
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
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (documents.isEmpty()) {
                                    "Aún no tienes documentos"
                                } else {
                                    "Sin resultados"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (documents.isEmpty()) {
                                    "Crea tu primera cotización o nota de entrega para tenerla siempre a mano."
                                } else {
                                    "Prueba con otra búsqueda o cambia el filtro."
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { doc ->
                            val itemCount = remember(doc.itemsEncoded) { doc.decodedItems.sumOf { it.quantity } }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("docs_history_card_${doc.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (doc.isQuotation) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = doc.docNumber.ifBlank {
                                                    if (doc.isQuotation) "COT" else "NE"
                                                },
                                                style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (doc.isQuotation) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = if (doc.isQuotation) "Cotización" else "Nota de entrega",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (doc.isConverted) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = ext.successContainer
                                            ) {
                                                Text(
                                                    text = "Convertida",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = ext.onSuccessContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = ShareListingHelper.formatUsd(doc.totalUsd),
                                            style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Text(
                                        text = doc.customerName.ifBlank { "Sin nombre de cliente" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(doc.dateText)
                                            append(" · ")
                                            append(if (itemCount == 1) "1 ud." else "$itemCount uds.")
                                            if (doc.customerPhone.isNotBlank()) {
                                                append(" · ").append(doc.customerPhone)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    BusinessDocumentPdfGenerator.previewPdf(
                                                        context,
                                                        doc.toDraft(),
                                                        businessProfile
                                                    ).onFailure {
                                                        Toast.makeText(context, "No se pudo abrir el PDF.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Ver", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    BusinessDocumentPdfGenerator.sharePdf(
                                                        context,
                                                        doc.toDraft(),
                                                        businessProfile
                                                    ).onFailure {
                                                        Toast.makeText(context, "No se pudo compartir el PDF.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Compartir", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { onEditDocument(doc) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Editar", style = MaterialTheme.typography.labelMedium)
                                        }
                                        if (doc.isQuotation) {
                                            OutlinedButton(
                                                onClick = { onConvertToDeliveryNote(doc) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .align(Alignment.CenterVertically)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Outlined.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Pasar a nota", style = MaterialTheme.typography.labelMedium)
                                            }
                                            if (!doc.isConverted) {
                                                OutlinedButton(
                                                    onClick = { onConvertToSale(doc) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, ext.success),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.CenterVertically)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.PointOfSale,
                                                        contentDescription = null,
                                                        tint = ext.success,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        "Pasar a venta",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = ext.success
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { deletingDoc = doc },
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Eliminar documento",
                                                tint = MaterialTheme.colorScheme.error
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

    val pendingDelete = deletingDoc
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingDoc = null },
            title = { Text("Eliminar documento") },
            text = { Text("¿Seguro que quieres eliminar ${pendingDelete.docNumber.ifBlank { "este documento" }}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingDoc = null
                        onDeleteDocument(pendingDelete) { res ->
                            res.onFailure {
                                Toast.makeText(context, "No se pudo eliminar el documento.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDoc = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
