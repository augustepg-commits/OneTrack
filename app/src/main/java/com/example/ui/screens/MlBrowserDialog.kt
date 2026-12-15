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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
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
    var isScanPaused by remember {
        mutableStateOf(MlWebViewExtractor.isAuthOrChallengeUrl(initialUrl))
    }
    var userControlledPause by remember { mutableStateOf(false) }
    var lastPageFinishedAt by remember { mutableLongStateOf(0L) }
    var statusHint by remember {
        mutableStateOf(
            if (MlWebViewExtractor.isAuthOrChallengeUrl(initialUrl)) {
                "Inicio de sesión detectado: escaneo en pausa. Al ver la publicación, pulsa \"Escanear ahora\"."
            } else {
                "Si pide sesión o verificación, pausa el escaneo arriba y pulsa \"Escanear ahora\" al ver el repuesto."
            }
        )
    }

    LaunchedEffect(webViewRef, isScanPaused) {
        val view = webViewRef ?: return@LaunchedEffect
        if (isScanPaused) return@LaunchedEffect

        var stableReadyCount = 0
        while (!hasCompleted && !isScanPaused) {
            delay(950L)
            if (isScanPaused || hasCompleted) break

            val finishedAt = lastPageFinishedAt
            if (finishedAt == 0L || (System.currentTimeMillis() - finishedAt) < 2200L) {
                stableReadyCount = 0
                continue
            }

            val currentUrl = view.url ?: initialUrl
            val extracted = MlWebViewExtractor.evaluateExtraction(view, currentUrl)

            if (!userControlledPause &&
                (extracted.challengeDetected || MlWebViewExtractor.isAuthOrChallengeUrl(extracted.url))
            ) {
                isScanPaused = true
                statusHint = "Verificación / sesión detectada: escaneo pausado. Inicia sesión y pulsa \"Escanear ahora\" al ver el producto."
                break
            }

            if (extracted.ready) {
                stableReadyCount++
                if (stableReadyCount >= 2 && !hasCompleted && !isScanPaused) {
                    runCatching { CookieManager.getInstance().flush() }
                    hasCompleted = true
                    onExtracted(extracted.toImportedMlProduct())
                }
            } else {
                stableReadyCount = 0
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
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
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

                        // Auto-scan pause/resume banner
                        Surface(
                            color = if (isScanPaused) MercadoAmberContainer.copy(alpha = 0.7f) else CobaltContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isScanPaused) {
                                        "Escaneo en pausa"
                                    } else {
                                        "Escaneo automático activo"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isScanPaused) OnMercadoAmberContainer else CobaltPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        userControlledPause = true
                                        isScanPaused = !isScanPaused
                                        statusHint = if (isScanPaused) {
                                            "Escaneo pausado. Inicia sesión tranquilo y pulsa \"Escanear ahora\" cuando veas el repuesto."
                                        } else {
                                            "Escaneo automático reanudado; esperando publicación estable..."
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("ml_browser_toggle_scan_button")
                                ) {
                                    Icon(
                                        imageVector = if (isScanPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isScanPaused) "Reanudar" else "Pausar escaneo")
                                }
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
                                        runCatching { CookieManager.getInstance().flush() }
                                        lastPageFinishedAt = System.currentTimeMillis()
                                        if (!userControlledPause && MlWebViewExtractor.isAuthOrChallengeUrl(url)) {
                                            isScanPaused = true
                                            statusHint = "Inicio de sesión / código detectado: escaneo pausado. Pulsa \"Escanear ahora\" al abrir el repuesto."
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
                        Button(
                            onClick = {
                                val view = webViewRef ?: return@Button
                                if (hasCompleted) return@Button
                                scope.launch {
                                    runCatching { CookieManager.getInstance().flush() }
                                    val currentUrl = view.url ?: initialUrl
                                    val extracted = MlWebViewExtractor.evaluateExtraction(view, currentUrl)
                                    if (MlWebViewExtractor.isAuthOrChallengeUrl(extracted.url) || extracted.challengeDetected) {
                                        isScanPaused = true
                                        statusHint = "Aún estás en la pantalla de verificación/sesión. Termina de entrar al producto y luego pulsa \"Escanear ahora\"."
                                        return@launch
                                    }
                                    if (extracted.title.isNotBlank()) {
                                        hasCompleted = true
                                        onExtracted(extracted.toImportedMlProduct())
                                    } else if (view.width > 40 && view.height > 40) {
                                        val bmp = Bitmap.createBitmap(
                                            view.width,
                                            view.height,
                                            Bitmap.Config.ARGB_8888
                                        )
                                        view.draw(Canvas(bmp))
                                        hasCompleted = true
                                        onCaptureBitmapWithAi(bmp)
                                    } else {
                                        statusHint = "Espera a que cargue la página del repuesto e intenta nuevamente."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(50.dp)
                                .testTag("ml_browser_scan_now_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Escanear ahora", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val view = webViewRef ?: return@OutlinedButton
                                if (view.width > 40 && view.height > 40 && !hasCompleted) {
                                    runCatching { CookieManager.getInstance().flush() }
                                    val bmp = Bitmap.createBitmap(
                                        view.width,
                                        view.height,
                                        Bitmap.Config.ARGB_8888
                                    )
                                    view.draw(Canvas(bmp))
                                    hasCompleted = true
                                    onCaptureBitmapWithAi(bmp)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(50.dp)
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
