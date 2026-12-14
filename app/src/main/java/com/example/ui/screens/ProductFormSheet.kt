package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ImportedMlProduct
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import com.example.ui.components.Base64Image
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormSheet(
    editingProduct: Product?,
    existingLocalPhotos: List<ProductPhoto>,
    prefilledFromMl: ImportedMlProduct?,
    prefilledManualUrl: String?,
    prefilledFromAi: AiPrefillPayload? = null,
    isSaving: Boolean,
    onSave: (
        draft: ProductDraft,
        keepLocalPhotoIds: List<String>,
        newPickedUris: List<Uri>,
        removedLocalPhotoIds: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        mutableStateOf(
            editingProduct?.title
                ?: prefilledFromMl?.title
                ?: prefilledFromAi?.suggestion?.suggestedTitle
                ?: ""
        )
    }
    var description by remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        mutableStateOf(
            editingProduct?.description
                ?: prefilledFromMl?.description
                ?: prefilledFromAi?.suggestion?.description
                ?: ""
        )
    }
    var sku by remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        mutableStateOf(
            editingProduct?.sku
                ?: prefilledFromMl?.sku
                ?: prefilledFromAi?.suggestion?.sku
                ?: ""
        )
    }
    var vehicleCompatibility by remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        mutableStateOf(
            editingProduct?.vehicleCompatibility
                ?: prefilledFromMl?.vehicleCompatibility
                ?: prefilledFromAi?.suggestion?.vehicleCompatibility
                ?: ""
        )
    }
    var salePriceText by remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        val initial = editingProduct?.salePriceUsd
            ?: prefilledFromMl?.salePriceUsd
            ?: prefilledFromAi?.suggestion?.suggestedPriceUsd
        mutableStateOf(if (initial != null && initial > 0.0) initial.toString() else "")
    }
    var costText by remember(editingProduct) {
        val initial = editingProduct?.costUsd
        mutableStateOf(if (initial != null && initial > 0.0) initial.toString() else "")
    }
    var stockText by remember(editingProduct, prefilledFromMl) {
        val initial = editingProduct?.stock ?: prefilledFromMl?.stock ?: 1L
        mutableStateOf(initial.toString())
    }
    var lowStockText by remember(editingProduct) {
        mutableStateOf((editingProduct?.lowStockThreshold ?: 2L).toString())
    }
    var mlUrl by remember(editingProduct, prefilledFromMl, prefilledManualUrl) {
        mutableStateOf(editingProduct?.mlUrl ?: prefilledFromMl?.mlUrl ?: prefilledManualUrl ?: "")
    }

    val remotePhotoUrls = remember(editingProduct, prefilledFromMl, prefilledFromAi) {
        mutableStateListOf<String>().apply {
            addAll(
                editingProduct?.photoUrls
                    ?: prefilledFromMl?.photoUrls
                    ?: prefilledFromAi?.selectedRemoteUrls
                    ?: emptyList()
            )
        }
    }
    val keptLocalPhotos = remember(existingLocalPhotos) {
        mutableStateListOf<ProductPhoto>().apply { addAll(existingLocalPhotos) }
    }
    val removedLocalPhotoIds = remember { mutableStateListOf<String>() }
    val newPickedUris = remember(prefilledFromAi) {
        mutableStateListOf<Uri>().apply {
            val captured = prefilledFromAi?.capturedPhotoUri
            if (captured != null) add(captured)
        }
    }

    var showAddPhotoUrlDialog by remember { mutableStateOf(false) }
    var photoUrlInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        val totalLocal = keptLocalPhotos.size + newPickedUris.size
        if (success && captured != null && totalLocal < 6) {
            newPickedUris.add(captured)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        val totalLocal = keptLocalPhotos.size + newPickedUris.size
        val remaining = (6 - totalLocal).coerceAtLeast(0)
        newPickedUris.addAll(uris.take(remaining))
    }

    val parsedCost = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val parsedSale = salePriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val liveProfit = parsedSale - parsedCost
    val liveMargin = if (parsedSale > 0.0) (liveProfit / parsedSale) * 100.0 else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    editingProduct != null -> "Editar repuesto"
                    prefilledFromAi != null -> "Revisar repuesto escaneado"
                    prefilledFromMl != null -> "Revisar repuesto importado"
                    else -> "Nuevo repuesto"
                },
                style = MaterialTheme.typography.headlineSmall
            )

            if (prefilledFromMl?.currencyNote != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = prefilledFromMl.currencyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (prefilledFromAi != null) {
                val note = listOfNotNull(
                    prefilledFromAi.suggestion.priceRangeNote.takeIf { it.isNotBlank() },
                    prefilledFromAi.suggestion.mlPriceReferenceNote
                ).joinToString("\n")
                if (note.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ProfitEmeraldContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            // Photos Section
            Text(
                text = "Fotos del producto (${remotePhotoUrls.size + keptLocalPhotos.size + newPickedUris.size})",
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(remotePhotoUrls) { url ->
                    RemovableThumbBox(
                        onRemove = { remotePhotoUrls.remove(url) }
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Foto remota",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                items(keptLocalPhotos, key = { it.id }) { photo ->
                    RemovableThumbBox(
                        onRemove = {
                            keptLocalPhotos.remove(photo)
                            removedLocalPhotoIds.add(photo.id)
                        }
                    ) {
                        Base64Image(
                            base64 = photo.imageBase64,
                            contentDescription = "Foto guardada",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                items(newPickedUris) { uri ->
                    RemovableThumbBox(
                        onRemove = { newPickedUris.remove(uri) }
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Nueva foto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val uri = ShareListingHelper.createCameraCaptureUri(context)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("take_form_photo_button")
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cámara", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_gallery_photos_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Galería", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showAddPhotoUrlDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_photo_url_button")
                ) {
                    Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("URL", maxLines = 1)
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título del repuesto *") },
                placeholder = { Text("Ej: Pastillas de freno Toyota Corolla 2016") },
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_title_input")
            )

            // Pricing & Profit Row
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Costo USD ($)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input")
                )
                OutlinedTextField(
                    value = salePriceText,
                    onValueChange = { salePriceText = it },
                    label = { Text("Precio Venta USD ($)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sale_price_input")
                )
            }

            // Live unit profit preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ProfitEmeraldContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ganancia neta por unidad:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${if (liveProfit >= 0) "+" else ""}${ShareListingHelper.formatUsd(liveProfit)} (${String.format("%.0f", liveMargin)}%)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (liveProfit >= 0) ProfitEmerald else MaterialTheme.colorScheme.error
                    )
                }
            }

            // Stock & Low stock threshold
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                    label = { Text("Stock disponible") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_stock_input")
                )
                OutlinedTextField(
                    value = lowStockText,
                    onValueChange = { lowStockText = it.filter { c -> c.isDigit() } },
                    label = { Text("Alerta stock bajo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("Código / Nro. Parte") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sku_input")
                )
                OutlinedTextField(
                    value = vehicleCompatibility,
                    onValueChange = { vehicleCompatibility = it },
                    label = { Text("Marca / Vehículo") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_vehicle_input")
                )
            }

            OutlinedTextField(
                value = mlUrl,
                onValueChange = { mlUrl = it },
                label = { Text("Enlace de publicación Mercado Libre (opcional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descripción para clientes") },
                placeholder = { Text("Estado, marca, medidas, ubicación o envíos...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_description_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        validationError = "Ingresa el título del repuesto."
                        return@Button
                    }
                    val cost = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val sale = salePriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    if (cost < 0.0 || sale < 0.0) {
                        validationError = "Los precios en USD no pueden ser negativos."
                        return@Button
                    }
                    validationError = null
                    val draft = ProductDraft(
                        title = cleanTitle,
                        description = description.trim(),
                        sku = sku.trim(),
                        vehicleCompatibility = vehicleCompatibility.trim(),
                        costUsd = cost,
                        salePriceUsd = sale,
                        stock = stockText.toLongOrNull() ?: 0L,
                        lowStockThreshold = lowStockText.toLongOrNull() ?: 2L,
                        channels = emptyList(),
                        photoUrls = remotePhotoUrls.toList(),
                        mlUrl = mlUrl.trim().takeIf { it.isNotEmpty() },
                        fbUrl = null,
                        mlItemId = editingProduct?.mlItemId ?: prefilledFromMl?.mlItemId
                    )
                    onSave(
                        draft,
                        keptLocalPhotos.map { it.id },
                        newPickedUris.toList(),
                        removedLocalPhotoIds.toList()
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardando...")
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar repuesto")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAddPhotoUrlDialog) {
        AlertDialog(
            onDismissRequest = { showAddPhotoUrlDialog = false },
            title = { Text("Agregar URL de foto") },
            text = {
                OutlinedTextField(
                    value = photoUrlInput,
                    onValueChange = { photoUrlInput = it },
                    label = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = photoUrlInput.trim()
                        if (trimmed.startsWith("https://") && remotePhotoUrls.size < 10) {
                            remotePhotoUrls.add(trimmed)
                        }
                        photoUrlInput = ""
                        showAddPhotoUrlDialog = false
                    }
                ) {
                    Text("Agregar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPhotoUrlDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun RemovableThumbBox(
    onRemove: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SlateSurfaceVariant)
    ) {
        content()
        Surface(
            onClick = onRemove,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.68f),
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Quitar foto",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
