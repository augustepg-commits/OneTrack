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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.BusinessProfile
import com.example.data.model.CustomerSummary
import com.example.data.model.DocumentLineCodec
import com.example.data.model.DocumentLineSnapshot
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.share.BusinessDocumentDraft
import com.example.data.share.BusinessDocumentLineItem
import com.example.data.share.BusinessDocumentPdfGenerator
import com.example.data.share.BusinessDocumentType
import com.example.data.share.ShareListingHelper
import com.example.ui.components.ProductThumbnailImage
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import com.example.ui.theme.OneStockMonoSmall
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private data class EditableDocumentRow(
    val id: Long,
    val description: String = "",
    val quantityText: String = "1",
    val unitPriceText: String = "",
    val sourceProductId: String? = null
) {
    val quantity: Int
        get() = quantityText.toIntOrNull()?.coerceAtLeast(0) ?: 0

    val unitPrice: Double
        get() = unitPriceText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val lineTotal: Double
        get() = quantity * unitPrice
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentCreatorDialog(
    documentType: BusinessDocumentType,
    allProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    businessProfile: BusinessProfile = BusinessProfile.DEFAULT,
    existingDocument: BusinessDocumentRecord? = null,
    prefillDraft: BusinessDocumentDraft? = null,
    suggestedSequence: Long = 1L,
    customers: List<CustomerSummary> = emptyList(),
    onSaveDocument: ((BusinessDocumentRecord, onDone: (Result<String>) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current

    val stateKey = remember(documentType, existingDocument?.id, prefillDraft) {
        Triple(documentType, existingDocument?.id, prefillDraft)
    }
    val typeCode = if (documentType == BusinessDocumentType.DELIVERY_NOTE) {
        BusinessDocumentRecord.TYPE_DELIVERY_NOTE
    } else {
        BusinessDocumentRecord.TYPE_QUOTATION
    }
    val activeSequence = existingDocument?.sequenceNumber ?: suggestedSequence
    val activeDocNumber = remember(existingDocument, typeCode, activeSequence) {
        existingDocument?.docNumber?.takeIf { it.isNotBlank() }
            ?: BusinessDocumentRecord.formatDocNumber(typeCode, activeSequence)
    }
    var savedDocumentId by remember(stateKey) { mutableStateOf(existingDocument?.id.orEmpty()) }

    val initialDraft = remember(stateKey, existingDocument, prefillDraft, businessProfile) {
        existingDocument?.toDraft() ?: prefillDraft
    }
    val defaultNoteForType = if (documentType == BusinessDocumentType.DELIVERY_NOTE) {
        businessProfile.defaultDeliveryNote
    } else {
        businessProfile.defaultQuotationNote.ifBlank { documentType.defaultNote }
    }

    var dateText by remember(stateKey) {
        mutableStateOf(
            initialDraft?.dateText?.takeIf { it.isNotBlank() }
                ?: BusinessDocumentPdfGenerator.defaultDateText(city = businessProfile.displayCity)
        )
    }
    var customerName by remember(stateKey) { mutableStateOf(initialDraft?.customerName.orEmpty()) }
    var customerAddress by remember(stateKey) { mutableStateOf(initialDraft?.customerAddress.orEmpty()) }
    var customerPhone by remember(stateKey) { mutableStateOf(initialDraft?.customerPhone.orEmpty()) }
    var customerTaxId by remember(stateKey) { mutableStateOf(initialDraft?.customerTaxId.orEmpty()) }
    var discountText by remember(stateKey) {
        val d = initialDraft?.discountUsd ?: 0.0
        mutableStateOf(if (d > 0.005) formatEditablePrice(d) else "")
    }
    var noteText by remember(stateKey) {
        mutableStateOf(initialDraft?.note ?: defaultNoteForType)
    }

    val initialRows = remember(stateKey) {
        val items = initialDraft?.items.orEmpty()
        if (items.isEmpty()) {
            listOf(EditableDocumentRow(id = 1L))
        } else {
            items.mapIndexed { idx, item ->
                EditableDocumentRow(
                    id = idx + 1L,
                    description = item.description,
                    quantityText = item.quantity.coerceAtLeast(1).toString(),
                    unitPriceText = formatEditablePrice(item.unitPriceUsd)
                )
            }
        }
    }
    var nextRowId by remember(stateKey) { mutableLongStateOf(initialRows.size + 1L) }
    var rows by remember(stateKey) { mutableStateOf(initialRows) }
    var suppressCustomerSuggestions by remember(stateKey) { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showInventoryPicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var busyAction by remember { mutableStateOf<String?>(null) }

    val validLineItems = remember(rows) {
        rows.mapNotNull { row ->
            val desc = row.description.trim()
            if (desc.isNotEmpty() && row.quantity > 0) {
                BusinessDocumentLineItem(
                    description = desc,
                    quantity = row.quantity,
                    unitPriceUsd = row.unitPrice
                )
            } else {
                null
            }
        }
    }
    val discountUsd = remember(discountText) {
        discountText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }
    val subtotalUsd = remember(rows) { rows.sumOf { it.lineTotal } }
    val totalUsd = remember(subtotalUsd, discountUsd) { (subtotalUsd - discountUsd).coerceAtLeast(0.0) }

    fun buildDraftOrShowError(): BusinessDocumentDraft? {
        if (validLineItems.isEmpty()) {
            validationError = "Agrega al menos un artículo con descripción y cantidad mayor a 0."
            return null
        }
        validationError = null
        return BusinessDocumentDraft(
            type = documentType,
            dateText = dateText.trim().ifBlank {
                BusinessDocumentPdfGenerator.defaultDateText(city = businessProfile.displayCity)
            },
            customerName = customerName.trim(),
            customerAddress = customerAddress.trim(),
            customerPhone = customerPhone.trim(),
            customerTaxId = customerTaxId.trim(),
            items = validLineItems,
            discountUsd = discountUsd,
            note = noteText.trim(),
            docNumber = activeDocNumber
        )
    }

    fun persistDraftIfEnabled(draft: BusinessDocumentDraft) {
        val saver = onSaveDocument ?: return
        val encoded = DocumentLineCodec.encode(
            draft.items.map { DocumentLineSnapshot(it.description, it.quantity, it.unitPriceUsd) }
        )
        val record = BusinessDocumentRecord(
            id = savedDocumentId,
            type = typeCode,
            sequenceNumber = activeSequence,
            docNumber = activeDocNumber,
            dateText = draft.dateText,
            customerName = draft.customerName,
            customerAddress = draft.customerAddress,
            customerPhone = draft.customerPhone,
            customerTaxId = draft.customerTaxId,
            itemsEncoded = encoded,
            discountUsd = draft.effectiveDiscountUsd,
            totalUsd = draft.totalUsd,
            note = draft.note,
            status = existingDocument?.status ?: BusinessDocumentRecord.STATUS_ACTIVE
        )
        saver(record) { res ->
            res.onSuccess { id ->
                if (id.isNotBlank()) savedDocumentId = id
            }
        }
    }

    fun exportPdf(previewOnly: Boolean) {
        if (busyAction != null) return
        val draft = buildDraftOrShowError() ?: return
        persistDraftIfEnabled(draft)
        busyAction = if (previewOnly) "preview" else "share"
        scope.launch {
            val result = if (previewOnly) {
                BusinessDocumentPdfGenerator.previewPdf(context, draft, businessProfile)
            } else {
                BusinessDocumentPdfGenerator.sharePdf(context, draft, businessProfile)
            }
            busyAction = null
            result.onFailure { err ->
                val message = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "No se pudo generar el PDF."
                validationError = message
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun addProductFromInventory(product: Product) {
        validationError = null
        val existingIndex = rows.indexOfFirst {
            it.sourceProductId == product.id && it.description.trim() == product.title.trim()
        }
        if (existingIndex >= 0) {
            rows = rows.mapIndexed { idx, row ->
                if (idx == existingIndex) row.copy(quantityText = (row.quantity + 1).toString()) else row
            }
            return
        }
        val formattedPrice = formatEditablePrice(product.salePriceUsd)
        val blankOnly = rows.size == 1 && rows.first().description.isBlank() && rows.first().unitPriceText.isBlank()
        if (blankOnly) {
            rows = listOf(
                rows.first().copy(
                    description = product.title.trim(),
                    quantityText = "1",
                    unitPriceText = formattedPrice,
                    sourceProductId = product.id
                )
            )
        } else {
            val id = nextRowId++
            rows = rows + EditableDocumentRow(
                id = id,
                description = product.title.trim(),
                quantityText = "1",
                unitPriceText = formattedPrice,
                sourceProductId = product.id
            )
        }
    }

    Dialog(
        onDismissRequest = { if (busyAction == null) onDismiss() },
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
                    .imePadding()
            ) {
                // Header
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
                                imageVector = if (documentType == BusinessDocumentType.QUOTATION) {
                                    Icons.Outlined.Description
                                } else {
                                    Icons.Outlined.Receipt
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existingDocument != null) {
                                "Editar ${documentType.title} · $activeDocNumber"
                            } else {
                                "${documentType.menuLabel} · $activeDocNumber"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(businessProfile.displayCompanyName)
                                if (businessProfile.taxId.isNotBlank()) {
                                    append(" · ").append(businessProfile.taxId.trim())
                                }
                            },
                            style = OneStockMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { if (busyAction == null) onDismiss() },
                        modifier = Modifier.testTag("doc_creator_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar editor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable form body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Date section
                    DocumentSectionCard(title = "Fecha del documento") {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            label = { Text("Ciudad y fecha") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.testTag("doc_date_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarToday,
                                        contentDescription = "Seleccionar fecha",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_date_input")
                        )
                    }

                    // Customer section
                    DocumentSectionCard(title = "Datos del cliente") {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = {
                                customerName = it
                                suppressCustomerSuggestions = false
                            },
                            label = { Text("Nombre / Razón Social") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_customer_name_input")
                        )
                        if (!suppressCustomerSuggestions) {
                            CustomerAutocompleteSuggestions(
                                query = customerName,
                                customers = customers,
                                onSelect = { picked ->
                                    customerName = picked.name
                                    if (!picked.phone.isNullOrBlank()) customerPhone = picked.phone
                                    if (!picked.address.isNullOrBlank()) customerAddress = picked.address
                                    if (!picked.taxId.isNullOrBlank()) customerTaxId = picked.taxId
                                    suppressCustomerSuggestions = true
                                }
                            )
                        }
                        OutlinedTextField(
                            value = customerAddress,
                            onValueChange = { customerAddress = it },
                            label = { Text("Dirección") },
                            minLines = 2,
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_customer_address_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = customerPhone,
                                onValueChange = { customerPhone = it },
                                label = { Text("Teléfono") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("doc_customer_phone_input")
                            )
                            OutlinedTextField(
                                value = customerTaxId,
                                onValueChange = { customerTaxId = it },
                                label = { Text(documentType.idLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("doc_customer_rif_input")
                            )
                        }
                    }

                    // Line items section
                    DocumentSectionCard(title = "Artículos (${rows.size})") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showInventoryPicker = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_pick_inventory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Del inventario",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    validationError = null
                                    rows = rows + EditableDocumentRow(id = nextRowId++)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_add_manual_item_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Agregar manual",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        rows.forEachIndexed { index, row ->
                            DocumentLineItemCard(
                                index = index,
                                row = row,
                                canRemove = rows.size > 1,
                                onDescriptionChange = { value ->
                                    validationError = null
                                    rows = rows.map { if (it.id == row.id) it.copy(description = value) else it }
                                },
                                onQuantityChange = { value ->
                                    if (value.isEmpty() || value.all { ch -> ch.isDigit() }) {
                                        validationError = null
                                        rows = rows.map { if (it.id == row.id) it.copy(quantityText = value) else it }
                                    }
                                },
                                onPriceChange = { value ->
                                    if (isValidDecimalInput(value)) {
                                        rows = rows.map { if (it.id == row.id) it.copy(unitPriceText = value) else it }
                                    }
                                },
                                onRemove = {
                                    rows = rows.filterNot { it.id == row.id }
                                }
                            )
                        }
                    }

                    // Discount, note & totals
                    DocumentSectionCard(title = "Descuento y nota") {
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { if (isValidDecimalInput(it)) discountText = it },
                            label = { Text("Descuento $ (opcional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_discount_input")
                        )
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Nota (opcional)") },
                            minLines = 2,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_note_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.surfaceInput,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SummaryAmountRow(
                                    label = "Subtotal",
                                    amountText = ShareListingHelper.formatUsd(subtotalUsd),
                                    emphasized = false
                                )
                                if (discountUsd > 0.005) {
                                    SummaryAmountRow(
                                        label = "Descuento",
                                        amountText = "-${ShareListingHelper.formatUsd(discountUsd)}",
                                        emphasized = false
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                SummaryAmountRow(
                                    label = "Total USD",
                                    amountText = ShareListingHelper.formatUsd(totalUsd),
                                    emphasized = true
                                )
                            }
                        }
                    }

                    if (validationError != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Sticky bottom action bar
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ShareListingHelper.formatUsd(totalUsd),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { exportPdf(previewOnly = true) },
                        enabled = busyAction == null,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_preview_pdf_button")
                    ) {
                        if (busyAction == "preview") {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver")
                    }

                    Button(
                        onClick = { exportPdf(previewOnly = false) },
                        enabled = busyAction == null,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_generate_pdf_button")
                    ) {
                        if (busyAction == "share") {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generar PDF")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = datePickerState.selectedDateMillis
                        if (selected != null) {
                            dateText = BusinessDocumentPdfGenerator.formatDateFromUtcMillis(selected, dateText)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showInventoryPicker) {
        DocumentInventoryPickerDialog(
            allProducts = allProducts,
            localPhotosByProduct = localPhotosByProduct,
            onSelectProduct = { product ->
                addProductFromInventory(product)
                showInventoryPicker = false
            },
            onDismiss = { showInventoryPicker = false }
        )
    }
}

@Composable
private fun DocumentSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val ext = LocalOneStockColors.current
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun DocumentLineItemCard(
    index: Int,
    row: EditableDocumentRow,
    canRemove: Boolean,
    onDescriptionChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val ext = LocalOneStockColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceInput,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_item_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ítem #${index + 1}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ShareListingHelper.formatUsd(row.lineTotal),
                        style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (canRemove) {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.testTag("doc_remove_item_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar artículo",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = row.description,
                onValueChange = onDescriptionChange,
                label = { Text("Descripción") },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(10.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_item_desc_$index")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    OutlinedButton(
                        onClick = { onQuantityChange((row.quantity - 1).coerceAtLeast(1).toString()) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("doc_item_qty_minus_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Restar cantidad",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OutlinedTextField(
                        value = row.quantityText,
                        onValueChange = onQuantityChange,
                        label = { Text("Cant.") },
                        singleLine = true,
                        textStyle = OneStockMonoMedium.copy(textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doc_item_qty_$index")
                    )
                    OutlinedButton(
                        onClick = { onQuantityChange((row.quantity + 1).toString()) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("doc_item_qty_plus_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Sumar cantidad",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = row.unitPriceText,
                    onValueChange = onPriceChange,
                    label = { Text("Precio $") },
                    singleLine = true,
                    textStyle = OneStockMonoMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("doc_item_price_$index")
                )
            }
        }
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    amountText: String,
    emphasized: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasized) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = amountText,
            style = if (emphasized) {
                MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                )
            } else {
                OneStockMonoMedium
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DocumentInventoryPickerDialog(
    allProducts: List<Product>,
    localPhotosByProduct: Map<String, List<ProductPhoto>>,
    onSelectProduct: (Product) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(allProducts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allProducts
        else allProducts.filter {
            it.title.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.vehicleCompatibility.lowercase().contains(q) ||
                it.warehouseLocation.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ext.topBarSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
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
                    Text(
                        text = "Elegir del inventario",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar selector"
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por nombre, código o vehículo...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_inventory_search_input")
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No se encontraron repuestos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val localThumb = localPhotosByProduct[product.id]?.firstOrNull()?.imageBase64
                            val subtitle = buildString {
                                if (product.sku.isNotBlank()) append(product.sku).append(" · ")
                                append(if (product.stock > 0L) "Stock: ${product.stock}" else "Sin stock")
                                if (product.vehicleCompatibility.isNotBlank()) {
                                    append(" · ").append(product.vehicleCompatibility)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectProduct(product) }
                                    .testTag("doc_pick_product_${product.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ProductThumbnailImage(
                                        remoteUrl = product.photoUrls.firstOrNull(),
                                        localBase64 = localThumb,
                                        contentDescription = product.title,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitle,
                                            style = OneStockMonoSmall,
                                            color = if (product.stock > 0L) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = ShareListingHelper.formatUsd(product.salePriceUsd),
                                        style = OneStockMonoMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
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

private fun isValidDecimalInput(raw: String): Boolean {
    if (raw.isEmpty()) return true
    var seenSeparator = false
    for (ch in raw) {
        if (ch.isDigit()) continue
        if ((ch == '.' || ch == ',') && !seenSeparator) {
            seenSeparator = true
            continue
        }
        return false
    }
    return true
}

private fun formatEditablePrice(amount: Double): String {
    val safe = amount.coerceAtLeast(0.0)
    val whole = safe.roundToLong().toDouble()
    return if (abs(safe - whole) < 0.005) {
        safe.roundToLong().toString()
    } else {
        String.format(Locale.US, "%.2f", safe)
    }
}
