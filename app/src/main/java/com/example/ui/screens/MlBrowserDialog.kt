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
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.OnStudioVioletContainer
import com.example.ui.theme.StudioGeminiBrush
import com.example.ui.theme.StudioVioletContainer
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
                "Pausado • inicia sesión y toca Escanear"
            } else {
                "Pausa si pide sesión"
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
                statusHint = "Sesión detectada • toca Escanear al ver el repuesto"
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
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                    text = "Mercado Libre",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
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

                        Surface(
                            color = if (isScanPaused) MercadoAmberContainer else MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isScanPaused) MercadoAmber.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ),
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
                                    text = if (isScanPaused) "Pausado" else "Escaneo activo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isScanPaused) OnMercadoAmberContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        userControlledPause = true
                                        isScanPaused = !isScanPaused
                                        statusHint = if (isScanPaused) {
                                            "Pausado • toca Escanear al ver el repuesto"
                                        } else {
                                            "Escaneo activo"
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
                                    Text(if (isScanPaused) "Reanudar" else "Pausar")
                                }
                            }
                        }

                        if (loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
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
                                            statusHint = "Sesión detectada • toca Escanear al ver el repuesto"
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
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        statusHint = "Completa la sesión y toca Escanear"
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
                                        statusHint = "Espera que cargue la página"
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("ml_browser_scan_now_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Escanear", maxLines = 1)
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
                            border = BorderStroke(1.dp, StudioGeminiBrush),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = StudioVioletContainer,
                                contentColor = OnStudioVioletContainer
                            ),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("ml_browser_ai_read_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Leer IA", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
