package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BusinessProfile
import com.example.data.share.ShipmentReceiptGenerator
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoMedium
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun BusinessProfileDialog(
    profile: BusinessProfile,
    onSave: (BusinessProfile, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalOneStockColors.current

    var companyName by remember(profile) { mutableStateOf(profile.companyName) }
    var taxId by remember(profile) { mutableStateOf(profile.taxId) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var socialHandle by remember(profile) { mutableStateOf(profile.socialHandle) }
    var city by remember(profile) { mutableStateOf(profile.city) }
    var defaultQuotationNote by remember(profile) { mutableStateOf(profile.defaultQuotationNote) }
    var defaultDeliveryNote by remember(profile) { mutableStateOf(profile.defaultDeliveryNote) }
    var pagoMovilInfo by remember(profile) { mutableStateOf(profile.pagoMovilInfo) }
    var bankAccountInfo by remember(profile) { mutableStateOf(profile.bankAccountInfo) }
    var binanceInfo by remember(profile) { mutableStateOf(profile.binanceInfo) }
    var mlCommissionText by remember(profile) {
        val v = profile.mlCommissionPercent
        val formatted = if (abs(v - v.roundToLong()) < 0.005) {
            v.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", v)
        }
        mutableStateOf(formatted)
    }
    var logoBase64 by remember(profile) { mutableStateOf(profile.logoBase64) }
    var isProcessingLogo by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Empresa", "Pagos", "Notas y ML")

    val customLogoBitmap = remember(logoBase64) {
        val raw = logoBase64?.trim()
        if (raw.isNullOrEmpty()) null
        else runCatching {
            val bytes = Base64.decode(raw, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isProcessingLogo = true
        scope.launch {
            val encoded = ShipmentReceiptGenerator.compressImageUriToBase64(
                context = context,
                uri = uri,
                maxSide = 512,
                maxBase64Chars = 180_000
            )
            isProcessingLogo = false
            if (encoded != null) {
                logoBase64 = encoded
            } else {
                Toast.makeText(context, "No se pudo procesar la imagen del logo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Business,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Datos de la empresa",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Se usan en cotizaciones, notas, recibos y ventas por ML",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("business_profile_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar datos de la empresa"
                        )
                    }
                }
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = ext.topBarSurface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            modifier = Modifier.testTag("business_profile_tab_$index")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (selectedTab == 0) {
                    // Logo section
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Logo del negocio",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.mediaSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.size(width = 88.dp, height = 64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isProcessingLogo) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else if (customLogoBitmap != null) {
                                            Image(
                                                bitmap = customLogoBitmap,
                                                contentDescription = "Logo personalizado",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .padding(4.dp)
                                            )
                                        } else {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Business,
                                                    contentDescription = "Sin logo configurado",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Text(
                                                    text = "Sin logo",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !isProcessingLogo && !isSaving,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("business_profile_pick_logo_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cambiar logo")
                                    }
                                    if (!logoBase64.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = { logoBase64 = null },
                                            enabled = !isSaving,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("business_profile_reset_logo_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Quitar logo")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Identity fields
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Información comercial",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = companyName,
                                onValueChange = { companyName = it; errorMessage = null },
                                label = { Text("Nombre de la empresa") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = taxId,
                                    onValueChange = { taxId = it },
                                    label = { Text("Cédula / RIF") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("business_profile_tax_input")
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("Ciudad") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("business_profile_city_input")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Teléfono") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("business_profile_phone_input")
                                )
                                OutlinedTextField(
                                    value = socialHandle,
                                    onValueChange = { socialHandle = it },
                                    label = { Text("Instagram / Web") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("business_profile_social_input")
                                )
                            }
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Correo electrónico") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_email_input")
                            )
                        }
                    }
                    }

                    if (selectedTab == 2) {
                    // Defaults & ML commission
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Notas y comisión",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = mlCommissionText,
                                onValueChange = { raw ->
                                    val clean = raw.replace(',', '.')
                                    if (clean.isEmpty() || clean.matches(Regex("^\\d{0,3}(\\.\\d{0,2})?$"))) {
                                        mlCommissionText = raw
                                        errorMessage = null
                                    }
                                },
                                label = { Text("Comisión Mercado Libre por defecto (%)") },
                                supportingText = { Text("Se aplica al registrar ventas por ML (puedes cambiarla en cada venta)") },
                                singleLine = true,
                                textStyle = OneStockMonoMedium,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_ml_commission_input")
                            )
                            OutlinedTextField(
                                value = defaultQuotationNote,
                                onValueChange = { defaultQuotationNote = it },
                                label = { Text("Nota predeterminada en cotizaciones") },
                                minLines = 2,
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_quote_note_input")
                            )
                            OutlinedTextField(
                                value = defaultDeliveryNote,
                                onValueChange = { defaultDeliveryNote = it },
                                label = { Text("Nota predeterminada en notas de entrega") },
                                minLines = 2,
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_delivery_note_input")
                            )
                        }
                    }
                    }

                    if (selectedTab == 1) {
                    // Payment details
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Datos de pago",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Se incluyen al compartir el recibo o los datos de cobro al cliente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = pagoMovilInfo,
                                onValueChange = { if (it.length <= 300) pagoMovilInfo = it },
                                label = { Text("Pago Móvil (Banco, Teléfono, Cédula / RIF)") },
                                placeholder = { Text("Ej: 0102 Banco de Venezuela\nTel: 0414-1234567\nC.I./RIF: J-12345678-9") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_pagomovil_input")
                            )
                            OutlinedTextField(
                                value = bankAccountInfo,
                                onValueChange = { if (it.length <= 300) bankAccountInfo = it },
                                label = { Text("Cuenta Bancaria Nacional") },
                                placeholder = { Text("Ej: Banco Provincial\nCta: 0108-...\nTitular / Cédula o RIF: ...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_bank_input")
                            )
                            OutlinedTextField(
                                value = binanceInfo,
                                onValueChange = { if (it.length <= 300) binanceInfo = it },
                                label = { Text("Cuenta de Binance (Pay ID / Correo)") },
                                placeholder = { Text("Ej: Pay ID: ...\nCorreo: ...\nUSDT") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("business_profile_binance_input")
                            )
                        }
                    }
                    }

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("business_profile_cancel_button")
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            val cleanName = companyName.trim()
                            if (cleanName.isEmpty()) {
                                errorMessage = "Escribe el nombre de tu empresa."
                                return@Button
                            }
                            val pct = mlCommissionText.replace(',', '.').toDoubleOrNull()
                            if (pct == null || pct < 0.0 || pct > 100.0) {
                                errorMessage = "La comisión ML debe estar entre 0% y 100%."
                                return@Button
                            }
                            isSaving = true
                            errorMessage = null
                            val updated = profile.copy(
                                companyName = cleanName,
                                taxId = taxId.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                socialHandle = socialHandle.trim(),
                                city = city.trim(),
                                defaultQuotationNote = defaultQuotationNote.trim(),
                                defaultDeliveryNote = defaultDeliveryNote.trim(),
                                logoBase64 = logoBase64?.takeIf { it.isNotBlank() },
                                mlCommissionPercent = pct,
                                pagoMovilInfo = pagoMovilInfo.trim(),
                                bankAccountInfo = bankAccountInfo.trim(),
                                binanceInfo = binanceInfo.trim()
                            )
                            onSave(updated) { result ->
                                isSaving = false
                                result.onSuccess {
                                    Toast.makeText(context, "Datos de la empresa guardados.", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "No se pudieron guardar los datos."
                                }
                            }
                        },
                        enabled = !isSaving && !isProcessingLogo,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("business_profile_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar")
                    }
                }
            }
        }
    }
}
