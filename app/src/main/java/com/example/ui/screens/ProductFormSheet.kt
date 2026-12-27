package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.importer.MercadoLibreImporter
import com.example.data.model.ImportedMlProduct
import com.example.data.model.Product
import com.example.data.model.ProductDraft
import com.example.data.model.ProductPhoto
import com.example.data.share.ShareListingHelper
import com.example.ui.components.Base64Image
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.viewmodel.PhotoStudioState
import kotlinx.coroutines.launch
import java.util.Locale

private sealed interface StudioTarget {
    val previewModel: Any
    val sourceUri: Uri?
    val remoteUrl: String?

    data class LocalUri(val uri: Uri) : StudioTarget {
        override val previewModel: Any get() = uri
        override val sourceUri: Uri get() = uri
        override val remoteUrl: String? get() = null
    }

    data class RemoteUrl(val url: String) : StudioTarget {
        override val previewModel: Any get() = url
        override val sourceUri: Uri? get() = null
        override val remoteUrl: String get() = url
    }

    data class ExistingLocal(val photo: ProductPhoto, val cacheUri: Uri) : StudioTarget {
        override val previewModel: Any get() = cacheUri
        override val sourceUri: Uri get() = cacheUri
        override val remoteUrl: String? get() = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormSheet(
    editingProduct: Product?,
    existingLocalPhotos: List<ProductPhoto>,
    prefilledFromMl: ImportedMlProduct?,
    prefilledManualUrl: String?,
    prefilledWarehouseLocation: String = "",
    prefilledCroppedPhotoUri: Uri? = null,
    photoStudioState: PhotoStudioState = PhotoStudioState.Idle,
    isSaving: Boolean,
    onAutoEnhanceNewPhotos: (uris: List<Uri>, whitenBackground: Boolean, onDone: (List<Uri>) -> Unit) -> Unit = { uris, _, onDone -> onDone(uris) },
    onEnhancePhotoLocal: (sourceUri: Uri?, remoteUrl: String?, whitenBackground: Boolean) -> Unit = { _, _, _ -> },
    onEnhancePhotoAi: (sourceUri: Uri?, remoteUrl: String?) -> Unit = { _, _ -> },
    onResetPhotoStudio: () -> Unit = {},
    onOpenGeminiKeySetup: () -> Unit = {},
    onSave: (
        draft: ProductDraft,
        keepLocalPhotoIds: List<String>,
        newPickedUris: List<Uri>,
        removedLocalPhotoIds: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingProduct, prefilledFromMl) {
        mutableStateOf(
            editingProduct?.title
                ?: prefilledFromMl?.title
                ?: ""
        )
    }
    var description by remember(editingProduct, prefilledFromMl) {
        mutableStateOf(
            editingProduct?.description
                ?: prefilledFromMl?.description
                ?: ""
        )
    }
    var sku by remember(editingProduct, prefilledFromMl) {
        mutableStateOf(
            editingProduct?.sku
                ?: prefilledFromMl?.sku
                ?: ""
        )
    }
    var vehicleCompatibility by remember(editingProduct, prefilledFromMl) {
        mutableStateOf(
            editingProduct?.vehicleCompatibility
                ?: prefilledFromMl?.vehicleCompatibility
                ?: ""
        )
    }
    var salePriceText by remember(editingProduct, prefilledFromMl) {
        val initial = editingProduct?.salePriceUsd ?: prefilledFromMl?.salePriceUsd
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
    var warehouseLocation by remember(editingProduct, prefilledWarehouseLocation) {
        mutableStateOf(editingProduct?.warehouseLocation ?: prefilledWarehouseLocation)
    }
    var showMoreDetails by remember(editingProduct, prefilledFromMl, prefilledManualUrl) {
        mutableStateOf(
            editingProduct != null ||
                prefilledFromMl != null ||
                !prefilledManualUrl.isNullOrBlank()
        )
    }

    val remotePhotoUrls = remember(editingProduct, prefilledFromMl) {
        mutableStateListOf<String>().apply {
            addAll(
                editingProduct?.photoUrls
                    ?: prefilledFromMl?.photoUrls
                    ?: emptyList()
            )
        }
    }
    val keptLocalPhotos = remember(existingLocalPhotos) {
        mutableStateListOf<ProductPhoto>().apply { addAll(existingLocalPhotos) }
    }
    val removedLocalPhotoIds = remember { mutableStateListOf<String>() }
    val newPickedUris = remember(prefilledCroppedPhotoUri) {
        mutableStateListOf<Uri>().apply {
            if (prefilledCroppedPhotoUri != null) {
                add(prefilledCroppedPhotoUri)
            }
        }
    }

    var showAddPhotoUrlDialog by remember { mutableStateOf(false) }
    var photoUrlInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var autoEnhanceOnAdd by remember { mutableStateOf(true) }
    var isAutoEnhancing by remember { mutableStateOf(false) }
    var activeStudioTarget by remember { mutableStateOf<StudioTarget?>(null) }

    val addIncomingUris: (List<Uri>) -> Unit = { incoming ->
        val totalLocal = keptLocalPhotos.size + newPickedUris.size
        val remaining = (6 - totalLocal).coerceAtLeast(0)
        val trimmed = incoming.take(remaining)
        if (trimmed.isNotEmpty()) {
            if (autoEnhanceOnAdd) {
                isAutoEnhancing = true
                onAutoEnhanceNewPhotos(trimmed, true) { enhanced ->
                    newPickedUris.addAll(enhanced)
                    isAutoEnhancing = false
                }
            } else {
                newPickedUris.addAll(trimmed)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        if (success && captured != null) {
            addIncomingUris(listOf(captured))
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        addIncomingUris(uris)
    }

    val parsedCost = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val parsedSale = salePriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val liveProfit = parsedSale - parsedCost
    val liveMargin = if (parsedSale > 0.0) (liveProfit / parsedSale) * 100.0 else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    editingProduct != null -> "Editar repuesto"
                    prefilledFromMl != null -> "Revisar ML"
                    else -> "Nuevo repuesto"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (prefilledFromMl?.currencyNote != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = prefilledFromMl.currencyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Card 1: Photos
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Fotos (${remotePhotoUrls.size + keptLocalPhotos.size + newPickedUris.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = InstrumentSansFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (isAutoEnhancing) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Mejorando...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (remotePhotoUrls.isNotEmpty() || keptLocalPhotos.isNotEmpty() || newPickedUris.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(remotePhotoUrls, key = { "remote_$it" }) { url ->
                                RemovableThumbBox(
                                    onRemove = { remotePhotoUrls.remove(url) },
                                    onOpenStudio = {
                                        onResetPhotoStudio()
                                        activeStudioTarget = StudioTarget.RemoteUrl(url)
                                    }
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
                                    },
                                    onOpenStudio = {
                                        scope.launch {
                                            val tempUri = ShareListingHelper.saveBase64ToCacheUri(context, photo.imageBase64)
                                            if (tempUri != null) {
                                                onResetPhotoStudio()
                                                activeStudioTarget = StudioTarget.ExistingLocal(photo, tempUri)
                                            }
                                        }
                                    }
                                ) {
                                    Base64Image(
                                        base64 = photo.imageBase64,
                                        contentDescription = "Foto guardada",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            items(newPickedUris, key = { "uri_$it" }) { uri ->
                                RemovableThumbBox(
                                    onRemove = { newPickedUris.remove(uri) },
                                    onOpenStudio = {
                                        onResetPhotoStudio()
                                        activeStudioTarget = StudioTarget.LocalUri(uri)
                                    }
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
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val uri = ShareListingHelper.createCameraCaptureUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                }.onFailure {
                                    pendingCameraUri = null
                                    Toast.makeText(
                                        context,
                                        "No se pudo abrir la cámara en este dispositivo.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ext.cardSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("take_form_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Tomar foto con cámara",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "No se pudo abrir la galería de fotos.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ext.cardSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("pick_gallery_photos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Elegir fotos de galería",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddPhotoUrlDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ext.cardSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("add_photo_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddLink,
                                contentDescription = "Agregar foto por URL",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.aiContainer,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = ext.aiAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Estudio automático",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.onAiContainer
                                )
                                Text(
                                    text = "Mejora luz y fondo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.onAiContainer.copy(alpha = 0.78f)
                                )
                            }
                            Switch(
                                checked = autoEnhanceOnAdd,
                                onCheckedChange = { autoEnhanceOnAdd = it },
                                modifier = Modifier.testTag("auto_enhance_photos_switch")
                            )
                        }
                    }
                }
            }

            // Card 2: Essential Fields (Title, Price, Stock, Warehouse Location)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sell,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Datos principales",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título *") },
                        placeholder = { Text("Ej: Pastillas Toyota Corolla 2016") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_title_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = salePriceText,
                            onValueChange = { salePriceText = it },
                            label = { Text("Venta $") },
                            placeholder = { Text("0.00") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("product_sale_price_input")
                        )
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                            label = { Text("Stock") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("product_stock_input")
                        )
                    }

                    OutlinedTextField(
                        value = warehouseLocation,
                        onValueChange = { warehouseLocation = it },
                        label = { Text("Ubicación en almacén") },
                        placeholder = { Text("Ej: Estante A-04, Pasillo 2") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_warehouse_input")
                    )
                }
            }

            // Card 3: Collapsible Optional Details (Cost, Min Stock, SKU, Vehicle, ML Link, Description)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showMoreDetails = !showMoreDetails }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("toggle_more_details_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Más detalles (opcional)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Costo, SKU, vehículo, enlace y notas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showMoreDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showMoreDetails) "Ocultar detalles" else "Mostrar detalles",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = showMoreDetails) {
                        Column(
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = costText,
                                    onValueChange = { costText = it },
                                    label = { Text("Costo $") },
                                    placeholder = { Text("0.00") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("product_cost_input")
                                )
                                OutlinedTextField(
                                    value = lowStockText,
                                    onValueChange = { lowStockText = it.filter { c -> c.isDigit() } },
                                    label = { Text("Stock mínimo") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (parsedCost > 0.0 || parsedSale > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (liveProfit >= 0) ext.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (liveProfit >= 0) ext.success.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ganancia estimada",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (liveProfit >= 0) ext.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = "${ShareListingHelper.formatSignedUsd(liveProfit)} (${String.format(Locale.US, "%.0f", liveMargin)}%)",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = InstrumentSansFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (liveProfit >= 0) ext.success else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = sku,
                                    onValueChange = { sku = it },
                                    label = { Text("Código / SKU") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("product_sku_input")
                                )
                                OutlinedTextField(
                                    value = vehicleCompatibility,
                                    onValueChange = { vehicleCompatibility = it },
                                    label = { Text("Vehículo") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("product_vehicle_input")
                                )
                            }

                            OutlinedTextField(
                                value = mlUrl,
                                onValueChange = { mlUrl = it },
                                label = { Text("Enlace ML") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Descripción") },
                                placeholder = { Text("Marca, estado, medidas...") },
                                minLines = 2,
                                maxLines = 5,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("product_description_input")
                            )
                        }
                    }
                }
            }

            validationError?.let { errorText ->
                Text(
                    text = errorText,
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
                        warehouseLocation = warehouseLocation.trim(),
                        costUsd = cost,
                        salePriceUsd = sale,
                        stock = stockText.toLongOrNull() ?: 0L,
                        lowStockThreshold = lowStockText.toLongOrNull() ?: 2L,
                        channels = editingProduct?.channels ?: emptyList(),
                        photoUrls = remotePhotoUrls.toList(),
                        mlUrl = mlUrl.trim().takeIf { it.isNotEmpty() },
                        fbUrl = editingProduct?.fbUrl,
                        mlItemId = editingProduct?.mlItemId ?: prefilledFromMl?.mlItemId
                    )
                    onSave(
                        draft,
                        keptLocalPhotos.map { it.id },
                        newPickedUris.toList(),
                        removedLocalPhotoIds.toList()
                    )
                },
                enabled = !isSaving && !isAutoEnhancing,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button")
            ) {
                if (isSaving || isAutoEnhancing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSaving) "Guardando..." else "Mejorando fotos...")
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAddPhotoUrlDialog) {
        val parsedUrls = remember(photoUrlInput) {
            MercadoLibreImporter.extractAllPhotoUrlsStatic(photoUrlInput)
        }
        val newUniqueCount = remember(parsedUrls, remotePhotoUrls.toList()) {
            parsedUrls.count { it !in remotePhotoUrls }
        }
        AlertDialog(
            onDismissRequest = { showAddPhotoUrlDialog = false },
            containerColor = ext.topBarSurface,
            title = { Text("URLs de fotos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pega 1 o más enlaces (sin límite).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = photoUrlInput,
                        onValueChange = { photoUrlInput = it },
                        label = { Text("Enlaces de imagen") },
                        placeholder = { Text("https://.../foto1.jpg\nhttps://.../foto2.jpg") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val clipText = ShareListingHelper.readClipboardText(context)
                                    if (clipText != null) {
                                        photoUrlInput = if (photoUrlInput.isBlank()) {
                                            clipText
                                        } else {
                                            "${photoUrlInput.trimEnd()}\n$clipText"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("paste_photo_urls_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar URLs")
                            }
                        },
                        singleLine = false,
                        minLines = 3,
                        maxLines = 8,
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("photo_urls_multiline_input")
                    )
                    if (parsedUrls.isNotEmpty()) {
                        Text(
                            text = if (newUniqueCount == parsedUrls.size) {
                                "${parsedUrls.size} URL(s) válidas detectadas"
                            } else {
                                "$newUniqueCount URL(s) nuevas (${parsedUrls.size - newUniqueCount} ya agregadas)"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = newUniqueCount > 0,
                    shape = RoundedCornerShape(999.dp),
                    onClick = {
                        parsedUrls.forEach { url ->
                            if (url !in remotePhotoUrls) {
                                remotePhotoUrls.add(url)
                            }
                        }
                        photoUrlInput = ""
                        showAddPhotoUrlDialog = false
                    },
                    modifier = Modifier.testTag("confirm_photo_urls_button")
                ) {
                    Text(if (newUniqueCount > 1) "Agregar $newUniqueCount fotos" else "Agregar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPhotoUrlDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val studioTarget = activeStudioTarget
    if (studioTarget != null) {
        PhotoStudioDialog(
            originalModel = studioTarget.previewModel,
            studioState = photoStudioState,
            onEnhanceLocal = { whitenBg ->
                onEnhancePhotoLocal(studioTarget.sourceUri, studioTarget.remoteUrl, whitenBg)
            },
            onEnhanceAi = {
                onEnhancePhotoAi(studioTarget.sourceUri, studioTarget.remoteUrl)
            },
            onApplyEnhanced = { enhancedUri ->
                when (studioTarget) {
                    is StudioTarget.LocalUri -> {
                        val idx = newPickedUris.indexOf(studioTarget.uri)
                        if (idx >= 0) {
                            newPickedUris[idx] = enhancedUri
                        } else {
                            newPickedUris.add(0, enhancedUri)
                        }
                    }
                    is StudioTarget.RemoteUrl -> {
                        remotePhotoUrls.remove(studioTarget.url)
                        newPickedUris.add(0, enhancedUri)
                    }
                    is StudioTarget.ExistingLocal -> {
                        keptLocalPhotos.remove(studioTarget.photo)
                        removedLocalPhotoIds.add(studioTarget.photo.id)
                        newPickedUris.add(0, enhancedUri)
                    }
                }
                onResetPhotoStudio()
                activeStudioTarget = null
            },
            onOpenGeminiKeySetup = onOpenGeminiKeySetup,
            onDismiss = {
                onResetPhotoStudio()
                activeStudioTarget = null
            }
        )
    }
}

@Composable
private fun RemovableThumbBox(
    onRemove: () -> Unit,
    onOpenStudio: () -> Unit,
    content: @Composable () -> Unit
) {
    val ext = LocalOneStockColors.current
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ext.mediaSurface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
    ) {
        content()
        IconButton(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Quitar foto",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .minimumInteractiveComponentSize()
                .clickable(onClick = onOpenStudio)
                .padding(4.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ext.aiContainer.copy(alpha = 0.94f),
                contentColor = ext.onAiContainer,
                border = BorderStroke(0.75.dp, ext.aiAccent.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = "Abrir Estudio Fotográfico",
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Estudio",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
