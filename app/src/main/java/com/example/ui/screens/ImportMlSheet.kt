package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.importer.MercadoLibreImporter
import com.example.data.model.ImportedMlProduct
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.viewmodel.MlImportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMlSheet(
    importState: MlImportState,
    activeBatchCount: Int = 0,
    onImportClick: (url: String, warehouseLocation: String) -> Unit,
    onImportBatchUrls: (rawUrls: String, warehouseLocation: String) -> Unit = { _, _ -> },
    onImportCatalogFile: (uri: Uri, warehouseLocation: String) -> Unit = { _, _ -> },
    onOpenBatchComposer: () -> Unit = {},
    onImportScreenshot: (Uri) -> Unit,
    onImportedReady: (ImportedMlProduct, Uri?, warehouseLocation: String) -> Unit,
    onCreateManualWithUrl: (url: String, warehouseLocation: String) -> Unit,
    onBrowserExtracted: (ImportedMlProduct) -> Unit = {},
    onBrowserCaptureBitmapWithAi: (Bitmap) -> Unit = {},
    onResetImportState: () -> Unit = {},
    maskedGeminiKey: String? = null,
    onOpenGeminiKeySetup: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showUrlInputPanel by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var warehouseLocation by remember { mutableStateOf("") }
    var manualBrowserUrl by remember { mutableStateOf<String?>(null) }

    val detectedUrls = remember(urlInput) {
        MercadoLibreImporter.extractAllUrlsStatic(urlInput)
    }

    val screenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportScreenshot(uri)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCatalogFile(uri, warehouseLocation.trim())
        }
    }

    LaunchedEffect(importState) {
        if (importState is MlImportState.Success) {
            onImportedReady(
                importState.result,
                importState.croppedPhotoUri,
                warehouseLocation.trim()
            )
        } else if (importState is MlImportState.Error || importState is MlImportState.Challenge) {
            showUrlInputPanel = true
        }
    }

    val isLoading = importState is MlImportState.Loading
    val isLoadingScreenshot = (importState as? MlImportState.Loading)?.isScreenshot == true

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.warningContainer,
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = ext.onWarningContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column {
                    Text(
                        text = "Enlace Mercado Libre",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Agrega URLs o importa JSON / Excel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Two Primary Choices inside Enlace ML:
            // 1. Agregar URL (1 or multiple)
            // 2. Importar desde JSON o Excel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { if (!isLoading) showUrlInputPanel = true },
                    shape = RoundedCornerShape(16.dp),
                    color = if (showUrlInputPanel) ext.warningContainer else ext.surfaceInput,
                    contentColor = if (showUrlInputPanel) ext.onWarningContainer else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        width = if (showUrlInputPanel) 1.5.dp else 1.dp,
                        color = if (showUrlInputPanel) ext.warning else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .testTag("ml_mode_url_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Agregar URL",
                            tint = ext.warning,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Agregar URL",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "1 o múltiples",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showUrlInputPanel) {
                                    ext.onWarningContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        if (!isLoading) {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .testTag("ml_import_file_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Importar desde archivo JSON o Excel",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "JSON o Excel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ".json, .xlsx, .csv",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Warehouse location option available for both ML URLs and JSON/Excel imports
            OutlinedTextField(
                value = warehouseLocation,
                onValueChange = { warehouseLocation = it },
                label = { Text("Ubicación en el almacén (opcional)") },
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
                    .testTag("ml_warehouse_location_input")
            )

            // Expandable Multi-URL Importer Card
            AnimatedVisibility(visible = showUrlInputPanel) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("URLs Mercado Libre (1 o más)") },
                            placeholder = { Text("https://articulo.mercadolibre.com.ve/MLV-...\nhttps://meli.la/...") },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                                        if (!clipText.isNullOrBlank()) {
                                            urlInput = if (urlInput.isBlank()) {
                                                clipText.trim()
                                            } else {
                                                "${urlInput.trimEnd()}\n${clipText.trim()}"
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("ml_paste_clipboard_button")
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar enlaces")
                                }
                            },
                            singleLine = false,
                            minLines = 3,
                            maxLines = 7,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ml_url_input")
                        )

                        if (detectedUrls.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.warningContainer,
                                border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = if (detectedUrls.size == 1) {
                                        "1 enlace detectado"
                                    } else {
                                        "${detectedUrls.size} enlaces detectados"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ext.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val loc = warehouseLocation.trim()
                                if (detectedUrls.size >= 2) {
                                    onImportBatchUrls(urlInput, loc)
                                } else {
                                    onImportClick(urlInput, loc)
                                }
                            },
                            enabled = urlInput.isNotBlank() && !isLoading,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.warning,
                                contentColor = ext.onWarning
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ml_import_button")
                        ) {
                            if (isLoading && !isLoadingScreenshot) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = ext.onWarning,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Importando...")
                            } else if (detectedUrls.size >= 2) {
                                Text(
                                    text = "Importar ${detectedUrls.size} publicaciones",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            } else {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Importar publicación")
                            }
                        }

                        if (detectedUrls.size == 1) {
                            TextButton(
                                onClick = { onImportBatchUrls(urlInput, warehouseLocation.trim()) },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("ml_open_batch_composer_button")
                            ) {
                                Icon(Icons.Rounded.DynamicFeed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Agregar a lista por lote")
                            }
                        }
                    }
                }
            }

            if (activeBatchCount > 0 && !showUrlInputPanel) {
                OutlinedButton(
                    onClick = onOpenBatchComposer,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.DynamicFeed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Continuar lote pendiente ($activeBatchCount)")
                }
            }

            if (importState is MlImportState.Error) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = importState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        val browserTarget = importState.fallbackUrl
                            ?: urlInput.trim().takeIf { it.contains("mercadolibre", true) || it.contains("meli.la", true) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (browserTarget != null) {
                                Button(
                                    onClick = { manualBrowserUrl = browserTarget },
                                    enabled = !isLoading,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.warning,
                                        contentColor = ext.onWarning
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Navegador", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    screenshotLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isLoading,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Captura", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            if (urlInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        onCreateManualWithUrl(urlInput.trim(), warehouseLocation.trim())
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Manual", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (maskedGeminiKey != null) {
                TextButton(
                    onClick = onOpenGeminiKeySetup,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gemini ($maskedGeminiKey)")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    val activeBrowserUrl = (importState as? MlImportState.Challenge)?.url ?: manualBrowserUrl
    if (activeBrowserUrl != null) {
        MlBrowserDialog(
            initialUrl = activeBrowserUrl,
            onExtracted = { imported ->
                manualBrowserUrl = null
                onBrowserExtracted(imported)
            },
            onCaptureBitmapWithAi = { bmp ->
                manualBrowserUrl = null
                onBrowserCaptureBitmapWithAi(bmp)
            },
            onDismiss = {
                manualBrowserUrl = null
                if (importState is MlImportState.Challenge) {
                    onResetImportState()
                }
            }
        )
    }
}
