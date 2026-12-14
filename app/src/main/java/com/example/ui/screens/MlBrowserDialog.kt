package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.importer.MlWebViewExtractor
import com.example.data.model.ImportedMlProduct
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.SlateBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MlBrowserDialog(
    initialUrl: String,
    onExtracted: (ImportedMlProduct) -> Unit,
    onCaptureBitmapWithAi: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var hasCompleted by remember { mutableStateOf(false) }
    var statusHint by remember {
        mutableStateOf("Si pide verificación o cuenta, complétala aquí. Al abrirse el repuesto se importará solo.")
    }

    LaunchedEffect(webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        while (!hasCompleted) {
            delay(1000L)
            val extracted = MlWebViewExtractor.evaluateExtraction(view, initialUrl)
            if (extracted.ready && !hasCompleted) {
                hasCompleted = true
                onExtracted(extracted.toImportedMlProduct())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.loadUrl("about:blank")
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Navegador Mercado Libre",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                modifier = Modifier.testTag("ml_browser_reload_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Recargar página")
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("ml_browser_close_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cerrar navegador")
                            }
                        }
                        if (loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = CobaltPrimary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                MlWebViewExtractor.configureWebView(this)
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean = MlWebViewExtractor.handleCustomSchemeOverride(view, request)

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (view != null && !hasCompleted) {
                                            scope.launch {
                                                val extracted = MlWebViewExtractor.evaluateExtraction(
                                                    view,
                                                    url ?: initialUrl
                                                )
                                                if (extracted.ready && !hasCompleted) {
                                                    hasCompleted = true
                                                    onExtracted(extracted.toImportedMlProduct())
                                                }
                                            }
                                        }
                                    }
                                }
                                webViewRef = this
                                loadUrl(initialUrl)
                            }
                        }
                    )
                }

                Surface(
                    color = Color.White,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val view = webViewRef ?: return@OutlinedButton
                                scope.launch {
                                    val extracted = MlWebViewExtractor.evaluateExtraction(view, initialUrl)
                                    if (extracted.ready && !hasCompleted) {
                                        hasCompleted = true
                                        onExtracted(extracted.toImportedMlProduct())
                                    } else {
                                        statusHint = "Publicación aún no visible. Si ya la ves en pantalla, toca \"Leer con IA\"."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ml_browser_extract_button")
                        ) {
                            Icon(Icons.Rounded.DownloadDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Extraer datos", maxLines = 1)
                        }

                        Button(
                            onClick = {
                                val view = webViewRef ?: return@Button
                                if (view.width > 40 && view.height > 40 && !hasCompleted) {
                                    val bmp = Bitmap.createBitmap(
                                        view.width,
                                        view.height,
                                        Bitmap.Config.ARGB_8888
                                    )
                                    val canvas = Canvas(bmp)
                                    view.draw(canvas)
                                    hasCompleted = true
                                    onCaptureBitmapWithAi(bmp)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ml_browser_ai_read_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Leer con IA", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
