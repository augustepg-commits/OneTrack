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
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ImportedMlProduct
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.SlateBorder
import com.example.ui.viewmodel.MlImportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMlSheet(
    importState: MlImportState,
    onImportClick: (String) -> Unit,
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
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MercadoAmberContainer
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
                        text = "Importar desde Mercado Libre",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Soporta enlaces meli.la, articulo.mercadolibre.com.ve o captura",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("URL de Mercado Libre (meli.la o MLV)") },
                placeholder = { Text("https://meli.la/... o https://articulo.mercadolibre.com.ve/MLV-...") },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                            if (!clipText.isNullOrBlank()) {
                                urlInput = clipText.trim()
                            }
                        },
                        modifier = Modifier.testTag("ml_paste_clipboard_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar enlace")
                    }
                },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ml_url_input")
            )

            Button(
                onClick = { onImportClick(urlInput) },
                enabled = urlInput.isNotBlank() && !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MercadoAmber,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ml_import_button")
            ) {
                if (isLoading && !isLoadingScreenshot) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Extrayendo datos de MLV...")
                } else {
                    Text("Importar desde enlace")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = SlateBorder)
                Text(
                    text = "o usa una captura",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = SlateBorder)
            }

            OutlinedButton(
                onClick = {
                    screenshotLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, CobaltPrimary.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CobaltContainer.copy(alpha = 0.35f),
                    contentColor = CobaltPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("ml_import_screenshot_button")
            ) {
                if (isLoadingScreenshot) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = CobaltPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Extrayendo título, precio y foto con IA...")
                } else {
                    Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Importar desde captura de pantalla (IA)")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (importState is MlImportState.Error) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = importState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        val browserTarget = importState.fallbackUrl
                            ?: urlInput.trim().takeIf { it.contains("mercadolibre", true) || it.contains("meli.la", true) }
                        if (browserTarget != null) {
                            Button(
                                onClick = { manualBrowserUrl = browserTarget },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MercadoAmber,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir enlace en navegador interno")
                            }
                        }
                        Button(
                            onClick = {
                                screenshotLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CobaltPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Usar captura de pantalla (IA)")
                        }
                        if (urlInput.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onCreateManualWithUrl(urlInput.trim()) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Continuar con datos del enlace")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenGeminiKeySetup,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (maskedGeminiKey != null) "Cambiar clave Gemini ($maskedGeminiKey)"
                                else "Usar clave Gemini de tu cuenta"
                            )
                        }
                    }
                }
            }

            androidx.compose.material3.TextButton(
                onClick = onOpenGeminiKeySetup,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (maskedGeminiKey != null) "IA usando tu clave ($maskedGeminiKey)"
                    else "Vincular clave Gemini de tu cuenta Google"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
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

