package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPreferencesState
import com.example.data.local.UserVaultConfigEntity
import com.example.data.repository.CollaborationRepository
import com.example.data.repository.DecryptedShareBundle
import com.example.data.repository.VaultLockState
import com.example.data.repository.VaultRepository
import com.example.domain.model.ConflictResolution
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.DeleteHistoryModel
import com.example.domain.model.DeviceSessionModel
import com.example.domain.model.EmergencyGrantModel
import com.example.domain.model.EmergencyScope
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecureShareModel
import com.example.domain.model.SecurityActivityModel
import com.example.domain.model.SecurityAuditReport
import com.example.domain.model.SharedVaultInviteModel
import com.example.domain.model.SharedVaultLogModel
import com.example.domain.model.SharedVaultMemberModel
import com.example.domain.model.SharedVaultModel
import com.example.domain.model.SharedVaultRole
import com.example.domain.model.SyncConflict
import com.example.domain.model.SyncStatus
import com.example.domain.model.TagModel
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultFilterState
import com.example.domain.model.VaultItemPayload
import com.example.domain.model.VaultSortOption
import com.example.security.ClipboardCountdownState
import com.example.security.ClipboardSecurityManager
import com.example.ui.theme.AccentColorPreference
import com.example.ui.theme.FontScalePreference
import com.example.ui.theme.ThemeModePreference
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NoirVaultViewModel(
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val vaultRepo: VaultRepository,
    private val collabRepo: CollaborationRepository,
    val prefsRepo: UserPreferencesRepository,
    val clipboardManager: ClipboardSecurityManager
) : ViewModel() {

    private companion object {
        const val TAG = "NoirVaultVM"
        const val STOP_MS = 5000L
    }

    val lockState: StateFlow<VaultLockState> = vaultRepo.sessionStore.lockState
    val generatedRecoveryKey: StateFlow<String?> = vaultRepo.sessionStore.lastGeneratedRecoveryKey
    val syncStatus: StateFlow<SyncStatus> = vaultRepo.syncStatus
    val syncConflicts: StateFlow<List<SyncConflict>> = vaultRepo.conflicts
    val clipboardState: StateFlow<ClipboardCountdownState> = clipboardManager.state

    val preferences: StateFlow<UserPreferencesState> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UserPreferencesState())

    val vaultConfig: StateFlow<UserVaultConfigEntity?> = vaultRepo.observeVaultConfig(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val personalVaults: StateFlow<List<PersonalVaultModel>> = vaultRepo.observePersonalVaults(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private val _selectedVaultId = MutableStateFlow<String?>(null)
    val selectedVaultId: StateFlow<String?> = _selectedVaultId.asStateFlow()

    private val _filterState = MutableStateFlow(VaultFilterState())
    val filterState: StateFlow<VaultFilterState> = _filterState.asStateFlow()

    val allPersonalItems: StateFlow<List<DecryptedVaultItem>> = vaultRepo.observeDecryptedItems(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val tags: StateFlow<List<TagModel>> = vaultRepo.observeTags(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val deleteHistory: StateFlow<List<DeleteHistoryModel>> = vaultRepo.observeDeleteHistory(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val securityLogs: StateFlow<List<SecurityActivityModel>> = vaultRepo.observeSecurityLogs(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val deviceSessions: StateFlow<List<DeviceSessionModel>> = vaultRepo.observeDeviceSessions(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "sessions")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val sharedVaults: StateFlow<List<SharedVaultModel>> = collabRepo.observeSharedVaults(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "sharedVaults")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private val _selectedSharedVaultId = MutableStateFlow<String?>(null)
    val selectedSharedVaultId: StateFlow<String?> = _selectedSharedVaultId.asStateFlow()

    val sharedVaultMembers: StateFlow<List<SharedVaultMemberModel>> = _selectedSharedVaultId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else collabRepo.observeSharedVaultMembers(id).catch { e ->
                unwrapFirestoreOrThrow(e, "sharedVaultMembers")
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val sharedVaultItems: StateFlow<List<DecryptedVaultItem>> = _selectedSharedVaultId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else collabRepo.observeSharedVaultItems(id, currentUserId).catch { e ->
                unwrapFirestoreOrThrow(e, "sharedVaultItems")
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val sharedVaultLogs: StateFlow<List<SharedVaultLogModel>> = _selectedSharedVaultId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else collabRepo.observeSharedVaultLogs(id).catch { e ->
                unwrapFirestoreOrThrow(e, "sharedVaultLogs")
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val incomingInvites: StateFlow<List<SharedVaultInviteModel>> = collabRepo.observeIncomingInvites(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "incomingInvites")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val ownedShares: StateFlow<List<SecureShareModel>> = collabRepo.observeOwnedShares(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "ownedShares")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val receivedShares: StateFlow<List<SecureShareModel>> = collabRepo.observeReceivedShares(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "receivedShares")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val ownedEmergencyGrants: StateFlow<List<EmergencyGrantModel>> = collabRepo.observeOwnedEmergencyGrants(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "ownedEmergencyGrants")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val incomingEmergencyGrants: StateFlow<List<EmergencyGrantModel>> = collabRepo.observeIncomingEmergencyGrants(currentUserId)
        .catch { e ->
            unwrapFirestoreOrThrow(e, "incomingEmergencyGrants")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val filteredPersonalItems: StateFlow<List<DecryptedVaultItem>> = combine(
        allPersonalItems,
        _selectedVaultId,
        _filterState,
        preferences
    ) { items, vaultId, filter, prefs ->
        val scoped = if (vaultId.isNullOrBlank()) items else items.filter { it.vaultId == vaultId }
        vaultRepo.filterAndSort(scoped, filter, prefs.sortOption, prefs.sortAscending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val trashedItems: StateFlow<List<DecryptedVaultItem>> = allPersonalItems
        .combine(flowOf(Unit)) { items, _ -> items.filter { it.trashed }.sortedByDescending { it.trashedAtEpochMs ?: 0L } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val favoriteItems: StateFlow<List<DecryptedVaultItem>> = combine(allPersonalItems, preferences) { items, prefs ->
        vaultRepo.filterAndSort(
            items,
            VaultFilterState(favoritesOnly = true),
            prefs.sortOption,
            prefs.sortAscending
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val securityAudit: StateFlow<SecurityAuditReport> = combine(
        allPersonalItems,
        vaultRepo.compromisedCounts
    ) { items, compromised ->
        vaultRepo.buildSecurityAudit(items, compromised)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), SecurityAuditReport())

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _openedShareBundle = MutableStateFlow<Pair<SecureShareModel, DecryptedShareBundle>?>(null)
    val openedShareBundle: StateFlow<Pair<SecureShareModel, DecryptedShareBundle>?> = _openedShareBundle.asStateFlow()

    private val _openedEmergencyBundle = MutableStateFlow<DecryptedShareBundle?>(null)
    val openedEmergencyBundle: StateFlow<DecryptedShareBundle?> = _openedEmergencyBundle.asStateFlow()

    init {
        viewModelScope.launch {
            vaultRepo.sessionStore.initializeForUser(currentUserId, userEmail, userDisplayName)
        }
    }

    private fun unwrapFirestoreOrThrow(error: Throwable, label: String) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error on $label", fsErr ?: error)
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    fun postMessage(msg: String) {
        _uiMessage.value = msg
    }

    // --- Master Password, Biometrics & Recovery ---

    fun setupMasterPassword(
        masterPassword: String,
        recoveryEmail: String?,
        recoveryPhone: String?,
        enableBiometric: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val chars = masterPassword.toCharArray()
            val res = vaultRepo.sessionStore.setupMasterPassword(
                currentUserId, userEmail, userDisplayName, chars, recoveryEmail, recoveryPhone
            )
            chars.fill('\u0000')
            if (res.isSuccess) {
                vaultRepo.ensureDefaultVault(currentUserId)
                if (enableBiometric) vaultRepo.sessionStore.enableBiometricUnlock(true)
            } else {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Setup failed"
            }
            _isBusy.value = false
        }
    }

    fun markRecoveryKeySaved() {
        viewModelScope.launch { vaultRepo.sessionStore.markRecoveryKeySaved(currentUserId) }
    }

    fun unlockWithMasterPassword(password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val chars = password.toCharArray()
            val res = vaultRepo.sessionStore.unlockWithMasterPassword(currentUserId, chars)
            chars.fill('\u0000')
            if (res.isSuccess) {
                onPostUnlock()
            } else {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Unlock failed"
            }
            _isBusy.value = false
        }
    }

    fun unlockWithBiometrics() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = vaultRepo.sessionStore.unlockWithBiometrics(currentUserId)
            if (res.isSuccess) {
                onPostUnlock()
            } else {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Biometric unlock failed"
            }
            _isBusy.value = false
        }
    }

    private suspend fun onPostUnlock() {
        vaultRepo.ensureDefaultVault(currentUserId)
        val days = preferences.value.trashRetentionDays
        vaultRepo.purgeExpiredTrash(currentUserId, days)
        if (preferences.value.autoSyncEnabled) {
            vaultRepo.syncNow(currentUserId, notifyOnError = false)
        }
    }

    suspend fun verifyMasterPassword(password: String): Boolean {
        val chars = password.toCharArray()
        val ok = vaultRepo.sessionStore.verifyMasterPassword(currentUserId, chars)
        chars.fill('\u0000')
        return ok
    }

    fun changeMasterPassword(oldPass: String, newPass: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val oldChars = oldPass.toCharArray()
            val newChars = newPass.toCharArray()
            val res = vaultRepo.sessionStore.changeMasterPassword(currentUserId, oldChars, newChars)
            oldChars.fill('\u0000')
            newChars.fill('\u0000')
            _uiMessage.value = if (res.isSuccess) "Master Password updated securely." else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update Master Password"
            }
            _isBusy.value = false
            onDone(res.isSuccess)
        }
    }

    fun recoverWithRecoveryKey(recoveryKey: String, newMasterPass: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val chars = newMasterPass.toCharArray()
            val res = vaultRepo.sessionStore.recoverWithRecoveryKey(currentUserId, recoveryKey, chars)
            chars.fill('\u0000')
            if (res.isSuccess) {
                onPostUnlock()
                _uiMessage.value = "Vault recovered and Master Password reset."
            } else {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Recovery failed"
            }
            _isBusy.value = false
        }
    }

    fun regenerateRecoveryKey() {
        viewModelScope.launch {
            val res = vaultRepo.sessionStore.regenerateRecoveryKey(currentUserId)
            if (res.isFailure) _uiMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateRecoveryPreferences(email: String, phone: String) {
        viewModelScope.launch {
            vaultRepo.sessionStore.updateRecoveryPreferences(currentUserId, email, phone)
            _uiMessage.value = "Recovery preferences saved."
        }
    }

    fun lockVault() {
        vaultRepo.sessionStore.lockVault(userEmail)
    }

    // --- Vault Selection, Search, Filters, Sorting ---

    fun selectVault(vaultId: String?) {
        _selectedVaultId.value = vaultId
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updateFilter(transform: (VaultFilterState) -> VaultFilterState) {
        _filterState.value = transform(_filterState.value)
    }

    fun clearFilters() {
        _filterState.value = VaultFilterState(searchQuery = _filterState.value.searchQuery)
    }

    fun setSorting(option: VaultSortOption, ascending: Boolean) {
        viewModelScope.launch { prefsRepo.setSorting(option, ascending) }
    }

    // --- Personal Vault CRUD ---

    fun createPersonalVault(name: String, iconName: String, accentHex: String) {
        viewModelScope.launch {
            val res = vaultRepo.createPersonalVault(currentUserId, name, iconName, accentHex)
            _uiMessage.value = if (res.isSuccess) "Vault '$name' created." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updatePersonalVault(vaultId: String, name: String, iconName: String, accentHex: String, setDefault: Boolean) {
        viewModelScope.launch {
            val res = vaultRepo.updatePersonalVault(currentUserId, vaultId, name, iconName, accentHex, setDefault)
            _uiMessage.value = if (res.isSuccess) "Vault updated." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun setVaultLocked(vaultId: String, locked: Boolean) {
        viewModelScope.launch {
            val res = vaultRepo.setVaultLocked(currentUserId, vaultId, locked)
            if (res.isFailure) _uiMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deletePersonalVault(vaultId: String) {
        viewModelScope.launch {
            val res = vaultRepo.deletePersonalVault(currentUserId, vaultId)
            if (res.isSuccess && _selectedVaultId.value == vaultId) _selectedVaultId.value = null
            _uiMessage.value = if (res.isSuccess) "Vault deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- Item CRUD, Trash & Clipboard ---

    fun savePersonalItem(
        itemId: String?,
        vaultId: String,
        category: VaultCategory,
        payload: VaultItemPayload,
        favorite: Boolean = false,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = vaultRepo.saveItem(currentUserId, itemId, vaultId, category, payload, favorite)
            _isBusy.value = false
            res.onSuccess {
                _uiMessage.value = "Item encrypted and saved."
                onSaved(it)
            }.onFailure {
                _uiMessage.value = it.localizedMessage ?: "Failed to save item"
            }
        }
    }

    fun toggleFavorite(itemId: String) {
        viewModelScope.launch { vaultRepo.toggleFavorite(currentUserId, itemId) }
    }

    fun markAccessed(itemId: String) {
        viewModelScope.launch { vaultRepo.markAccessed(currentUserId, itemId) }
    }

    fun duplicateItem(item: DecryptedVaultItem) {
        viewModelScope.launch {
            val res = vaultRepo.duplicateItem(currentUserId, item)
            _uiMessage.value = if (res.isSuccess) "Item duplicated." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun moveItemToVault(item: DecryptedVaultItem, targetVaultId: String) {
        viewModelScope.launch {
            val res = vaultRepo.moveItemToVault(currentUserId, item, targetVaultId)
            _uiMessage.value = if (res.isSuccess) "Item moved to selected vault." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun moveToTrash(item: DecryptedVaultItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = vaultRepo.moveToTrash(currentUserId, item)
            if (res.isSuccess) {
                _uiMessage.value = "'${item.primaryTitle}' moved to Trash."
                onDone()
            } else {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun restoreFromTrash(item: DecryptedVaultItem) {
        viewModelScope.launch {
            val res = vaultRepo.restoreFromTrash(currentUserId, item)
            _uiMessage.value = if (res.isSuccess) "'${item.primaryTitle}' restored." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun permanentlyDeleteItem(item: DecryptedVaultItem) {
        viewModelScope.launch {
            val res = vaultRepo.permanentlyDeleteItem(currentUserId, item)
            _uiMessage.value = if (res.isSuccess) "Permanently erased." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun emptyAllTrash() {
        viewModelScope.launch {
            val res = vaultRepo.emptyAllTrash(currentUserId, trashedItems.value)
            _uiMessage.value = if (res.isSuccess) "Trash emptied permanently." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun copySensitive(label: String, value: String) {
        val clearSec = preferences.value.clipboardClearSeconds
        clipboardManager.copySensitive(label, value, clearSec)
        _uiMessage.value = if (clearSec > 0) "$label copied — auto-clears in ${clearSec}s" else "$label copied to clipboard"
    }

    // --- Tags, Security Audit & Sync ---

    fun saveTag(tagId: String?, name: String, colorHex: String) {
        viewModelScope.launch {
            vaultRepo.saveTag(currentUserId, tagId, name, colorHex)
            _uiMessage.value = "Tag saved."
        }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch { vaultRepo.deleteTag(currentUserId, tagId) }
    }

    fun runBreachScan() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = vaultRepo.runBreachScan(allPersonalItems.value)
            _isBusy.value = false
            _uiMessage.value = result
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val res = vaultRepo.syncNow(currentUserId)
            if (res.isFailure) {
                _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Sync error"
            } else {
                _uiMessage.value = "Vault synchronized (E2EE)."
            }
        }
    }

    fun resolveConflict(conflict: SyncConflict, resolution: ConflictResolution) {
        viewModelScope.launch { vaultRepo.resolveConflict(currentUserId, conflict, resolution) }
    }

    fun revokeRemoteSession(sessionId: String) {
        viewModelScope.launch {
            val res = vaultRepo.revokeRemoteSession(currentUserId, sessionId)
            _uiMessage.value = if (res.isSuccess) "Device session revoked." else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- Shared Vaults ---

    fun selectSharedVault(vaultId: String?) {
        _selectedSharedVaultId.value = vaultId
    }

    fun createSharedVault(name: String, maxMembers: Int, accentHex: String) {
        viewModelScope.launch {
            val res = collabRepo.createSharedVault(currentUserId, userEmail, userDisplayName, name, maxMembers, accentHex)
            res.onSuccess {
                _selectedSharedVaultId.value = it
                _uiMessage.value = "Shared vault '$name' created."
            }.onFailure {
                _uiMessage.value = it.localizedMessage
            }
        }
    }

    fun inviteMemberToSharedVault(vault: SharedVaultModel, email: String, role: SharedVaultRole) {
        viewModelScope.launch {
            val res = collabRepo.inviteMemberToSharedVault(vault, currentUserId, userEmail, email, role)
            _uiMessage.value = if (res.isSuccess) "Encrypted invitation sent to $email." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun respondToInvite(invite: SharedVaultInviteModel, accept: Boolean) {
        viewModelScope.launch {
            val res = collabRepo.respondToInvite(invite, accept, userDisplayName)
            _uiMessage.value = if (res.isSuccess) {
                if (accept) "Joined '${invite.vaultName}'." else "Invitation declined."
            } else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveSharedItem(vault: SharedVaultModel, itemId: String?, category: VaultCategory, payload: VaultItemPayload) {
        viewModelScope.launch {
            val res = collabRepo.saveSharedItem(
                vault, sharedVaultMembers.value, currentUserId, userEmail, itemId, category, payload
            )
            _uiMessage.value = if (res.isSuccess) "Shared item encrypted & saved." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteSharedItem(vault: SharedVaultModel, item: DecryptedVaultItem) {
        viewModelScope.launch {
            val res = collabRepo.deleteSharedItem(vault, currentUserId, userEmail, item)
            _uiMessage.value = if (res.isSuccess) "Shared item deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateMemberPermissions(vault: SharedVaultModel, member: SharedVaultMemberModel) {
        viewModelScope.launch {
            val res = collabRepo.updateMemberPermissions(vault, currentUserId, userEmail, member)
            _uiMessage.value = if (res.isSuccess) "Permissions updated for ${member.email}." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun revokeOrLeaveSharedVault(vault: SharedVaultModel, targetUid: String) {
        viewModelScope.launch {
            val res = collabRepo.revokeOrLeaveSharedVault(
                vault, currentUserId, userEmail, targetUid, sharedVaultMembers.value, sharedVaultItems.value
            )
            if (res.isSuccess && targetUid == currentUserId) _selectedSharedVaultId.value = null
            _uiMessage.value = if (res.isSuccess) {
                if (targetUid == currentUserId) "Left shared vault." else "Access revoked & vault key rotated."
            } else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun transferSharedOwnership(vault: SharedVaultModel, newOwnerUid: String) {
        viewModelScope.launch {
            val res = collabRepo.transferOwnership(vault, newOwnerUid)
            _uiMessage.value = if (res.isSuccess) "Ownership transferred." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteSharedVault(vaultId: String) {
        viewModelScope.launch {
            val res = collabRepo.deleteSharedVault(vaultId)
            if (res.isSuccess) _selectedSharedVaultId.value = null
            _uiMessage.value = if (res.isSuccess) "Shared vault deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- Secure Shares ---

    fun createSecureShare(
        recipientEmail: String?,
        title: String,
        items: List<DecryptedVaultItem>,
        includeAttachments: Boolean,
        viewOnly: Boolean,
        allowCopy: Boolean,
        allowDownload: Boolean,
        expiryHours: Int,
        oneTime: Boolean,
        passcode: String?,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = collabRepo.createSecureShare(
                currentUserId, userEmail, recipientEmail, title, items,
                includeAttachments, viewOnly, allowCopy, allowDownload, expiryHours, oneTime, passcode
            )
            res.onSuccess { id ->
                _uiMessage.value = "Secure Share created (Code: $id)"
                onCreated(id)
            }.onFailure {
                _uiMessage.value = it.localizedMessage
            }
        }
    }

    fun openSecureShare(shareId: String, passcode: String?) {
        viewModelScope.launch {
            val res = collabRepo.openSecureShare(shareId.trim(), passcode)
            res.onSuccess { _openedShareBundle.value = it }
                .onFailure { _uiMessage.value = it.localizedMessage }
        }
    }

    fun closeOpenedShare() {
        _openedShareBundle.value = null
    }

    fun revokeSecureShare(shareId: String) {
        viewModelScope.launch {
            val res = collabRepo.revokeSecureShare(shareId)
            _uiMessage.value = if (res.isSuccess) "Share link revoked." else res.exceptionOrNull()?.localizedMessage
        }
    }

    // --- Emergency Access ---

    fun createEmergencyGrant(
        contactEmail: String,
        scope: EmergencyScope,
        vaultId: String,
        selectedItems: List<DecryptedVaultItem>,
        waitingPeriodHours: Int
    ) {
        viewModelScope.launch {
            val itemsToWrap = if (scope == EmergencyScope.FULL_VAULT) {
                allPersonalItems.value.filter { !it.trashed && it.vaultId == vaultId }
            } else {
                selectedItems
            }
            val res = collabRepo.createEmergencyGrant(
                currentUserId, userEmail, contactEmail, scope, vaultId, itemsToWrap, waitingPeriodHours
            )
            _uiMessage.value = if (res.isSuccess) "Emergency contact designated." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun requestEmergencyAccess(grant: EmergencyGrantModel) {
        viewModelScope.launch {
            val res = collabRepo.requestEmergencyAccess(grant)
            _uiMessage.value = if (res.isSuccess) "Emergency access requested." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun respondEmergencyGrant(grantId: String, status: String) {
        viewModelScope.launch {
            val res = collabRepo.respondToEmergencyGrant(grantId, status)
            _uiMessage.value = if (res.isSuccess) "Emergency grant status: $status" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun decryptEmergencyGrant(grant: EmergencyGrantModel) {
        viewModelScope.launch {
            val res = collabRepo.decryptEmergencyGrant(grant)
            res.onSuccess { _openedEmergencyBundle.value = it }
                .onFailure { _uiMessage.value = it.localizedMessage }
        }
    }

    fun closeEmergencyBundle() {
        _openedEmergencyBundle.value = null
    }

    // --- Settings Updates ---

    fun setThemeMode(mode: ThemeModePreference) { viewModelScope.launch { prefsRepo.setThemeMode(mode) } }
    fun setAccentColor(accent: AccentColorPreference) { viewModelScope.launch { prefsRepo.setAccentColor(accent) } }
    fun setFontScale(scale: FontScalePreference) { viewModelScope.launch { prefsRepo.setFontScale(scale) } }
    fun setAutoLockSeconds(sec: Int) { viewModelScope.launch { prefsRepo.setAutoLockSeconds(sec) } }
    fun setClipboardClearSeconds(sec: Int) { viewModelScope.launch { prefsRepo.setClipboardClearSeconds(sec) } }
    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val ok = vaultRepo.sessionStore.enableBiometricUnlock(enabled)
            if (!ok && enabled) _uiMessage.value = "Biometrics unavailable on this device."
        }
    }
    fun setScreenshotProtection(enabled: Boolean) { viewModelScope.launch { prefsRepo.setScreenshotProtection(enabled) } }
    fun setHideSensitiveInPreviews(enabled: Boolean) { viewModelScope.launch { prefsRepo.setHideSensitiveInPreviews(enabled) } }
    fun setRequireReauthForSensitive(enabled: Boolean) { viewModelScope.launch { prefsRepo.setRequireReauthForSensitive(enabled) } }
    fun setTrashRetentionDays(days: Int) { viewModelScope.launch { prefsRepo.setTrashRetentionDays(days) } }
    fun setAutoSyncEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAutoSyncEnabled(enabled) } }
    fun setNotificationPref(
        security: Boolean? = null, recovery: Boolean? = null, emergency: Boolean? = null,
        invites: Boolean? = null, sharedActivity: Boolean? = null, sync: Boolean? = null
    ) {
        viewModelScope.launch { prefsRepo.setNotificationPref(security, recovery, emergency, invites, sharedActivity, sync) }
    }
    fun setDefaultSharingPrefs(viewOnly: Boolean, allowCopy: Boolean, expiryHours: Int) {
        viewModelScope.launch { prefsRepo.setDefaultSharingPrefs(viewOnly, allowCopy, expiryHours) }
    }

    fun wipeAccountAndDelete(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = vaultRepo.wipeAllAccountData(currentUserId)
            _isBusy.value = false
            if (res.isSuccess) onComplete()
            else _uiMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Account deletion failed"
        }
    }
}
