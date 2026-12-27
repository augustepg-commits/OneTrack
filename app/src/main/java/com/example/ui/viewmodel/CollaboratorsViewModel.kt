package com.example.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.CollaboratorMember
import com.example.data.model.JoinedWorkspace
import com.example.data.model.WorkspaceInvite
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WorkspaceSelection(
    val ownerUid: String,
    val ownerLabel: String,
    val ownerEmail: String?
)

class CollaboratorsViewModel(
    private val repository: RepuestoRepository,
    val signedInUserId: String,
    val userEmail: String?,
    val userDisplayName: String?,
    appContext: Context
) : ViewModel() {

    private val prefs: SharedPreferences = appContext.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val savedOwnerKey = "active_ws_owner_$signedInUserId"
    private val savedLabelKey = "active_ws_label_$signedInUserId"
    private val savedEmailKey = "active_ws_email_$signedInUserId"
    private val savedSyncedCollabKey = "last_synced_collab_uids_$signedInUserId"

    private val _activeWorkspace = MutableStateFlow(
        WorkspaceSelection(
            ownerUid = prefs.getString(savedOwnerKey, null)?.takeIf { it.isNotBlank() } ?: signedInUserId,
            ownerLabel = prefs.getString(savedLabelKey, null)?.takeIf { it.isNotBlank() } ?: "Mi inventario",
            ownerEmail = prefs.getString(savedEmailKey, null)
        )
    )
    val activeWorkspace: StateFlow<WorkspaceSelection> = _activeWorkspace.asStateFlow()

    private val _myCollaboratorsLoaded = MutableStateFlow<List<CollaboratorMember>?>(null)

    val myCollaborators: StateFlow<List<CollaboratorMember>> = _myCollaboratorsLoaded
        .map { it.orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val sentInvites: StateFlow<List<WorkspaceInvite>> =
        repository.observeSentInvites(signedInUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val pendingInvitesForMe: StateFlow<List<WorkspaceInvite>> =
        repository.observePendingInvitesForMe(userEmail)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val joinedWorkspaces: StateFlow<List<JoinedWorkspace>> =
        repository.observeJoinedWorkspaces(signedInUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _latestInvite = MutableStateFlow<WorkspaceInvite?>(null)
    val latestInvite: StateFlow<WorkspaceInvite?> = _latestInvite.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var lastSyncedCollabUids: List<String>? = prefs.getString(savedSyncedCollabKey, null)?.let { raw ->
        if (raw.isBlank()) emptyList() else raw.split(',').filter { it.isNotBlank() }.distinct().sorted()
    }

    private fun persistSyncedCollabUids(uids: List<String>) {
        val sorted = uids.distinct().sorted().take(10)
        lastSyncedCollabUids = sorted
        prefs.edit().putString(savedSyncedCollabKey, sorted.joinToString(",")).apply()
    }

    init {
        // Only sync collaborator UIDs when a REAL Firestore snapshot differs from the last
        // persisted set—never trigger a full inventory/photo scan on cold start initialValue!
        viewModelScope.launch {
            repository.observeMyCollaborators(signedInUserId).collect { members ->
                _myCollaboratorsLoaded.value = members
                val uids = members.map { it.collaboratorUid }.distinct().sorted().take(10)
                val prev = lastSyncedCollabUids
                if (prev == null) {
                    // First run on this device: only scan inventory if the owner actually has collaborators
                    if (uids.isEmpty()) {
                        persistSyncedCollabUids(emptyList())
                    } else {
                        val res = repository.syncCollaboratorUidsToOwnerInventory(signedInUserId, uids)
                        if (res.isSuccess) persistSyncedCollabUids(uids)
                    }
                } else if (prev != uids) {
                    val res = repository.syncCollaboratorUidsToOwnerInventory(signedInUserId, uids)
                    if (res.isSuccess) persistSyncedCollabUids(uids)
                }
            }
        }

        viewModelScope.launch {
            combine(joinedWorkspaces, _activeWorkspace) { joined, active -> joined to active }
                .collect { (joined, active) ->
                    if (active.ownerUid != signedInUserId && joined.none { it.ownerUid == active.ownerUid }) {
                        // Do not auto-boot until joinedWorkspaces has loaded or explicitly left;
                        // if user actually left or has no access, switchToOwnWorkspace() handles it cleanly.
                    }
                }
        }
    }

    fun createInvite(collaboratorEmail: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val ownerLabel = userDisplayName?.takeIf { it.isNotBlank() }
                    ?: userEmail?.substringBefore("@")?.takeIf { it.isNotBlank() }
                    ?: "Catálogo OneStock"
                repository.createCollaboratorInvite(
                    ownerName = ownerLabel,
                    ownerEmail = userEmail.orEmpty(),
                    collaboratorEmailRaw = collaboratorEmail
                ).fold(
                    onSuccess = { invite ->
                        _latestInvite.value = invite
                        _events.tryEmit("Invitación ${invite.code} creada para ${invite.collaboratorEmail}.")
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo crear la invitación.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun revokeInvite(inviteCode: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.revokeInvite(inviteCode).fold(
                    onSuccess = {
                        if (_latestInvite.value?.code == inviteCode) {
                            _latestInvite.value = null
                        }
                        _events.tryEmit("Invitación cancelada.")
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo cancelar la invitación.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun acceptInvite(inviteCode: String, switchImmediately: Boolean = true) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.acceptInvite(
                    inviteCodeRaw = inviteCode,
                    myDisplayName = userDisplayName,
                    myEmail = userEmail
                ).fold(
                    onSuccess = { joined ->
                        _events.tryEmit("Te uniste al catálogo de ${joined.ownerName}.")
                        if (switchImmediately) {
                            switchToWorkspace(
                                ownerUid = joined.ownerUid,
                                ownerLabel = joined.ownerName,
                                ownerEmail = joined.ownerEmail
                            )
                        }
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo aceptar la invitación.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun removeCollaborator(member: CollaboratorMember) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val remaining = myCollaborators.value
                    .map { it.collaboratorUid }
                    .filter { it != member.collaboratorUid }
                repository.removeCollaborator(
                    ownerUid = signedInUserId,
                    collaboratorUid = member.collaboratorUid,
                    remainingCollabUids = remaining
                ).fold(
                    onSuccess = {
                        persistSyncedCollabUids(remaining)
                        _events.tryEmit("Acceso revocado para ${member.collaboratorEmail}.")
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo revocar el acceso.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncInventoryForCollaborators() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val uids = myCollaborators.value.map { it.collaboratorUid }.distinct().take(10)
                repository.syncCollaboratorUidsToOwnerInventory(signedInUserId, uids).fold(
                    onSuccess = { count ->
                        persistSyncedCollabUids(uids)
                        _events.tryEmit(
                            if (count > 0) "Catálogo sincronizado para tu equipo ($count elementos)."
                            else "Tu catálogo ya está sincronizado con tu equipo."
                        )
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo sincronizar el catálogo.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun switchToWorkspace(ownerUid: String, ownerLabel: String, ownerEmail: String?) {
        val finalLabel = if (ownerUid == signedInUserId) "Mi inventario" else ownerLabel
        prefs.edit()
            .putString(savedOwnerKey, ownerUid)
            .putString(savedLabelKey, finalLabel)
            .putString(savedEmailKey, ownerEmail)
            .apply()
        _activeWorkspace.value = WorkspaceSelection(
            ownerUid = ownerUid,
            ownerLabel = finalLabel,
            ownerEmail = ownerEmail
        )
    }

    fun switchToOwnWorkspace() {
        switchToWorkspace(signedInUserId, "Mi inventario", userEmail)
    }

    fun leaveWorkspace(workspace: JoinedWorkspace) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.leaveJoinedWorkspace(workspace.ownerUid).fold(
                    onSuccess = {
                        if (_activeWorkspace.value.ownerUid == workspace.ownerUid) {
                            switchToOwnWorkspace()
                        }
                        _events.tryEmit("Saliste del catálogo de ${workspace.ownerName}.")
                    },
                    onFailure = { err ->
                        _events.tryEmit(err.message ?: "No se pudo salir del catálogo compartido.")
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "repuestotrack_workspaces"
    }
}
