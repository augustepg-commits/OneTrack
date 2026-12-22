package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.LiveStoreSlugHelper
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall

@Composable
fun SharePortableCatalogDialog(
    availableCount: Int,
    defaultCatalogTitle: String,
    isBusy: Boolean,
    isCloudOwner: Boolean = false,
    livePortalEnabled: Boolean = false,
    livePortalSlug: String = "",
    livePortalBaseUrl: String = LiveStoreSlugHelper.DEFAULT_HOSTING_BASE_URL,
    isSyncingLive: Boolean = false,
    lastSyncLabel: String? = null,
    newWebOrdersCount: Int = 0,
    shortenedUrl: String = "",
    suggestedShortAlias: String = "",
    isShorteningUrl: Boolean = false,
    onShortenLiveUrl: (longUrl: String, customAlias: String) -> Unit = { _, _ -> },
    onToggleLivePortal: (enabled: Boolean, storeName: String, baseUrl: String) -> Unit = { _, _, _ -> },
    onSyncLiveNow: (storeName: String, baseUrl: String) -> Unit = { _, _ -> },
    onCopyLiveUrl: (url: String) -> Unit = {},
    onShareLiveUrlWhatsApp: (url: String, storeName: String) -> Unit = { _, _ -> },
    onShareLivePortalHtml: (storeName: String) -> Unit = {},
    onOpenWebOrders: () -> Unit = {},
    onShareMiniWeb: (catalogTitle: String) -> Unit,
    onPreviewMiniWeb: (catalogTitle: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    var catalogTitle by remember(defaultCatalogTitle) {
        mutableStateOf(defaultCatalogTitle.ifBlank { "Catálogo de Repuestos" })
    }
    var baseUrlInput by remember(livePortalBaseUrl) {
        mutableStateOf(livePortalBaseUrl.ifBlank { LiveStoreSlugHelper.DEFAULT_HOSTING_BASE_URL })
    }
    var aliasInput by remember(suggestedShortAlias) {
        mutableStateOf(suggestedShortAlias)
    }
    var showAdvancedUrl by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    val cleanTitle = catalogTitle.trim().ifBlank { "Catálogo de Repuestos" }
    val portalUrl = remember(baseUrlInput, livePortalSlug) {
        if (livePortalSlug.isNotBlank()) {
            LiveStoreSlugHelper.buildPortalUrl(baseUrlInput, livePortalSlug)
        } else {
            ""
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
                .padding(16.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Catálogo web",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$availableCount disponibles · Portal en vivo y pedidos",
                                style = OneStockMonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.successContainer,
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Solo muestra foto, título, stock y precio USD (sin costos ni ubicaciones).",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.onSuccessContainer
                        )
                    }
                }

                OutlinedTextField(
                    value = catalogTitle,
                    onValueChange = { catalogTitle = it.take(60) },
                    label = { Text("Nombre público de tu tienda") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = studioOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portable_catalog_title_input")
                )

                if (isCloudOwner) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                        border = BorderStroke(
                            1.dp,
                            if (livePortalEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Portal en vivo (GitHub Pages)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (livePortalEnabled) {
                                            "Activo · Tus cambios en la app se reflejan en segundos"
                                        } else {
                                            "Apagado · Actívalo para publicar y recibir pedidos"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (livePortalEnabled) ext.success else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = livePortalEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleLivePortal(enabled, cleanTitle, baseUrlInput.trim())
                                    },
                                    enabled = !isSyncingLive,
                                    modifier = Modifier.testTag("live_portal_enable_switch")
                                )
                            }

                            if (livePortalEnabled && portalUrl.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = portalUrl,
                                            style = OneStockMonoSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onCopyLiveUrl(portalUrl) },
                                            modifier = Modifier.testTag("copy_live_portal_url_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copiar enlace",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (portalUrl.contains("tu-usuario.github.io")) {
                                    Text(
                                        text = "Al compilar desde GitHub Actions se coloca automáticamente tu subdominio .github.io real.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.warning
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Código de tienda: $livePortalSlug",
                                        style = OneStockMonoSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { onCopyLiveUrl(livePortalSlug) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("copy_live_store_slug_button")
                                    ) {
                                        Text("Copiar código", maxLines = 1)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val linkToShare = shortenedUrl.ifBlank { portalUrl }
                                    Button(
                                        onClick = { onShareLiveUrlWhatsApp(linkToShare, cleanTitle) },
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("share_live_portal_wa_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (shortenedUrl.isNotBlank()) "Compartir corto" else "Compartir enlace",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onSyncLiveNow(cleanTitle, baseUrlInput.trim()) },
                                        enabled = !isSyncingLive,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("sync_live_portal_button")
                                    ) {
                                        if (isSyncingLive) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Sincronizar", maxLines = 1)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val linkToOpen = shortenedUrl.ifBlank { portalUrl }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(linkToOpen))
                                                context.startActivity(intent)
                                            }.onFailure {
                                                Toast.makeText(
                                                    context,
                                                    "No se encontró un navegador para abrir el enlace.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        enabled = linkToOpen.isNotBlank() && !portalUrl.contains("tu-usuario.github.io"),
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("open_live_portal_browser_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Abrir web", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { showQrDialog = true },
                                        enabled = linkToOpen.isNotBlank() && !portalUrl.contains("tu-usuario.github.io"),
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("show_live_portal_qr_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Ver QR", maxLines = 1)
                                    }
                                }

                                // Real URL Shortener with custom alias (is.gd + TinyURL fallback)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Acortador de enlace",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = aliasInput,
                                                onValueChange = { aliasInput = it.take(30) },
                                                label = { Text("Nombre corto (alias)") },
                                                placeholder = { Text("onetrack_mi_tienda") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = studioOutlinedFieldColors(),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("live_portal_alias_input")
                                            )
                                            Button(
                                                onClick = { onShortenLiveUrl(portalUrl, aliasInput) },
                                                enabled = !isShorteningUrl && !portalUrl.contains("tu-usuario.github.io"),
                                                shape = RoundedCornerShape(999.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("shorten_live_portal_url_button")
                                            ) {
                                                if (isShorteningUrl) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Text("Acortar", maxLines = 1)
                                                }
                                            }
                                        }
                                        if (shortenedUrl.isNotBlank()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = shortenedUrl,
                                                    style = OneStockMonoSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.success,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = { onCopyLiveUrl(shortenedUrl) },
                                                    modifier = Modifier.testTag("copy_short_url_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copiar enlace corto",
                                                        tint = ext.success,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Genera un enlace corto real (is.gd/onetrack_... o TinyURL). Para usar un dominio propio como OneTrack.com debes comprarlo y vincularlo en GitHub Pages.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onShareLivePortalHtml(cleanTitle) },
                                    enabled = !isBusy && !isSyncingLive,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("share_live_portal_html_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Enviar portal HTML en vivo", maxLines = 1)
                                }

                                if (lastSyncLabel != null) {
                                    Text(
                                        text = lastSyncLabel,
                                        style = OneStockMonoSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenWebOrders()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("open_web_orders_from_portal_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ShoppingBag,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (newWebOrdersCount > 0) {
                                            "Ver pedidos web ($newWebOrdersCount nuevos)"
                                        } else {
                                            "Ver pedidos web"
                                        },
                                        maxLines = 1
                                    )
                                }

                                TextButton(
                                    onClick = { showAdvancedUrl = !showAdvancedUrl },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (showAdvancedUrl) "Ocultar URL del dominio" else "Cambiar URL del dominio")
                                }
                                if (showAdvancedUrl) {
                                    OutlinedTextField(
                                        value = baseUrlInput,
                                        onValueChange = { baseUrlInput = it.take(180) },
                                        label = { Text("URL base del portal") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = studioOutlinedFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("live_portal_base_url_input")
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.surfaceInput),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Copia offline (HTML sin conexión)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onShareMiniWeb(cleanTitle) },
                                enabled = !isBusy && availableCount > 0,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("share_mini_web_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Enviar", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { onPreviewMiniWeb(cleanTitle) },
                                enabled = !isBusy && availableCount > 0,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("preview_mini_web_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog && portalUrl.isNotBlank()) {
        StoreQrCodeDialog(
            storeName = cleanTitle,
            url = shortenedUrl.ifBlank { portalUrl },
            onCopyUrl = onCopyLiveUrl,
            onDismiss = { showQrDialog = false }
        )
    }
}

