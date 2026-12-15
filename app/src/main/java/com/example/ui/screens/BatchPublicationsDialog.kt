package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.importer.MercadoLibreImporter
import com.example.data.model.ImportedMlProduct
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.GoogleSansFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.OnProfitEmeraldContainer
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.StudioOnAmber
import com.example.ui.viewmodel.BatchImportUiState
import com.example.ui.viewmodel.BatchItemStatus
import com.example.ui.viewmodel.BatchPublicationItem

@Composable
fun BatchPublicationsDialog(
    batchState: BatchImportUiState,
    onEnqueueUrls: (String) -> Unit,
    onCancelExtraction: () -> Unit,
    onAddEmptyRows: (Int) -> Unit,
    onDuplicateItem: (String) -> Unit,
    onUpdateItem: (String, (BatchPublicationItem) -> BatchPublicationItem) -> Unit,
    onAddPhotoUrls: (itemId: String, rawUrlsText: String) -> Unit,
    onRemovePhotoUrl: (itemId: String, photoUrl: String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onBrowserExtracted: (itemId: String, ImportedMlProduct) -> Unit,
    onBrowserCaptureBitmapWithAi: (itemId: String, Bitmap) -> Unit,
    onClearQueue: () -> Unit,
    onSaveAllSelected: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showPasteUrlsDialog by remember { mutableStateOf(false) }
    var pasteUrlsInput by remember { mutableStateOf("") }
    var photoDialogTargetId by remember { mutableStateOf<String?>(null) }
    var photoUrlsInput by remember { mutableStateOf("") }
    var activeBrowserItem by remember { mutableStateOf<BatchPublicationItem?>(null) }

    val selectedValidCount = remember(batchState.items) {
        batchState.items.count { it.isSelected && it.title.trim().isNotEmpty() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DynamicFeed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lote (${batchState.items.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = GoogleSansFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$selectedValidCount listas • sin límite",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = GoogleSansFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (batchState.items.isNotEmpty() && !batchState.isSavingBatch) {
                                IconButton(
                                    onClick = onClearQueue,
                                    modifier = Modifier.testTag("batch_clear_all_button")
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Vaciar lista")
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("batch_close_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                            }
                        }

                        // Quick Toolbar: Add Unlimited ML URLs or Manual Rows
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showPasteUrlsDialog = true },
                                enabled = !batchState.isSavingBatch,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MercadoAmber,
                                    contentColor = StudioOnAmber
                                ),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(42.dp)
                                    .testTag("batch_add_urls_button")
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("URLs ML", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onAddEmptyRows(1) },
                                enabled = !batchState.isSavingBatch,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(42.dp)
                                    .testTag("batch_add_single_manual_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Agregar 1", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "1",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = GoogleSansFamily,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = { onAddEmptyRows(5) },
                                enabled = !batchState.isSavingBatch,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(42.dp)
                                    .testTag("batch_add_five_manual_button")
                            ) {
                                Icon(Icons.Rounded.LibraryAdd, contentDescription = "Agregar 5", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "+5",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = GoogleSansFamily,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }

                        if (batchState.isExtracting) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${batchState.extractedCount} / ${batchState.extractTotalCount}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = GoogleSansFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(
                                        onClick = onCancelExtraction,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Detener")
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = {
                                        if (batchState.extractTotalCount > 0) {
                                            batchState.extractedCount.toFloat() / batchState.extractTotalCount.toFloat()
                                        } else 0f
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Body
                if (batchState.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DynamicFeed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "Sin publicaciones",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Toca URLs ML, +1 o +5 arriba",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = batchState.items,
                            key = { _, item -> item.id }
                        ) { index, item ->
                            BatchPublicationCard(
                                index = index,
                                item = item,
                                isBusy = batchState.isSavingBatch,
                                onToggleSelect = { checked ->
                                    onUpdateItem(item.id) { it.copy(isSelected = checked) }
                                },
                                onDuplicate = { onDuplicateItem(item.id) },
                                onRemove = { onRemoveItem(item.id) },
                                onUpdate = { transform -> onUpdateItem(item.id, transform) },
                                onOpenAddPhotoUrls = {
                                    photoUrlsInput = ""
                                    photoDialogTargetId = item.id
                                },
                                onRemovePhotoUrl = { url -> onRemovePhotoUrl(item.id, url) },
                                onOpenMlBrowser = { activeBrowserItem = item }
                            )
                        }
                    }
                }

                // Bottom Save Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$selectedValidCount listas",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (batchState.isSavingBatch) {
                                    "${batchState.savedCount} / ${batchState.saveTotalCount}"
                                } else {
                                    "Al catálogo"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onSaveAllSelected,
                            enabled = selectedValidCount > 0 && !batchState.isSavingBatch,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("batch_publish_all_button")
                        ) {
                            if (batchState.isSavingBatch) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardando...")
                            } else {
                                Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Publicar ($selectedValidCount)",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = GoogleSansFamily,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteUrlsDialog) {
        val detected = remember(pasteUrlsInput) {
            MercadoLibreImporter.extractAllUrlsStatic(pasteUrlsInput)
        }
        AlertDialog(
            onDismissRequest = { showPasteUrlsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("URLs Mercado Libre") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pega 1 o más enlaces (sin límite).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pasteUrlsInput,
                        onValueChange = { pasteUrlsInput = it },
                        label = { Text("Enlaces MLV / meli.la") },
                        placeholder = { Text("https://articulo.mercadolibre.com.ve/MLV-...\nhttps://meli.la/...") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                                    if (!clipText.isNullOrBlank()) {
                                        pasteUrlsInput = if (pasteUrlsInput.isBlank()) {
                                            clipText.trim()
                                        } else {
                                            "${pasteUrlsInput.trimEnd()}\n${clipText.trim()}"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("batch_dialog_paste_urls_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar enlaces")
                            }
                        },
                        singleLine = false,
                        minLines = 4,
                        maxLines = 10,
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_dialog_urls_input")
                    )
                    if (detected.isNotEmpty()) {
                        Text(
                            text = "${detected.size} detectados",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = GoogleSansFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = detected.isNotEmpty(),
                    onClick = {
                        onEnqueueUrls(pasteUrlsInput)
                        pasteUrlsInput = ""
                        showPasteUrlsDialog = false
                    },
                    modifier = Modifier.testTag("batch_dialog_confirm_urls_button")
                ) {
                    Text(
                        text = if (detected.size > 1) "Agregar (${detected.size})" else "Agregar",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = GoogleSansFamily,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteUrlsDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val targetPhotoItemId = photoDialogTargetId
    if (targetPhotoItemId != null) {
        val parsedPhotoUrls = remember(photoUrlsInput) {
            MercadoLibreImporter.extractAllPhotoUrlsStatic(photoUrlsInput)
        }
        AlertDialog(
            onDismissRequest = { photoDialogTargetId = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("URLs de fotos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pega 1 o más enlaces de imagen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = photoUrlsInput,
                        onValueChange = { photoUrlsInput = it },
                        label = { Text("URLs (https://...)") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                                    if (!clipText.isNullOrBlank()) {
                                        photoUrlsInput = if (photoUrlsInput.isBlank()) {
                                            clipText.trim()
                                        } else {
                                            "${photoUrlsInput.trimEnd()}\n${clipText.trim()}"
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar URLs")
                            }
                        },
                        singleLine = false,
                        minLines = 3,
                        maxLines = 8,
                        colors = studioOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (parsedPhotoUrls.isNotEmpty()) {
                        Text(
                            text = "${parsedPhotoUrls.size} detectadas",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = GoogleSansFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = parsedPhotoUrls.isNotEmpty(),
                    onClick = {
                        onAddPhotoUrls(targetPhotoItemId, photoUrlsInput)
                        photoUrlsInput = ""
                        photoDialogTargetId = null
                    }
                ) {
                    Text("Agregar (${parsedPhotoUrls.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { photoDialogTargetId = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val browserItem = activeBrowserItem
    val browserUrl = browserItem?.mlUrl ?: browserItem?.sourceUrl?.takeIf { it.isNotBlank() }
    if (browserItem != null && browserUrl != null) {
        MlBrowserDialog(
            initialUrl = browserUrl,
            onExtracted = { imported ->
                activeBrowserItem = null
                onBrowserExtracted(browserItem.id, imported)
            },
            onCaptureBitmapWithAi = { bmp ->
                activeBrowserItem = null
                onBrowserCaptureBitmapWithAi(browserItem.id, bmp)
            },
            onDismiss = { activeBrowserItem = null }
        )
    }
}

@Composable
private fun BatchPublicationCard(
    index: Int,
    item: BatchPublicationItem,
    isBusy: Boolean,
    onToggleSelect: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
    onUpdate: ((BatchPublicationItem) -> BatchPublicationItem) -> Unit,
    onOpenAddPhotoUrls: () -> Unit,
    onRemovePhotoUrl: (String) -> Unit,
    onOpenMlBrowser: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_item_card_${index}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = item.isSelected,
                        onCheckedChange = onToggleSelect,
                        enabled = !isBusy
                    )
                    Text(
                        text = "#${index + 1}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = GoogleSansFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        )
                    )
                    BatchStatusPill(item.status)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.mlUrl.isNullOrBlank()) {
                        IconButton(
                            onClick = onOpenMlBrowser,
                            enabled = !isBusy
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = "Abrir en navegador ML",
                                tint = MercadoAmber,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDuplicate,
                        enabled = !isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Duplicar publicación",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        enabled = !isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Quitar publicación",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!item.statusNote.isNullOrBlank()) {
                Text(
                    text = item.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == BatchItemStatus.NEEDS_BROWSER) MercadoAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(item.photoUrls) { url ->
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Foto repuesto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            onClick = { onRemovePhotoUrl(url) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.72f),
                            contentColor = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(20.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar foto",
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenAddPhotoUrls,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (item.photoUrls.isEmpty()) "+ Fotos" else "+ (${item.photoUrls.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = GoogleSansFamily,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = item.title,
                onValueChange = { v -> onUpdate { it.copy(title = v) } },
                label = { Text("Título *") },
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(10.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item.costUsdText,
                    onValueChange = { v -> onUpdate { it.copy(costUsdText = v) } },
                    label = { Text("Costo $") },
                    placeholder = { Text("0") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = item.salePriceUsdText,
                    onValueChange = { v -> onUpdate { it.copy(salePriceUsdText = v) } },
                    label = { Text("Venta $") },
                    placeholder = { Text("0") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = item.stockText,
                    onValueChange = { v -> onUpdate { it.copy(stockText = v.filter(Char::isDigit)) } },
                    label = { Text("Stock") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item.sku,
                    onValueChange = { v -> onUpdate { it.copy(sku = v) } },
                    label = { Text("SKU") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GoogleSansFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = item.vehicleCompatibility,
                    onValueChange = { v -> onUpdate { it.copy(vehicleCompatibility = v) } },
                    label = { Text("Vehículo") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BatchStatusPill(status: BatchItemStatus) {
    val (label, bg, fg) = when (status) {
        BatchItemStatus.PENDING -> Triple(
            "Cola",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        BatchItemStatus.EXTRACTING -> Triple(
            "Leyendo",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        BatchItemStatus.READY -> Triple(
            "Listo",
            ProfitEmeraldContainer,
            OnProfitEmeraldContainer
        )
        BatchItemStatus.NEEDS_BROWSER -> Triple(
            "Revisar",
            MercadoAmberContainer,
            OnMercadoAmberContainer
        )
        BatchItemStatus.FAILED -> Triple(
            "Manual",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(
            0.75.dp,
            if (status == BatchItemStatus.READY) ProfitEmerald.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
