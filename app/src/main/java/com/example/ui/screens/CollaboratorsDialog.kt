package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.CollaboratorMember
import com.example.data.model.JoinedWorkspace
import com.example.data.model.WorkspaceInvite
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall
import com.example.ui.viewmodel.WorkspaceSelection

@Composable
fun CollaboratorsDialog(
    isLocalMode: Boolean,
    signedInUserId: String,
    activeWorkspace: WorkspaceSelection,
    myCollaborators: List<CollaboratorMember>,
    sentInvites: List<WorkspaceInvite>,
    pendingInvitesForMe: List<WorkspaceInvite>,
    joinedWorkspaces: List<JoinedWorkspace>,
    latestInvite: WorkspaceInvite?,
    isBusy: Boolean,
    onConnectGoogle: () -> Unit,
    onCreateInvite: (String) -> Unit,
    onRevokeInvite: (String) -> Unit,
    onRemoveCollaborator: (CollaboratorMember) -> Unit,
    onAcceptInvite: (String) -> Unit,
    onSwitchWorkspace: (ownerUid: String, ownerLabel: String, ownerEmail: String?) -> Unit,
    onLeaveWorkspace: (JoinedWorkspace) -> Unit,
    onSyncInventory: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (pendingInvitesForMe.isNotEmpty()) 1 else 0) }
    var collabEmailInput by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }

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
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Equipo",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Carga y edición compartida",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (isLocalMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Inicia sesión con Google para compartir acceso con colaboradores o unirte al inventario de tu tienda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onConnectGoogle()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Iniciar sesión con Google")
                        }
                    }
                } else {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = ext.surfaceInput,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Equipo (${myCollaborators.size})") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = {
                                val badge = if (pendingInvitesForMe.isNotEmpty()) {
                                    " (${pendingInvitesForMe.size})"
                                } else ""
                                Text("Unirme$badge")
                            }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val isOwner = activeWorkspace.ownerUid == signedInUserId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOwner) MaterialTheme.colorScheme.secondaryContainer else ext.successContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isOwner) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                else ext.success.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isOwner) {
                                            "Tu inventario"
                                        } else {
                                            "En: ${activeWorkspace.ownerLabel}"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isOwner) MaterialTheme.colorScheme.onSecondaryContainer else ext.onSuccessContainer
                                    )
                                    Text(
                                        text = if (isOwner) {
                                            "Control total"
                                        } else {
                                            "Carga y edición habilitadas"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOwner) {
                                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            ext.onSuccessContainer.copy(alpha = 0.8f)
                                        }
                                    )
                                }
                                if (!isOwner) {
                                    TextButton(
                                        onClick = {
                                            onSwitchWorkspace(signedInUserId, "Mi inventario", null)
                                        }
                                    ) {
                                        Text("El mío")
                                    }
                                }
                            }
                        }

                        if (selectedTab == 0) {
                            Text(
                                text = "Invitar colaborador",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = collabEmailInput,
                                onValueChange = { collabEmailInput = it },
                                label = { Text("Correo Google") },
                                placeholder = { Text("ejemplo@gmail.com") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = studioOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("collaborator_email_input")
                            )

                            Button(
                                onClick = {
                                    val email = collabEmailInput.trim()
                                    if (email.isNotEmpty()) {
                                        onCreateInvite(email)
                                        collabEmailInput = ""
                                    }
                                },
                                enabled = !isBusy && collabEmailInput.isNotBlank(),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_invite_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Invitar")
                                }
                            }

                            val createdInvite = latestInvite
                            if (createdInvite != null) {
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = ext.successContainer),
                                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Invitación lista para ${createdInvite.collaboratorEmail}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = ext.onSuccessContainer
                                        )
                                        Text(
                                            text = "Código: ${createdInvite.code}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = InstrumentSansFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = ext.onSuccessContainer
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val msg = buildString {
                                                    append("Te comparto acceso de colaborador en OneStock para cargar y editar repuestos.\n\n")
                                                    append("1. Abre OneStock e inicia sesión con tu correo Google (${createdInvite.collaboratorEmail}).\n")
                                                    append("2. En el menú lateral entra a 'Equipo'.\n")
                                                    append("3. Acepta la invitación o ingresa el código: ${createdInvite.code}")
                                                }
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, msg)
                                                }
                                                runCatching {
                                                    context.startActivity(
                                                        Intent.createChooser(intent, "Enviar invitación a colaborador")
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }.onFailure {
                                                    Toast.makeText(
                                                        context,
                                                        "No se encontró una app para compartir.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(1.dp, ext.success.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Enviar instrucciones por WhatsApp")
                                        }
                                    }
                                }
                            }

                            if (sentInvites.isNotEmpty()) {
                                Text(
                                    text = "Invitaciones pendientes (${sentInvites.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                sentInvites.forEach { invite ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.surfaceInput,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = invite.collaboratorEmail,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Código: ${invite.code}",
                                                    style = OneStockMonoSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRevokeInvite(invite.code) },
                                                enabled = !isBusy
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Cancelar invitación",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Colaboradores activos (${myCollaborators.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (myCollaborators.isNotEmpty()) {
                                    TextButton(onClick = onSyncInventory, enabled = !isBusy) {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sincronizar")
                                    }
                                }
                            }

                            if (myCollaborators.isEmpty()) {
                                Text(
                                    text = "Aún no tienes colaboradores agregados.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                myCollaborators.forEach { member ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.surfaceInput,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = member.collaboratorName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${member.collaboratorEmail} · Puede cargar y editar",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = { onRemoveCollaborator(member) },
                                                enabled = !isBusy
                                            ) {
                                                Text("Quitar", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (pendingInvitesForMe.isNotEmpty()) {
                                Text(
                                    text = "Invitaciones recibidas",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                pendingInvitesForMe.forEach { invite ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = ext.successContainer),
                                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = invite.ownerName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.onSuccessContainer
                                                )
                                                Text(
                                                    text = "${invite.ownerEmail} · Código ${invite.code}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.onSuccessContainer.copy(alpha = 0.8f)
                                                )
                                            }
                                            Button(
                                                onClick = { onAcceptInvite(invite.code) },
                                                enabled = !isBusy,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = ext.success,
                                                    contentColor = ext.onSuccess
                                                ),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text("Unirme")
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Ingresar código de invitación",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = inviteCodeInput,
                                    onValueChange = { inviteCodeInput = it.uppercase() },
                                    label = { Text("Código (ej. RT-A7K9M2)") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = InstrumentSansFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioOutlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("accept_invite_code_input")
                                )
                                Button(
                                    onClick = {
                                        val code = inviteCodeInput.trim()
                                        if (code.isNotEmpty()) {
                                            onAcceptInvite(code)
                                            inviteCodeInput = ""
                                        }
                                    },
                                    enabled = !isBusy && inviteCodeInput.isNotBlank(),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text("Aceptar")
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = "Cambiar catálogo activo",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            WorkspaceOptionCard(
                                title = "Mi inventario (Propietario)",
                                subtitle = "Tu catálogo personal y registro de ganancias",
                                isSelected = activeWorkspace.ownerUid == signedInUserId,
                                onSelect = {
                                    onSwitchWorkspace(signedInUserId, "Mi inventario", null)
                                    onDismiss()
                                }
                            )

                            joinedWorkspaces.forEach { ws ->
                                WorkspaceOptionCard(
                                    title = ws.ownerName,
                                    subtitle = "Colaborador · ${ws.ownerEmail}",
                                    isSelected = activeWorkspace.ownerUid == ws.ownerUid,
                                    onSelect = {
                                        onSwitchWorkspace(ws.ownerUid, ws.ownerName, ws.ownerEmail)
                                        onDismiss()
                                    },
                                    leaveEnabled = !isBusy,
                                    onLeave = { onLeaveWorkspace(ws) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    leaveEnabled: Boolean = true,
    onLeave: (() -> Unit)? = null
) {
    val ext = LocalOneStockColors.current
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else ext.surfaceInput,
        border = BorderStroke(
            1.2.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Activo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (onLeave != null) {
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(onClick = onLeave, enabled = leaveEnabled) {
                    Text("Salir", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
