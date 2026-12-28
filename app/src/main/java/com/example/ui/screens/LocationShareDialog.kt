package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.location.GpsFix
import com.example.data.location.GpsLocationHelper
import com.example.data.location.LocationDisabledException
import com.example.data.location.LocationPermissionException
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.LocalOneStockColors
import kotlinx.coroutines.launch

private enum class LocationTab { SAVED_LINK, CURRENT_GPS }

@Composable
fun LocationShareDialog(
    companyName: String,
    initialSavedUrl: String,
    initialSavedLabel: String,
    onSaveLocation: (url: String, label: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalOneStockColors.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(LocationTab.SAVED_LINK) }

    // Option 1: Saved Google Maps link state
    var savedUrlInput by remember(initialSavedUrl) { mutableStateOf(initialSavedUrl) }
    var savedLabelInput by remember(initialSavedLabel) { mutableStateOf(initialSavedLabel) }
    var savedLinkError by remember { mutableStateOf<String?>(null) }
    var isSavingLink by remember { mutableStateOf(false) }

    val hasPersistedLink = initialSavedUrl.isNotBlank()
    val validEnteredUrl = remember(savedUrlInput) {
        GpsLocationHelper.normalizeAndValidateMapsUrl(savedUrlInput)
    }

    // Option 2: Live current GPS location state
    var hasPermission by remember { mutableStateOf(GpsLocationHelper.hasAnyLocationPermission(context)) }
    var isLocationEnabled by remember { mutableStateOf(GpsLocationHelper.isLocationEnabled(context)) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var gpsDisabledError by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var currentFix by remember { mutableStateOf<GpsFix?>(null) }
    var currentShareNote by remember { mutableStateOf("") }

    fun startGpsFetch() {
        hasPermission = GpsLocationHelper.hasAnyLocationPermission(context)
        isLocationEnabled = GpsLocationHelper.isLocationEnabled(context)
        if (!hasPermission) return
        if (!isLocationEnabled) {
            gpsDisabledError = true
            gpsError = "La ubicación (GPS) del teléfono está desactivada."
            return
        }
        isFetchingGps = true
        gpsError = null
        gpsDisabledError = false
        permissionDenied = false
        scope.launch {
            val result = GpsLocationHelper.fetchCurrentLocation(context)
            isFetchingGps = false
            result.onSuccess { fix ->
                currentFix = fix
                gpsError = null
                gpsDisabledError = false
            }.onFailure { err ->
                when (err) {
                    is LocationDisabledException -> {
                        isLocationEnabled = false
                        gpsDisabledError = true
                        gpsError = err.message
                    }
                    is LocationPermissionException -> {
                        hasPermission = false
                        permissionDenied = true
                        gpsError = err.message
                    }
                    else -> {
                        gpsError = err.message ?: "No se pudo obtener tu ubicación actual."
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasPermission = granted
        if (granted) {
            permissionDenied = false
            startGpsFetch()
        } else {
            permissionDenied = true
            gpsError = "Permiso denegado. Permite el acceso a ubicación para usar tu GPS actual."
        }
    }

    fun requestOrFetchGps() {
        if (GpsLocationHelper.hasAnyLocationPermission(context)) {
            startGpsFetch()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    fun saveUrlAndLabel(rawUrl: String, rawLabel: String, onSuccess: (() -> Unit)? = null) {
        val cleanedRaw = rawUrl.trim()
        val normalized = if (cleanedRaw.isEmpty()) {
            ""
        } else {
            GpsLocationHelper.normalizeAndValidateMapsUrl(cleanedRaw) ?: run {
                savedLinkError = "Ingresa un enlace válido de Google Maps (https://...)."
                return
            }
        }
        val cleanLabel = rawLabel.trim().take(80)
        savedLinkError = null
        isSavingLink = true
        onSaveLocation(normalized, cleanLabel) { res ->
            isSavingLink = false
            res.onSuccess {
                savedUrlInput = normalized
                savedLabelInput = cleanLabel
                val msg = if (normalized.isEmpty()) {
                    "Enlace eliminado."
                } else {
                    "Enlace de ubicación guardado."
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                onSuccess?.invoke()
            }.onFailure { err ->
                savedLinkError = err.localizedMessage ?: "No se pudo guardar la ubicación."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ext.topBarSurface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .testTag("location_share_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Compartir ubicación",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Enlace guardado o tu GPS actual",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("location_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2-option segmented switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .background(ext.surfaceInput, RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LocationOptionTab(
                        label = "Enlace guardado",
                        icon = Icons.Outlined.BookmarkBorder,
                        isSelected = activeTab == LocationTab.SAVED_LINK,
                        onClick = { activeTab = LocationTab.SAVED_LINK },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_tab_saved")
                    )
                    LocationOptionTab(
                        label = "Ubicación actual",
                        icon = Icons.Outlined.MyLocation,
                        isSelected = activeTab == LocationTab.CURRENT_GPS,
                        onClick = {
                            activeTab = LocationTab.CURRENT_GPS
                            hasPermission = GpsLocationHelper.hasAnyLocationPermission(context)
                            isLocationEnabled = GpsLocationHelper.isLocationEnabled(context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_tab_current")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "location_tab_content"
                    ) { tab ->
                        when (tab) {
                            LocationTab.SAVED_LINK -> SavedMapsLinkSection(
                                companyName = companyName,
                                hasPersistedLink = hasPersistedLink,
                                savedUrlInput = savedUrlInput,
                                savedLabelInput = savedLabelInput,
                                validEnteredUrl = validEnteredUrl,
                                errorText = savedLinkError,
                                isSaving = isSavingLink,
                                onLabelChange = {
                                    if (it.length <= 80) savedLabelInput = it
                                },
                                onUrlChange = {
                                    if (it.length <= 500) {
                                        savedUrlInput = it
                                        savedLinkError = null
                                    }
                                },
                                onPasteClick = {
                                    val pasted = GpsLocationHelper.readClipboardText(context)
                                    if (!pasted.isNullOrBlank()) {
                                        savedUrlInput = pasted.take(500)
                                        savedLinkError = null
                                    } else {
                                        Toast.makeText(context, "El portapapeles está vacío.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onClearUrl = {
                                    savedUrlInput = ""
                                    savedLinkError = null
                                },
                                onSaveClick = {
                                    saveUrlAndLabel(savedUrlInput, savedLabelInput)
                                },
                                onShareClick = {
                                    val url = validEnteredUrl ?: return@SavedMapsLinkSection
                                    val heading = savedLabelInput.trim().ifBlank {
                                        companyName.trim().ifBlank { "Nuestra ubicación" }
                                    }
                                    GpsLocationHelper.shareMapsLink(
                                        context = context,
                                        heading = heading,
                                        mapsUrl = url
                                    )
                                },
                                onCopyClick = {
                                    val url = validEnteredUrl ?: return@SavedMapsLinkSection
                                    GpsLocationHelper.copyToClipboard(
                                        context = context,
                                        label = "Ubicación Google Maps",
                                        text = url
                                    )
                                },
                                onOpenClick = {
                                    val url = validEnteredUrl ?: return@SavedMapsLinkSection
                                    GpsLocationHelper.openMapsUrl(context, url)
                                }
                            )

                            LocationTab.CURRENT_GPS -> CurrentGpsLocationSection(
                                companyName = companyName,
                                hasPermission = hasPermission,
                                isLocationEnabled = isLocationEnabled,
                                isFetching = isFetchingGps,
                                isSavingAsDefault = isSavingLink,
                                permissionDenied = permissionDenied,
                                gpsDisabledError = gpsDisabledError,
                                errorText = gpsError,
                                currentFix = currentFix,
                                shareNote = currentShareNote,
                                onShareNoteChange = { if (it.length <= 160) currentShareNote = it },
                                onFetchClick = { requestOrFetchGps() },
                                onOpenLocationSettings = { GpsLocationHelper.openLocationSettings(context) },
                                onShareClick = { fix ->
                                    val heading = companyName.trim().ifBlank { "Mi ubicación actual" }
                                    GpsLocationHelper.shareMapsLink(
                                        context = context,
                                        heading = heading,
                                        mapsUrl = fix.mapsUrl,
                                        note = currentShareNote
                                    )
                                },
                                onCopyClick = { fix ->
                                    GpsLocationHelper.copyToClipboard(
                                        context = context,
                                        label = "Ubicación GPS actual",
                                        text = fix.mapsUrl,
                                        toastMessage = "Enlace GPS copiado."
                                    )
                                },
                                onOpenClick = { fix ->
                                    GpsLocationHelper.openMapsUrl(context, fix.mapsUrl)
                                },
                                onSaveAsDefaultClick = { fix ->
                                    val targetLabel = savedLabelInput.trim().ifBlank { "Ubicación guardada" }
                                    saveUrlAndLabel(fix.mapsUrl, targetLabel) {
                                        activeTab = LocationTab.SAVED_LINK
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationOptionTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedMapsLinkSection(
    companyName: String,
    hasPersistedLink: Boolean,
    savedUrlInput: String,
    savedLabelInput: String,
    validEnteredUrl: String?,
    errorText: String?,
    isSaving: Boolean,
    onLabelChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onClearUrl: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyClick: () -> Unit,
    onOpenClick: () -> Unit
) {
    val ext = LocalOneStockColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Status banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (hasPersistedLink) ext.successContainer else ext.surfaceInput,
            border = BorderStroke(
                1.dp,
                if (hasPersistedLink) ext.success.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasPersistedLink) Icons.Rounded.CheckCircle else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = if (hasPersistedLink) ext.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (hasPersistedLink) {
                        "Tienes un enlace de Google Maps guardado listo para compartir."
                    } else {
                        "Pega tu enlace fijo de Google Maps para compartirlo rápido con clientes."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasPersistedLink) ext.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = savedLabelInput,
            onValueChange = onLabelChange,
            label = { Text("Referencia (opcional)") },
            placeholder = { Text(companyName.ifBlank { "Ej. Tienda principal / Entrega" }) },
            singleLine = true,
            colors = studioOutlinedFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_label_input")
        )

        OutlinedTextField(
            value = savedUrlInput,
            onValueChange = onUrlChange,
            label = { Text("Enlace de Google Maps") },
            placeholder = { Text("https://maps.app.goo.gl/...") },
            isError = errorText != null,
            supportingText = if (errorText != null) {
                { Text(errorText) }
            } else {
                { Text("Acepta enlaces de Google Maps o cualquier link https://") }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            maxLines = 3,
            trailingIcon = {
                if (savedUrlInput.isNotEmpty()) {
                    IconButton(onClick = onClearUrl) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpiar enlace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    IconButton(
                        onClick = onPasteClick,
                        modifier = Modifier.testTag("location_paste_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = "Pegar enlace",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            colors = studioOutlinedFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_maps_url_input")
        )

        Button(
            onClick = onSaveClick,
            enabled = !isSaving,
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("location_save_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = if (savedUrlInput.isBlank() && hasPersistedLink) {
                    "Eliminar enlace guardado"
                } else {
                    "Guardar enlace"
                }
            )
        }

        if (validEnteredUrl != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Button(
                onClick = onShareClick,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.success,
                    contentColor = ext.onSuccess
                ),
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("location_share_saved_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Compartir enlace guardado")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyClick,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("location_copy_saved_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Copiar", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenClick,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("location_open_saved_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Abrir Maps", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CurrentGpsLocationSection(
    companyName: String,
    hasPermission: Boolean,
    isLocationEnabled: Boolean,
    isFetching: Boolean,
    isSavingAsDefault: Boolean,
    permissionDenied: Boolean,
    gpsDisabledError: Boolean,
    errorText: String?,
    currentFix: GpsFix?,
    shareNote: String,
    onShareNoteChange: (String) -> Unit,
    onFetchClick: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onShareClick: (GpsFix) -> Unit,
    onCopyClick: (GpsFix) -> Unit,
    onOpenClick: (GpsFix) -> Unit,
    onSaveAsDefaultClick: (GpsFix) -> Unit
) {
    val ext = LocalOneStockColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Error / status banner
        if (errorText != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (gpsDisabledError || permissionDenied) ext.warningContainer else MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(
                    1.dp,
                    if (gpsDisabledError || permissionDenied) ext.warning.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (gpsDisabledError) Icons.Outlined.LocationOff else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (gpsDisabledError || permissionDenied) ext.onWarningContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (gpsDisabledError || permissionDenied) ext.onWarningContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (gpsDisabledError) {
                        OutlinedButton(
                            onClick = onOpenLocationSettings,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("location_open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Activar ubicación")
                        }
                    }
                }
            }
        } else if (currentFix == null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.surfaceInput,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GpsFixed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (!hasPermission) {
                            "Obtén tu ubicación GPS actual al momento para enviarla por WhatsApp u otra app."
                        } else if (!isLocationEnabled) {
                            "Activa la ubicación de tu teléfono para obtener tus coordenadas actuales."
                        } else {
                            "Presiona el botón para obtener tu ubicación GPS en tiempo real."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Fetch / refresh GPS button
        Button(
            onClick = onFetchClick,
            enabled = !isFetching,
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("location_fetch_gps_button")
        ) {
            if (isFetching) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = if (currentFix == null) Icons.Outlined.MyLocation else Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = when {
                    isFetching -> "Obteniendo ubicación GPS..."
                    currentFix == null -> "Obtener mi ubicación actual"
                    else -> "Actualizar ubicación GPS"
                }
            )
        }

        // Live fix preview + actions
        if (currentFix != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_gps_result_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ext.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Ubicación lista",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val meta = listOfNotNull(currentFix.providerLabel, currentFix.accuracyLabel).joinToString(" · ")
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.successContainer
                        ) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = currentFix.formattedCoords,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = currentFix.mapsUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedTextField(
                value = shareNote,
                onValueChange = onShareNoteChange,
                label = { Text("Nota opcional al compartir") },
                placeholder = { Text(companyName.ifBlank { "Ej. Estoy en la entrada principal" }) },
                singleLine = true,
                colors = studioOutlinedFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_gps_note_input")
            )

            Button(
                onClick = { onShareClick(currentFix) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.success,
                    contentColor = ext.onSuccess
                ),
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("location_share_gps_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Compartir ubicación actual")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopyClick(currentFix) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("location_copy_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Copiar", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onOpenClick(currentFix) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("location_open_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Abrir Maps", maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = { onSaveAsDefaultClick(currentFix) },
                enabled = !isSavingAsDefault,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("location_save_gps_as_default_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Save,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Guardar como enlace principal")
            }
        }
    }
}
