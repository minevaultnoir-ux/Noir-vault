package com.example.data.repository

import android.content.Context
import com.example.data.local.DeleteHistoryEntity
import com.example.data.local.EncryptedVaultItemEntity
import com.example.data.local.PersonalVaultEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VaultDao
import com.example.data.local.VaultTagEntity
import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.remote.FsDeleteHistoryEntry
import com.example.data.remote.FsDeviceSession
import com.example.data.remote.FsEncryptedVaultItem
import com.example.data.remote.FsPersonalVault
import com.example.data.remote.FsVaultTag
import com.example.data.sync.VaultNotificationHelper
import com.example.domain.model.ConflictResolution
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.DeleteHistoryModel
import com.example.domain.model.DeletionType
import com.example.domain.model.DeviceSessionModel
import com.example.domain.model.DuplicateGroup
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecurityActivityModel
import com.example.domain.model.SecurityAuditReport
import com.example.domain.model.SyncConflict
import com.example.domain.model.SyncStatus
import com.example.domain.model.TagModel
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultFilterState
import com.example.domain.model.VaultItemPayload
import com.example.domain.model.VaultSortOption
import com.example.security.BreachCheckResult
import com.example.security.BreachCheckService
import com.example.security.EncryptedBlob
import com.example.security.PasswordGenerator
import com.example.security.PasswordStrengthLevel
import com.example.security.VaultCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class VaultRepository(
    private val context: Context,
    private val dao: VaultDao,
    private val remote: FirestoreSyncDataSource,
    private val prefs: UserPreferencesRepository,
    val sessionStore: VaultSessionStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _conflicts = MutableStateFlow<List<SyncConflict>>(emptyList())
    val conflicts: StateFlow<List<SyncConflict>> = _conflicts.asStateFlow()

    private val _compromisedCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val compromisedCounts: StateFlow<Map<String, Int>> = _compromisedCounts.asStateFlow()

    fun observeVaultConfig(userId: String) = dao.observeConfig(userId)

    fun observePersonalVaults(userId: String): Flow<List<PersonalVaultModel>> =
        dao.observeVaults(userId).map { list ->
            list.map { v ->
                PersonalVaultModel(
                    id = v.id,
                    name = v.name,
                    iconName = v.iconName,
                    accentHex = v.accentHex,
                    wrappedVaultKey = v.wrappedVaultKey,
                    vaultKeyIv = v.vaultKeyIv,
                    locked = v.locked,
                    defaultVault = v.defaultVault,
                    sortOrder = v.sortOrder,
                    version = v.version,
                    createdAtEpochMs = v.createdAtEpochMs,
                    updatedAtEpochMs = v.updatedAtEpochMs
                )
            }
        }

    fun observeDecryptedItems(userId: String): Flow<List<DecryptedVaultItem>> =
        combine(
            dao.observeItems(userId),
            dao.observeVaults(userId),
            sessionStore.lockState
        ) { items, vaults, lockState ->
            if (lockState != VaultLockState.Unlocked) return@combine emptyList()
            val dek = runCatching { sessionStore.requireDek() }.getOrNull() ?: return@combine emptyList()
            val vaultMap = vaults.associateBy { it.id }

            items.mapNotNull { entity ->
                val vault = vaultMap[entity.vaultId]
                if (vault?.locked == true) return@mapNotNull null
                val vaultKey = resolveVaultKey(vault, dek) ?: return@mapNotNull null
                val payload = decryptPayload(entity.encryptedPayload, entity.payloadIv, vaultKey)
                    ?: return@mapNotNull null
                DecryptedVaultItem(
                    id = entity.id,
                    vaultId = entity.vaultId,
                    category = VaultCategory.fromRaw(entity.category),
                    payload = payload,
                    favorite = entity.favorite,
                    trashed = entity.trashed,
                    trashedAtEpochMs = entity.trashedAtEpochMs,
                    lastAccessedEpochMs = entity.lastAccessedEpochMs,
                    version = entity.version,
                    createdAtEpochMs = entity.createdAtEpochMs,
                    updatedAtEpochMs = entity.updatedAtEpochMs
                )
            }
        }.flowOn(Dispatchers.Default)

    private fun resolveVaultKey(vault: PersonalVaultEntity?, dek: ByteArray): ByteArray? {
        if (vault == null) return dek
        sessionStore.getPersonalVaultKey(vault.id)?.let { return it }
        return runCatching {
            val unwrapped = VaultCryptoManager.decryptAesGcm(
                EncryptedBlob(vault.wrappedVaultKey, vault.vaultKeyIv),
                dek
            )
            sessionStore.putPersonalVaultKey(vault.id, unwrapped)
            unwrapped
        }.getOrNull()
    }

    private fun decryptPayload(ciphertext: String, iv: String, key: ByteArray): VaultItemPayload? =
        runCatching {
            val plaintext = VaultCryptoManager.decryptString(EncryptedBlob(ciphertext, iv), key)
            json.decodeFromString<VaultItemPayload>(plaintext)
        }.getOrNull()

    fun observeTags(userId: String): Flow<List<TagModel>> =
        dao.observeTags(userId).map { list -> list.map { TagModel(it.id, it.name, it.colorHex) } }

    fun observeDeleteHistory(userId: String): Flow<List<DeleteHistoryModel>> =
        dao.observeDeleteHistory(userId).map { list ->
            list.map {
                DeleteHistoryModel(
                    id = it.id,
                    itemName = it.itemName,
                    category = VaultCategory.fromRaw(it.category),
                    deletionType = DeletionType.entries.firstOrNull { t -> t.name == it.deletionType }
                        ?: DeletionType.TRASHED,
                    deletedAtEpochMs = it.deletedAtEpochMs,
                    restoredAtEpochMs = it.restoredAtEpochMs
                )
            }
        }

    fun observeSecurityLogs(userId: String): Flow<List<SecurityActivityModel>> =
        dao.observeSecurityLogs(userId).map { list ->
            list.map {
                SecurityActivityModel(it.id, it.eventType, it.summary, it.deviceName, it.createdAtEpochMs)
            }
        }

    fun observeDeviceSessions(userId: String): Flow<List<DeviceSessionModel>> =
        combine(remote.observeDeviceSessions(userId), prefs.deviceSessionId) { list, currentId ->
            list.map { s ->
                DeviceSessionModel(
                    id = s.id,
                    deviceName = s.deviceName,
                    deviceModel = s.deviceModel,
                    osVersion = s.osVersion,
                    active = s.active,
                    lastActiveEpochMs = s.lastActiveAt?.toDate()?.time ?: 0L,
                    isCurrentDevice = s.id == currentId
                )
            }
        }

    suspend fun ensureDefaultVault(userId: String): PersonalVaultModel {
        val existing = dao.getAllVaultsIncludingDeleted(userId).filter { !it.deletedLocally }
        if (existing.isNotEmpty()) {
            val v = existing.firstOrNull { it.defaultVault } ?: existing.first()
            return PersonalVaultModel(
                v.id, v.name, v.iconName, v.accentHex, v.wrappedVaultKey, v.vaultKeyIv,
                v.locked, v.defaultVault, v.sortOrder, v.version, v.createdAtEpochMs, v.updatedAtEpochMs
            )
        }
        return createPersonalVault(userId, "Personal Vault", "shield", "#D4AF37", isDefault = true).getOrThrow()
    }

    suspend fun createPersonalVault(
        userId: String,
        name: String,
        iconName: String,
        accentHex: String,
        isDefault: Boolean = false
    ): Result<PersonalVaultModel> = runCatching {
        val dek = sessionStore.requireDek()
        val vaultKey = VaultCryptoManager.generateRandomBytes(32)
        val wrapped = VaultCryptoManager.encryptAesGcm(vaultKey, dek)
        val id = "pv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val existingCount = dao.getAllVaultsIncludingDeleted(userId).size

        val entity = PersonalVaultEntity(
            id = id,
            userId = userId,
            name = name.trim().take(80),
            iconName = iconName,
            accentHex = accentHex,
            wrappedVaultKey = wrapped.ciphertextBase64,
            vaultKeyIv = wrapped.ivBase64,
            locked = false,
            defaultVault = isDefault,
            sortOrder = existingCount,
            version = 1L,
            pendingSync = true,
            deletedLocally = false,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        dao.upsertVault(entity)
        sessionStore.putPersonalVaultKey(id, vaultKey)
        if (isDefault) prefs.setDefaultVaultId(id)
        syncIfAutoEnabled(userId)
        PersonalVaultModel(
            id, entity.name, iconName, accentHex, entity.wrappedVaultKey, entity.vaultKeyIv,
            false, isDefault, entity.sortOrder, 1L, now, now
        )
    }

    suspend fun updatePersonalVault(
        userId: String,
        vaultId: String,
        name: String,
        iconName: String,
        accentHex: String,
        setAsDefault: Boolean = false
    ): Result<Unit> = runCatching {
        val all = dao.getAllVaultsIncludingDeleted(userId)
        val target = all.firstOrNull { it.id == vaultId } ?: error("Vault not found")
        if (setAsDefault) {
            all.filter { it.defaultVault && it.id != vaultId }.forEach { other ->
                dao.upsertVault(other.copy(defaultVault = false, pendingSync = true, updatedAtEpochMs = System.currentTimeMillis()))
            }
            prefs.setDefaultVaultId(vaultId)
        }
        dao.upsertVault(
            target.copy(
                name = name.trim().take(80),
                iconName = iconName,
                accentHex = accentHex,
                defaultVault = if (setAsDefault) true else target.defaultVault,
                version = target.version + 1,
                pendingSync = true,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun setVaultLocked(userId: String, vaultId: String, locked: Boolean): Result<Unit> = runCatching {
        val target = dao.getAllVaultsIncludingDeleted(userId).firstOrNull { it.id == vaultId }
            ?: error("Vault not found")
        if (locked) {
            sessionStore.clearPersonalVaultKey(vaultId)
        }
        dao.upsertVault(
            target.copy(
                locked = locked,
                version = target.version + 1,
                pendingSync = true,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun deletePersonalVault(userId: String, vaultId: String): Result<Unit> = runCatching {
        val all = dao.getAllVaultsIncludingDeleted(userId).filter { !it.deletedLocally }
        require(all.size > 1) { "At least one personal vault must remain." }
        val target = all.firstOrNull { it.id == vaultId } ?: error("Vault not found")
        sessionStore.clearPersonalVaultKey(vaultId)
        val now = System.currentTimeMillis()
        dao.upsertVault(target.copy(deletedLocally = true, pendingSync = true, updatedAtEpochMs = now))
        val items = dao.getAllItemsIncludingDeleted(userId).filter { it.vaultId == vaultId }
        items.forEach { item ->
            dao.upsertItem(item.copy(deletedLocally = true, pendingSync = true, updatedAtEpochMs = now))
        }
        sessionStore.recordSecurityLog(userId, "VAULT_DELETED", "Personal vault '${target.name}' deleted")
        syncIfAutoEnabled(userId)
    }

    suspend fun saveItem(
        userId: String,
        itemId: String?,
        vaultId: String,
        category: VaultCategory,
        payload: VaultItemPayload,
        favorite: Boolean = false
    ): Result<String> = runCatching {
        val dek = sessionStore.requireDek()
        val vault = dao.getAllVaultsIncludingDeleted(userId).firstOrNull { it.id == vaultId && !it.deletedLocally }
            ?: error("Target vault not found.")
        require(!vault.locked) { "Target vault is locked." }
        val vaultKey = resolveVaultKey(vault, dek) ?: error("Unable to unlock vault key.")

        val id = itemId ?: "it_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val existing = dao.getItemById(userId, id)
        val now = System.currentTimeMillis()

        val encrypted = withContext(Dispatchers.Default) {
            val serialized = json.encodeToString(payload)
            VaultCryptoManager.encryptString(serialized, vaultKey)
        }

        val entity = EncryptedVaultItemEntity(
            id = id,
            userId = userId,
            vaultId = vaultId,
            category = category.name,
            encryptedPayload = encrypted.ciphertextBase64,
            payloadIv = encrypted.ivBase64,
            favorite = existing?.favorite ?: favorite,
            trashed = existing?.trashed ?: false,
            trashedAtEpochMs = existing?.trashedAtEpochMs,
            lastAccessedEpochMs = now,
            version = (existing?.version ?: 0L) + 1L,
            pendingSync = true,
            deletedLocally = false,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        dao.upsertItem(entity)
        syncIfAutoEnabled(userId)
        id
    }

    suspend fun toggleFavorite(userId: String, itemId: String): Result<Unit> = runCatching {
        val existing = dao.getItemById(userId, itemId) ?: error("Item not found")
        dao.upsertItem(
            existing.copy(
                favorite = !existing.favorite,
                version = existing.version + 1,
                pendingSync = true,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun markAccessed(userId: String, itemId: String) {
        val existing = dao.getItemById(userId, itemId) ?: return
        dao.upsertItem(existing.copy(lastAccessedEpochMs = System.currentTimeMillis(), pendingSync = true))
    }

    suspend fun duplicateItem(userId: String, item: DecryptedVaultItem): Result<String> {
        val copyPayload = item.payload.copy(title = "${item.primaryTitle} (Copy)")
        return saveItem(userId, null, item.vaultId, item.category, copyPayload, favorite = false)
    }

    suspend fun moveItemToVault(userId: String, item: DecryptedVaultItem, targetVaultId: String): Result<Unit> =
        saveItem(userId, item.id, targetVaultId, item.category, item.payload, item.favorite).map { }

    suspend fun moveToTrash(userId: String, item: DecryptedVaultItem): Result<Unit> = runCatching {
        val existing = dao.getItemById(userId, item.id) ?: error("Item not found")
        val now = System.currentTimeMillis()
        dao.upsertItem(
            existing.copy(
                trashed = true,
                trashedAtEpochMs = now,
                version = existing.version + 1,
                pendingSync = true,
                updatedAtEpochMs = now
            )
        )
        dao.upsertDeleteHistory(
            DeleteHistoryEntity(
                id = "dh_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = userId,
                itemName = item.primaryTitle.take(128),
                category = item.category.name,
                deletionType = DeletionType.TRASHED.name,
                deletedAtEpochMs = now,
                restoredAtEpochMs = null,
                pendingSync = true,
                createdAtEpochMs = now
            )
        )
        sessionStore.recordSecurityLog(userId, "ITEM_TRASHED", "Item '${item.primaryTitle}' moved to Trash")
        syncIfAutoEnabled(userId)
    }

    suspend fun restoreFromTrash(userId: String, item: DecryptedVaultItem): Result<Unit> = runCatching {
        val existing = dao.getItemById(userId, item.id) ?: error("Item not found")
        val now = System.currentTimeMillis()
        dao.upsertItem(
            existing.copy(
                trashed = false,
                trashedAtEpochMs = null,
                version = existing.version + 1,
                pendingSync = true,
                updatedAtEpochMs = now
            )
        )
        dao.upsertDeleteHistory(
            DeleteHistoryEntity(
                id = "dh_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = userId,
                itemName = item.primaryTitle.take(128),
                category = item.category.name,
                deletionType = DeletionType.RESTORED.name,
                deletedAtEpochMs = item.trashedAtEpochMs ?: now,
                restoredAtEpochMs = now,
                pendingSync = true,
                createdAtEpochMs = now
            )
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun permanentlyDeleteItem(userId: String, item: DecryptedVaultItem, autoPurged: Boolean = false): Result<Unit> = runCatching {
        val existing = dao.getItemById(userId, item.id) ?: return@runCatching
        val now = System.currentTimeMillis()
        dao.upsertItem(existing.copy(deletedLocally = true, pendingSync = true, updatedAtEpochMs = now))
        dao.upsertDeleteHistory(
            DeleteHistoryEntity(
                id = "dh_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = userId,
                itemName = item.primaryTitle.take(128),
                category = item.category.name,
                deletionType = if (autoPurged) DeletionType.AUTO_PURGED.name else DeletionType.PERMANENT.name,
                deletedAtEpochMs = now,
                restoredAtEpochMs = null,
                pendingSync = true,
                createdAtEpochMs = now
            )
        )
        sessionStore.recordSecurityLog(
            userId,
            if (autoPurged) "TRASH_AUTO_PURGED" else "ITEM_PERMANENT_DELETE",
            "Item '${item.primaryTitle}' permanently erased"
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun purgeExpiredTrash(userId: String, retentionDays: Int) {
        val dek = runCatching { sessionStore.requireDek() }.getOrNull() ?: return
        val vaults = dao.getAllVaultsIncludingDeleted(userId).associateBy { it.id }
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        val expired = dao.getAllItemsIncludingDeleted(userId).filter {
            !it.deletedLocally && it.trashed && (it.trashedAtEpochMs ?: 0L) in 1L..cutoff
        }
        for (entity in expired) {
            val vaultKey = resolveVaultKey(vaults[entity.vaultId], dek)
            val title = vaultKey?.let { decryptPayload(entity.encryptedPayload, entity.payloadIv, it)?.title }
                ?.takeIf { it.isNotBlank() } ?: "Expired Item"
            val now = System.currentTimeMillis()
            dao.upsertItem(entity.copy(deletedLocally = true, pendingSync = true, updatedAtEpochMs = now))
            dao.upsertDeleteHistory(
                DeleteHistoryEntity(
                    id = "dh_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    userId = userId,
                    itemName = title.take(128),
                    category = entity.category,
                    deletionType = DeletionType.AUTO_PURGED.name,
                    deletedAtEpochMs = now,
                    restoredAtEpochMs = null,
                    pendingSync = true,
                    createdAtEpochMs = now
                )
            )
        }
    }

    suspend fun emptyAllTrash(userId: String, trashedItems: List<DecryptedVaultItem>): Result<Unit> = runCatching {
        trashedItems.forEach { permanentlyDeleteItem(userId, it) }
    }

    // --- Tags ---

    suspend fun saveTag(userId: String, tagId: String?, name: String, colorHex: String): Result<Unit> = runCatching {
        val id = tagId ?: "tag_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        dao.upsertTag(
            VaultTagEntity(
                id = id,
                userId = userId,
                name = name.trim().take(48),
                colorHex = colorHex,
                pendingSync = true,
                deletedLocally = false,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        syncIfAutoEnabled(userId)
    }

    suspend fun deleteTag(userId: String, tagId: String): Result<Unit> = runCatching {
        val existing = dao.getAllTagsIncludingDeleted(userId).firstOrNull { it.id == tagId } ?: return@runCatching
        dao.upsertTag(existing.copy(deletedLocally = true, pendingSync = true, updatedAtEpochMs = System.currentTimeMillis()))
        syncIfAutoEnabled(userId)
    }

    // --- Filtering & All 9 Sorting Modes ---

    fun filterAndSort(
        items: List<DecryptedVaultItem>,
        filter: VaultFilterState,
        sortOption: VaultSortOption,
        ascending: Boolean
    ): List<DecryptedVaultItem> {
        val now = System.currentTimeMillis()
        val sevenDaysAgo = now - 7L * 86_400_000L
        val q = filter.searchQuery.trim().lowercase()

        val filtered = items.filter { item ->
            !item.trashed &&
                (filter.category == null || item.category == filter.category) &&
                (!filter.favoritesOnly || item.favorite) &&
                (!filter.recentlyAddedOnly || item.createdAtEpochMs >= sevenDaysAgo) &&
                (!filter.recentlyAccessedOnly || item.lastAccessedEpochMs >= sevenDaysAgo) &&
                (!filter.sharedOnly || item.sharedVaultId != null) &&
                (!filter.modifiedRecentlyOnly || item.updatedAtEpochMs >= sevenDaysAgo) &&
                (filter.tag == null || item.payload.tags.any { it.equals(filter.tag, ignoreCase = true) }) &&
                (q.isBlank() || matchesSearch(item, q))
        }

        val sorted = when (sortOption) {
            VaultSortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAtEpochMs }
            VaultSortOption.OLDEST_FIRST -> filtered.sortedBy { it.createdAtEpochMs }
            VaultSortOption.ALPHABETICAL_AZ -> filtered.sortedBy { it.primaryTitle.lowercase() }
            VaultSortOption.ALPHABETICAL_ZA -> filtered.sortedByDescending { it.primaryTitle.lowercase() }
            VaultSortOption.RECENTLY_MODIFIED -> filtered.sortedByDescending { it.updatedAtEpochMs }
            VaultSortOption.OLDEST_MODIFIED -> filtered.sortedBy { it.updatedAtEpochMs }
            VaultSortOption.RECENTLY_ACCESSED -> filtered.sortedByDescending { it.lastAccessedEpochMs }
            VaultSortOption.CATEGORY -> filtered.sortedWith(
                compareBy<DecryptedVaultItem> { it.category.displayName }.thenBy { it.primaryTitle.lowercase() }
            )
            VaultSortOption.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<DecryptedVaultItem> { it.favorite }.thenByDescending { it.updatedAtEpochMs }
            )
        }
        return if (ascending && sortOption in listOf(
                VaultSortOption.RECENTLY_ADDED,
                VaultSortOption.RECENTLY_MODIFIED,
                VaultSortOption.RECENTLY_ACCESSED
            )
        ) sorted.reversed() else if (!ascending && sortOption == VaultSortOption.OLDEST_FIRST) sorted.reversed()
        else sorted
    }

    private fun matchesSearch(item: DecryptedVaultItem, q: String): Boolean {
        val p = item.payload
        return item.primaryTitle.lowercase().contains(q) ||
            item.category.displayName.lowercase().contains(q) ||
            p.username.lowercase().contains(q) ||
            p.email.lowercase().contains(q) ||
            p.loginUrl.lowercase().contains(q) ||
            p.profileUrl.lowercase().contains(q) ||
            p.platformName.lowercase().contains(q) ||
            p.serviceName.lowercase().contains(q) ||
            p.wifiSsid.lowercase().contains(q) ||
            p.bankName.lowercase().contains(q) ||
            p.tags.any { it.lowercase().contains(q) } ||
            p.customFields.any { it.name.lowercase().contains(q) || it.value.lowercase().contains(q) }
    }

    // --- Security Monitoring & Duplicate Detection ---

    fun buildSecurityAudit(items: List<DecryptedVaultItem>, compromisedMap: Map<String, Int>): SecurityAuditReport {
        val active = items.filter { !it.trashed }
        if (active.isEmpty()) return SecurityAuditReport(healthScore = 100)

        val ninetyDaysAgo = System.currentTimeMillis() - 90L * 86_400_000L
        val withPasswords = active.filter { it.primarySecret.isNotBlank() }

        val weakItems = withPasswords.filter {
            val strength = PasswordGenerator.evaluateStrength(it.primarySecret).level
            strength == PasswordStrengthLevel.CRITICAL || strength == PasswordStrengthLevel.WEAK
        }
        val reusedGroups = withPasswords.groupBy { it.primarySecret }
            .values.filter { it.size > 1 }
        val oldPasswordItems = withPasswords.filter {
            it.payload.passwordLastChangedEpochMs in 1L..ninetyDaysAgo
        }
        val incompleteItems = active.filter {
            (it.category == VaultCategory.PASSWORDS_LOGINS ||
                it.category == VaultCategory.SOCIAL_MEDIA ||
                it.category == VaultCategory.EMAIL) &&
                it.payload.twoFactorInfo.isBlank() &&
                it.payload.recoveryEmail.isBlank() &&
                it.payload.accountRecoveryInfo.isBlank()
        }

        val duplicateGroups = mutableListOf<DuplicateGroup>()
        val loginGrouped = active
            .filter { it.category in listOf(VaultCategory.PASSWORDS_LOGINS, VaultCategory.SOCIAL_MEDIA, VaultCategory.EMAIL) }
            .groupBy { item ->
                val domain = item.payload.loginUrl.ifBlank { item.payload.serviceName.ifBlank { item.primaryTitle } }
                    .lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
                val user = item.payload.username.ifBlank { item.payload.email }.lowercase()
                "$domain|$user"
            }
            .filter { it.key != "|" && it.value.size > 1 }
        loginGrouped.forEach { (key, list) ->
            duplicateGroups += DuplicateGroup("Matching credential: ${key.replace("|", " • ")}", list)
        }

        val penalty = (weakItems.size * 8) + (reusedGroups.sumOf { it.size } * 6) +
            (compromisedMap.size * 15) + (oldPasswordItems.size * 3) + (incompleteItems.size * 2)
        val score = (100 - penalty).coerceIn(12, 100)

        return SecurityAuditReport(
            healthScore = score,
            weakItems = weakItems,
            reusedGroups = reusedGroups,
            oldPasswordItems = oldPasswordItems,
            incompleteSecurityItems = incompleteItems,
            compromisedItemIds = compromisedMap,
            duplicateGroups = duplicateGroups
        )
    }

    suspend fun runBreachScan(items: List<DecryptedVaultItem>): String {
        val active = items.filter { !it.trashed && it.primarySecret.isNotBlank() }
        val found = mutableMapOf<String, Int>()
        var unavailableCount = 0
        for (item in active.take(25)) {
            when (val res = BreachCheckService.checkPassword(item.primarySecret)) {
                is BreachCheckResult.Compromised -> found[item.id] = res.breachCount
                is BreachCheckResult.Unavailable -> unavailableCount++
                is BreachCheckResult.Safe -> Unit
            }
        }
        _compromisedCounts.value = found
        return when {
            unavailableCount == active.take(25).size && active.isNotEmpty() ->
                "Offline — k-Anonymity breach check requires network connectivity."
            found.isEmpty() -> "Scan complete: 0 compromised passwords detected (k-Anonymity verified)."
            else -> "Alert: ${found.size} password(s) appeared in known data breaches!"
        }
    }

    // --- Cloud Synchronization & Conflict Detection ---

    private suspend fun syncIfAutoEnabled(userId: String) {
        if (prefs.preferences.first().autoSyncEnabled) {
            syncNow(userId, notifyOnError = false)
        }
    }

    suspend fun syncNow(userId: String, notifyOnError: Boolean = true): Result<Unit> {
        _syncStatus.value = SyncStatus.Syncing
        return try {
            // 1. Push & Pull Personal Vaults
            val localVaults = dao.getAllVaultsIncludingDeleted(userId).associateBy { it.id }
            for (v in localVaults.values.filter { it.pendingSync }) {
                if (v.deletedLocally) {
                    remote.deletePersonalVault(userId, v.id).onSuccess { dao.hardDeleteVault(userId, v.id) }
                } else {
                    remote.upsertPersonalVault(
                        userId,
                        FsPersonalVault(
                            id = v.id,
                            userId = userId,
                            name = v.name,
                            iconName = v.iconName,
                            accentHex = v.accentHex,
                            wrappedVaultKey = v.wrappedVaultKey,
                            vaultKeyIv = v.vaultKeyIv,
                            locked = v.locked,
                            defaultVault = v.defaultVault,
                            sortOrder = v.sortOrder.toLong(),
                            version = v.version
                        )
                    ).onSuccess { dao.upsertVault(v.copy(pendingSync = false)) }
                }
            }
            remote.fetchPersonalVaults(userId).getOrNull()?.forEach { rv ->
                val lv = localVaults[rv.id]
                if (lv == null || (!lv.pendingSync && rv.version >= lv.version)) {
                    dao.upsertVault(
                        PersonalVaultEntity(
                            id = rv.id,
                            userId = userId,
                            name = rv.name,
                            iconName = rv.iconName,
                            accentHex = rv.accentHex,
                            wrappedVaultKey = rv.wrappedVaultKey,
                            vaultKeyIv = rv.vaultKeyIv,
                            locked = rv.locked,
                            defaultVault = rv.defaultVault,
                            sortOrder = rv.sortOrder.toInt(),
                            version = rv.version,
                            pendingSync = false,
                            deletedLocally = false,
                            createdAtEpochMs = rv.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            updatedAtEpochMs = rv.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    )
                }
            }

            // 2. Push & Pull Encrypted Items with Conflict Detection
            val dek = runCatching { sessionStore.requireDek() }.getOrNull()
            val refreshedVaults = dao.getAllVaultsIncludingDeleted(userId).associateBy { it.id }
            val localItems = dao.getAllItemsIncludingDeleted(userId).associateBy { it.id }
            val remoteItems = remote.fetchPersonalItems(userId).getOrThrow().associateBy { it.id }
            val detectedConflicts = mutableListOf<SyncConflict>()

            for (item in localItems.values.filter { it.pendingSync }) {
                val cloud = remoteItems[item.id]
                if (cloud != null && cloud.version > item.version && cloud.encryptedPayload != item.encryptedPayload) {
                    val vk = dek?.let { resolveVaultKey(refreshedVaults[item.vaultId], it) }
                    val localTitle = vk?.let { decryptPayload(item.encryptedPayload, item.payloadIv, it)?.title }
                        ?.ifBlank { item.category } ?: item.category
                    detectedConflicts += SyncConflict(
                        itemId = item.id,
                        localTitle = localTitle,
                        localUpdatedAt = item.updatedAtEpochMs,
                        cloudUpdatedAt = cloud.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                        localVersion = item.version,
                        cloudVersion = cloud.version
                    )
                    continue
                }
                if (item.deletedLocally) {
                    remote.deletePersonalItem(userId, item.id).onSuccess { dao.hardDeleteItem(userId, item.id) }
                } else {
                    remote.upsertPersonalItem(
                        userId,
                        FsEncryptedVaultItem(
                            id = item.id,
                            userId = userId,
                            vaultId = item.vaultId,
                            category = item.category,
                            encryptedPayload = item.encryptedPayload,
                            payloadIv = item.payloadIv,
                            favorite = item.favorite,
                            trashed = item.trashed,
                            trashedAtEpochMs = item.trashedAtEpochMs,
                            lastAccessedEpochMs = item.lastAccessedEpochMs,
                            version = item.version
                        )
                    ).onSuccess { dao.upsertItem(item.copy(pendingSync = false)) }
                }
            }

            for (ri in remoteItems.values) {
                val li = localItems[ri.id]
                if (li == null || (!li.pendingSync && ri.version >= li.version)) {
                    dao.upsertItem(
                        EncryptedVaultItemEntity(
                            id = ri.id,
                            userId = userId,
                            vaultId = ri.vaultId,
                            category = ri.category,
                            encryptedPayload = ri.encryptedPayload,
                            payloadIv = ri.payloadIv,
                            favorite = ri.favorite,
                            trashed = ri.trashed,
                            trashedAtEpochMs = ri.trashedAtEpochMs,
                            lastAccessedEpochMs = ri.lastAccessedEpochMs ?: System.currentTimeMillis(),
                            version = ri.version,
                            pendingSync = false,
                            deletedLocally = false,
                            createdAtEpochMs = ri.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            updatedAtEpochMs = ri.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    )
                }
            }
            _conflicts.value = detectedConflicts

            // 3. Tags, DeleteHistory, SecurityLogs
            dao.getAllTagsIncludingDeleted(userId).filter { it.pendingSync }.forEach { tag ->
                if (tag.deletedLocally) {
                    remote.deleteTag(userId, tag.id).onSuccess { dao.hardDeleteTag(userId, tag.id) }
                } else {
                    remote.upsertTag(userId, FsVaultTag(tag.id, userId, tag.name, tag.colorHex))
                        .onSuccess { dao.upsertTag(tag.copy(pendingSync = false)) }
                }
            }
            remote.fetchTags(userId).getOrNull()?.forEach { rt ->
                dao.upsertTag(
                    VaultTagEntity(
                        id = rt.id,
                        userId = userId,
                        name = rt.name,
                        colorHex = rt.colorHex,
                        pendingSync = false,
                        deletedLocally = false,
                        createdAtEpochMs = rt.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtEpochMs = rt.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            }
            dao.getPendingDeleteHistory(userId).forEach { dh ->
                remote.upsertDeleteHistory(
                    userId,
                    FsDeleteHistoryEntry(dh.id, userId, dh.itemName, dh.category, dh.deletionType, dh.deletedAtEpochMs, dh.restoredAtEpochMs)
                ).onSuccess { dao.upsertDeleteHistory(dh.copy(pendingSync = false)) }
            }

            val now = System.currentTimeMillis()
            prefs.setLastSyncEpochMs(now)
            _syncStatus.value = SyncStatus.Synced(now)
            if (prefs.preferences.first().notifSync) {
                VaultNotificationHelper.postNotification(
                    context, "SYNC", "Noir Vault Synced",
                    "End-to-end encrypted cloud sync completed.", 2001
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Cloud sync failed"
            _syncStatus.value = SyncStatus.Error(msg)
            if (notifyOnError && prefs.preferences.first().notifSync) {
                VaultNotificationHelper.postNotification(
                    context, "SYNC", "Sync Issue", msg, 2002
                )
            }
            Result.failure(e)
        }
    }

    suspend fun resolveConflict(userId: String, conflict: SyncConflict, resolution: ConflictResolution): Result<Unit> = runCatching {
        val local = dao.getItemById(userId, conflict.itemId) ?: error("Local item missing")
        val remoteItem = remote.fetchPersonalItems(userId).getOrThrow().firstOrNull { it.id == conflict.itemId }
        when (resolution) {
            ConflictResolution.KEEP_LOCAL -> {
                dao.upsertItem(local.copy(version = maxOf(local.version, conflict.cloudVersion) + 1, pendingSync = true))
            }
            ConflictResolution.KEEP_CLOUD -> {
                if (remoteItem != null) {
                    dao.upsertItem(
                        local.copy(
                            vaultId = remoteItem.vaultId,
                            category = remoteItem.category,
                            encryptedPayload = remoteItem.encryptedPayload,
                            payloadIv = remoteItem.payloadIv,
                            favorite = remoteItem.favorite,
                            trashed = remoteItem.trashed,
                            version = remoteItem.version,
                            pendingSync = false
                        )
                    )
                }
            }
            ConflictResolution.KEEP_BOTH -> {
                if (remoteItem != null) {
                    val copyId = "it_${UUID.randomUUID().toString().replace("-", "").take(18)}"
                    dao.upsertItem(local.copy(id = copyId, version = 1L, pendingSync = true))
                    dao.upsertItem(
                        local.copy(
                            encryptedPayload = remoteItem.encryptedPayload,
                            payloadIv = remoteItem.payloadIv,
                            version = remoteItem.version,
                            pendingSync = false
                        )
                    )
                }
            }
        }
        _conflicts.value = _conflicts.value.filterNot { it.itemId == conflict.itemId }
        syncNow(userId, notifyOnError = false)
    }

    suspend fun revokeRemoteSession(userId: String, sessionId: String): Result<Unit> {
        val res = remote.revokeDeviceSession(userId, sessionId)
        if (res.isSuccess) {
            sessionStore.recordSecurityLog(userId, "SESSION_REVOKED", "Remote device session signed out")
        }
        return res
    }

    suspend fun wipeAllAccountData(userId: String): Result<Unit> = runCatching {
        remote.deleteAllUserCloudData(userId).getOrThrow()
        dao.wipeItems(userId)
        dao.wipeVaults(userId)
        dao.wipeTags(userId)
        dao.wipeDeleteHistory(userId)
        dao.wipeSecurityLogs(userId)
        dao.wipeConfig(userId)
        sessionStore.enableBiometricUnlock(false)
        sessionStore.lockVault()
    }
}
