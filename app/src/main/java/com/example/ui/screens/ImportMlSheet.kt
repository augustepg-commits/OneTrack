package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Screenshot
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
import com.example.ui.theme.GoogleSansFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.OnStudioVioletContainer
import com.example.ui.theme.StudioGeminiBrush
import com.example.ui.theme.StudioInputSurface
import com.example.ui.theme.StudioOnAmber
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioVioletContainer
import com.example.ui.viewmodel.MlImportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMlSheet(
    importState: MlImportState,
    activeBatchCount: Int = 0,
    onImportClick: (String) -> Unit,
    onImportBatchUrls: (String) -> Unit = {},
    onOpenBatchComposer: () -> Unit = {},
    onImportScreenshot: (Uri) -> Unit,
    onImportedReady: (ImportedMlProduct, Uri?) -> Unit,
    onCreateManualWithUrl: (String) -> Unit,
    onBrowserExtracted: (ImportedMlProduct) -> Unit = {},
    onBrowserCaptureBitmapWithAi: (Bitmap) -> Unit = {},
    onResetImportState: () -> Unit = {},
    maskedGeminiKey: String? = null,
    onOpenGeminiKeySetup: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlInput by remember { mutableStateOf("") }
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

    LaunchedEffect(importState) {
        if (importState is MlImportState.Success) {
            onImportedReady(importState.result, importState.croppedPhotoUri)
        }
    }

    val isLoading = importState is MlImportState.Loading
    val isLoadingScreenshot = (importState as? MlImportState.Loading)?.isScreenshot == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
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
                    color = MercadoAmberContainer,
                    border = BorderStroke(1.dp, MercadoAmber.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = OnMercadoAmberContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column {
                    Text(
                        text = "Importar ML",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "1 o varios enlaces sin límite",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Card 1: URL Import
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StudioInputSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("URLs Mercado Libre") },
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
                            color = MercadoAmberContainer,
                            border = BorderStroke(1.dp, MercadoAmber.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${detectedUrls.size} enlace(s) detectado(s)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = OnMercadoAmberContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (detectedUrls.size >= 2) {
                                onImportBatchUrls(urlInput)
                            } else {
                                onImportClick(urlInput)
                            }
                        },
                        enabled = urlInput.isNotBlank() && !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MercadoAmber,
                            contentColor = StudioOnAmber
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ml_import_button")
                    ) {
                        if (isLoading && !isLoadingScreenshot) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = StudioOnAmber,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importando...")
                        } else if (detectedUrls.size >= 2) {
                            Text(
                                text = "Importar ${detectedUrls.size} al lote",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        } else {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar")
                        }
                    }
                }
            }

            // Card Grid: Screenshot AI & Batch Composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        if (!isLoading) {
                            screenshotLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = StudioVioletContainer,
                    contentColor = OnStudioVioletContainer,
                    border = BorderStroke(1.dp, StudioGeminiBrush),
                    modifier = Modifier
                        .weight(1f)
                        .height(86.dp)
                        .testTag("ml_import_screenshot_button")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (isLoadingScreenshot) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = StudioViolet,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Screenshot, contentDescription = null, tint = StudioViolet, modifier = Modifier.size(22.dp))
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StudioViolet, modifier = Modifier.size(15.dp))
                            }
                        }
                        Column {
                            Text(
                                text = if (isLoadingScreenshot) "Leyendo..." else "Captura IA",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Foto pantalla",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnStudioVioletContainer.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        if (!isLoading) {
                            if (detectedUrls.isNotEmpty()) {
                                onImportBatchUrls(urlInput)
                            } else {
                                onOpenBatchComposer()
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(86.dp)
                        .testTag("ml_open_batch_composer_button")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DynamicFeed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = when {
                                    detectedUrls.size == 1 -> "Agregar al lote"
                                    activeBatchCount > 0 -> "Lote ($activeBatchCount)"
                                    else -> "Modo lote"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = GoogleSansFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Sin límite",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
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
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MercadoAmber,
                                        contentColor = StudioOnAmber
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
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
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Captura", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            if (urlInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onCreateManualWithUrl(urlInput.trim()) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(42.dp)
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

            TextButton(
                onClick = onOpenGeminiKeySetup,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(maskedGeminiKey?.let { "Gemini ($it)" } ?: "Clave Gemini")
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
