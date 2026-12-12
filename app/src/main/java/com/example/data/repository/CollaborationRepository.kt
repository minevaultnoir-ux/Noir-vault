package com.example.data.repository

import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.remote.FsEmergencyGrant
import com.example.data.remote.FsSecureShare
import com.example.data.remote.FsSharedVault
import com.example.data.remote.FsSharedVaultInvite
import com.example.data.remote.FsSharedVaultItem
import com.example.data.remote.FsSharedVaultLog
import com.example.data.remote.FsSharedVaultMember
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.EmergencyGrantModel
import com.example.domain.model.EmergencyScope
import com.example.domain.model.SecureShareModel
import com.example.domain.model.SharedVaultInviteModel
import com.example.domain.model.SharedVaultLogModel
import com.example.domain.model.SharedVaultMemberModel
import com.example.domain.model.SharedVaultModel
import com.example.domain.model.SharedVaultRole
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultItemPayload
import com.example.security.EncryptedBlob
import com.example.security.VaultCryptoManager
import com.example.security.WrappedKeyEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SharedBundleEntry(
    val title: String,
    val category: String,
    val payload: VaultItemPayload
)

@Serializable
data class DecryptedShareBundle(
    val title: String,
    val entries: List<SharedBundleEntry>
)

class CollaborationRepository(
    private val remote: FirestoreSyncDataSource,
    private val sessionStore: VaultSessionStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // --- Shared Vaults (2-10 Members) ---

    fun observeSharedVaults(userId: String): Flow<List<SharedVaultModel>> =
        remote.observeSharedVaults(userId).map { list ->
            list.map { v ->
                SharedVaultModel(
                    id = v.id,
                    name = v.name,
                    iconName = v.iconName,
                    accentHex = v.accentHex,
                    ownerUid = v.ownerUid,
                    adminUids = v.adminUids,
                    memberUids = v.memberUids,
                    memberCount = v.memberCount.toInt(),
                    maxMembers = v.maxMembers.toInt(),
                    keyVersion = v.keyVersion.toInt(),
                    version = v.version
                )
            }
        }

    fun observeSharedVaultMembers(vaultId: String): Flow<List<SharedVaultMemberModel>> =
        remote.observeSharedVaultMembers(vaultId).map { list ->
            list.map { m ->
                SharedVaultMemberModel(
                    uid = m.uid,
                    email = m.email,
                    displayName = m.displayName,
                    role = SharedVaultRole.fromRaw(m.role),
                    wrappedVaultKey = m.wrappedVaultKey,
                    keyWrapIv = m.keyWrapIv,
                    senderPublicKey = m.senderPublicKey,
                    keyVersion = m.keyVersion.toInt(),
                    canView = m.canView,
                    canEdit = m.canEdit,
                    canCopy = m.canCopy,
                    canShare = m.canShare,
                    canDelete = m.canDelete,
                    canDownload = m.canDownload
                )
            }
        }

    fun observeSharedVaultItems(
        vaultId: String,
        currentUserId: String
    ): Flow<List<DecryptedVaultItem>> =
        combine(
            remote.observeSharedVaultItems(vaultId),
            remote.observeSharedVaultMembers(vaultId)
        ) { fsItems, members ->
            val myMember = members.firstOrNull { it.uid == currentUserId } ?: return@combine emptyList()
            if (!myMember.canView) return@combine emptyList()
            val svk = resolveSharedVaultKey(vaultId, myMember) ?: return@combine emptyList()

            fsItems.filter { !it.trashed }.mapNotNull { item ->
                val payload = runCatching {
                    val plain = VaultCryptoManager.decryptString(
                        EncryptedBlob(item.encryptedPayload, item.payloadIv),
                        svk
                    )
                    json.decodeFromString<VaultItemPayload>(plain)
                }.getOrNull() ?: return@mapNotNull null

                DecryptedVaultItem(
                    id = item.id,
                    vaultId = vaultId,
                    category = VaultCategory.fromRaw(item.category),
                    payload = payload,
                    favorite = false,
                    trashed = item.trashed,
                    trashedAtEpochMs = null,
                    lastAccessedEpochMs = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    version = item.version,
                    createdAtEpochMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtEpochMs = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    sharedVaultId = vaultId,
                    canEdit = myMember.canEdit || currentUserId == item.ownerUid,
                    canCopy = myMember.canCopy,
                    canShare = myMember.canShare,
                    canDelete = myMember.canDelete || currentUserId == item.ownerUid,
                    canDownload = myMember.canDownload
                )
            }
        }.flowOn(Dispatchers.Default)

    private fun resolveSharedVaultKey(vaultId: String, member: FsSharedVaultMember): ByteArray? {
        sessionStore.getSharedVaultKey(vaultId)?.let { return it }
        return runCatching {
            val (_, priv) = sessionStore.requireEcdhKeys()
            val svk = VaultCryptoManager.unwrapKeyFromSender(
                WrappedKeyEnvelope(member.wrappedVaultKey, member.keyWrapIv, member.senderPublicKey),
                priv
            )
            sessionStore.putSharedVaultKey(vaultId, svk)
            svk
        }.getOrNull()
    }

    fun observeSharedVaultLogs(vaultId: String): Flow<List<SharedVaultLogModel>> =
        remote.observeSharedVaultLogs(vaultId).map { list ->
            list.map { l ->
                SharedVaultLogModel(
                    id = l.id,
                    vaultId = l.vaultId,
                    actorUid = l.actorUid,
                    actorEmail = l.actorEmail,
                    action = l.action,
                    targetName = l.targetName,
                    createdAtEpochMs = l.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.createdAtEpochMs }
        }

    fun observeIncomingInvites(userId: String): Flow<List<SharedVaultInviteModel>> =
        remote.observeIncomingSharedInvites(userId).map { list ->
            list.filter { it.status == "PENDING" }.map { inv ->
                SharedVaultInviteModel(
                    id = inv.id,
                    vaultId = inv.vaultId,
                    vaultName = inv.vaultName,
                    inviterUid = inv.inviterUid,
                    inviterEmail = inv.inviterEmail,
                    inviteeUid = inv.inviteeUid,
                    inviteeEmail = inv.inviteeEmail,
                    role = SharedVaultRole.fromRaw(inv.role),
                    wrappedVaultKey = inv.wrappedVaultKey,
                    keyWrapIv = inv.keyWrapIv,
                    senderPublicKey = inv.senderPublicKey,
                    keyVersion = inv.keyVersion.toInt(),
                    status = inv.status,
                    createdAtEpochMs = inv.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
        }

    suspend fun createSharedVault(
        ownerUid: String,
        ownerEmail: String,
        ownerDisplayName: String,
        name: String,
        maxMembers: Int = 10,
        accentHex: String = "#2FD388"
    ): Result<String> = runCatching {
        val (pub, priv) = sessionStore.requireEcdhKeys()
        val svk = VaultCryptoManager.generateRandomBytes(32)
        val envelope = VaultCryptoManager.wrapKeyForRecipient(svk, priv, pub, pub)
        val vaultId = "sv_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val vault = FsSharedVault(
            id = vaultId,
            name = name.trim().take(80),
            iconName = "group",
            accentHex = accentHex,
            ownerUid = ownerUid,
            adminUids = emptyList(),
            memberUids = listOf(ownerUid),
            memberCount = 1L,
            maxMembers = maxMembers.coerceIn(2, 10).toLong(),
            keyVersion = 1L,
            version = 1L
        )
        val ownerMember = FsSharedVaultMember(
            id = ownerUid,
            uid = ownerUid,
            email = ownerEmail,
            displayName = ownerDisplayName.ifBlank { ownerEmail.substringBefore("@") },
            role = "OWNER",
            wrappedVaultKey = envelope.wrappedKeyBase64,
            keyWrapIv = envelope.ivBase64,
            senderPublicKey = pub,
            keyVersion = 1L,
            canView = true,
            canEdit = true,
            canCopy = true,
            canShare = true,
            canDelete = true,
            canDownload = true,
            ownerUid = ownerUid,
            memberUids = listOf(ownerUid)
        )
        remote.createSharedVault(vault, ownerMember).getOrThrow()
        sessionStore.putSharedVaultKey(vaultId, svk)
        remote.addSharedVaultLog(
            vaultId,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vaultId,
                actorUid = ownerUid,
                actorEmail = ownerEmail,
                action = "VAULT_CREATED",
                targetName = name.take(128),
                memberUids = listOf(ownerUid)
            )
        )
        vaultId
    }

    suspend fun inviteMemberToSharedVault(
        vault: SharedVaultModel,
        inviterUid: String,
        inviterEmail: String,
        inviteeEmail: String,
        role: SharedVaultRole
    ): Result<Unit> = runCatching {
        require(vault.memberCount < vault.maxMembers) {
            "Shared vault reached member limit (${vault.maxMembers}/10)."
        }
        require(role != SharedVaultRole.OWNER) { "Invite role cannot be Owner." }
        val directoryEntry = remote.lookupUserByEmail(inviteeEmail).getOrThrow()
            ?: error("No Noir Vault user registered with '$inviteeEmail'. They must sign in and initialize their vault first.")
        require(directoryEntry.uid !in vault.memberUids) { "User is already a member of this shared vault." }

        val (pub, priv) = sessionStore.requireEcdhKeys()
        val svk = sessionStore.getSharedVaultKey(vault.id) ?: error("Shared vault key not unlocked.")
        val wrapped = VaultCryptoManager.wrapKeyForRecipient(
            keyToWrap = svk,
            senderPrivateKeyBytes = priv,
            senderPublicKeyBase64 = pub,
            recipientPublicKeyBase64 = directoryEntry.ecdhPublicKey
        )
        val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        remote.createSharedVaultInvite(
            FsSharedVaultInvite(
                id = inviteId,
                vaultId = vault.id,
                vaultName = vault.name,
                inviterUid = inviterUid,
                inviterEmail = inviterEmail,
                inviteeUid = directoryEntry.uid,
                inviteeEmail = directoryEntry.email,
                role = role.name,
                wrappedVaultKey = wrapped.wrappedKeyBase64,
                keyWrapIv = wrapped.ivBase64,
                senderPublicKey = pub,
                keyVersion = vault.keyVersion.toLong(),
                status = "PENDING"
            )
        ).getOrThrow()

        remote.addSharedVaultLog(
            vault.id,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vault.id,
                actorUid = inviterUid,
                actorEmail = inviterEmail,
                action = "MEMBER_INVITED",
                targetName = directoryEntry.email,
                memberUids = vault.memberUids
            )
        )
    }

    suspend fun respondToInvite(
        invite: SharedVaultInviteModel,
        accept: Boolean,
        displayName: String
    ): Result<Unit> {
        val fsInvite = FsSharedVaultInvite(
            id = invite.id,
            vaultId = invite.vaultId,
            vaultName = invite.vaultName,
            inviterUid = invite.inviterUid,
            inviterEmail = invite.inviterEmail,
            inviteeUid = invite.inviteeUid,
            inviteeEmail = invite.inviteeEmail,
            role = invite.role.name,
            wrappedVaultKey = invite.wrappedVaultKey,
            keyWrapIv = invite.keyWrapIv,
            senderPublicKey = invite.senderPublicKey,
            keyVersion = invite.keyVersion.toLong(),
            status = invite.status
        )
        return remote.respondToSharedInvite(fsInvite, accept, displayName)
    }

    suspend fun saveSharedItem(
        vault: SharedVaultModel,
        members: List<SharedVaultMemberModel>,
        currentUserId: String,
        currentUserEmail: String,
        itemId: String?,
        category: VaultCategory,
        payload: VaultItemPayload
    ): Result<Unit> = runCatching {
        val svk = sessionStore.getSharedVaultKey(vault.id) ?: error("Shared vault key unavailable.")
        val serialized = json.encodeToString(payload)
        val encrypted = VaultCryptoManager.encryptString(serialized, svk)
        val editableUids = members.filter { it.canEdit || it.uid == vault.ownerUid }.map { it.uid }
        val deletableUids = members.filter { it.canDelete || it.uid == vault.ownerUid }.map { it.uid }
        val id = itemId ?: "svi_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        remote.upsertSharedVaultItem(
            vault.id,
            FsSharedVaultItem(
                id = id,
                vaultId = vault.id,
                category = category.name,
                encryptedPayload = encrypted.ciphertextBase64,
                payloadIv = encrypted.ivBase64,
                keyVersion = vault.keyVersion.toLong(),
                version = System.currentTimeMillis(),
                createdByUid = currentUserId,
                updatedByUid = currentUserId,
                ownerUid = vault.ownerUid,
                memberUids = vault.memberUids,
                editableUids = editableUids,
                deletableUids = deletableUids,
                trashed = false
            )
        ).getOrThrow()

        remote.addSharedVaultLog(
            vault.id,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vault.id,
                actorUid = currentUserId,
                actorEmail = currentUserEmail,
                action = if (itemId == null) "ITEM_ADDED" else "ITEM_UPDATED",
                targetName = payload.title.ifBlank { category.displayName },
                memberUids = vault.memberUids
            )
        )
    }

    suspend fun deleteSharedItem(
        vault: SharedVaultModel,
        actorUid: String,
        actorEmail: String,
        item: DecryptedVaultItem
    ): Result<Unit> = runCatching {
        remote.deleteSharedVaultItem(vault.id, item.id).getOrThrow()
        remote.addSharedVaultLog(
            vault.id,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vault.id,
                actorUid = actorUid,
                actorEmail = actorEmail,
                action = "ITEM_DELETED",
                targetName = item.primaryTitle,
                memberUids = vault.memberUids
            )
        )
    }

    suspend fun updateMemberPermissions(
        vault: SharedVaultModel,
        actorUid: String,
        actorEmail: String,
        member: SharedVaultMemberModel
    ): Result<Unit> = runCatching {
        val newAdmins = if (member.role == SharedVaultRole.ADMIN) {
            (vault.adminUids + member.uid).distinct()
        } else {
            vault.adminUids.filter { it != member.uid }
        }
        remote.updateSharedMemberPermissions(
            vault.id,
            FsSharedVaultMember(
                id = member.uid,
                uid = member.uid,
                email = member.email,
                displayName = member.displayName,
                role = member.role.name,
                wrappedVaultKey = member.wrappedVaultKey,
                keyWrapIv = member.keyWrapIv,
                senderPublicKey = member.senderPublicKey,
                keyVersion = member.keyVersion.toLong(),
                canView = member.canView,
                canEdit = member.canEdit,
                canCopy = member.canCopy,
                canShare = member.canShare,
                canDelete = member.canDelete,
                canDownload = member.canDownload,
                ownerUid = vault.ownerUid,
                memberUids = vault.memberUids
            ),
            newAdmins
        ).getOrThrow()

        remote.addSharedVaultLog(
            vault.id,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vault.id,
                actorUid = actorUid,
                actorEmail = actorEmail,
                action = "PERMISSIONS_UPDATED",
                targetName = "${member.email} (${member.role.label})",
                memberUids = vault.memberUids
            )
        )
    }

    /**
     * Revoking a member rotates the Shared Vault Key (SVK) and re-encrypts active items
     * so the revoked member loses cryptographic access to future updates.
     */
    suspend fun revokeOrLeaveSharedVault(
        vault: SharedVaultModel,
        actorUid: String,
        actorEmail: String,
        targetUid: String,
        members: List<SharedVaultMemberModel>,
        currentItems: List<DecryptedVaultItem>
    ): Result<Unit> = runCatching {
        val fsVault = FsSharedVault(
            id = vault.id,
            name = vault.name,
            iconName = vault.iconName,
            accentHex = vault.accentHex,
            ownerUid = vault.ownerUid,
            adminUids = vault.adminUids,
            memberUids = vault.memberUids,
            memberCount = vault.memberCount.toLong(),
            maxMembers = vault.maxMembers.toLong(),
            keyVersion = vault.keyVersion.toLong(),
            version = vault.version
        )

        val isSelfLeave = actorUid == targetUid
        if (isSelfLeave) {
            remote.removeMemberOrLeaveSharedVault(fsVault, targetUid, null, null, null).getOrThrow()
            sessionStore.putSharedVaultKey(vault.id, ByteArray(32))
            return@runCatching
        }

        val (pub, priv) = sessionStore.requireEcdhKeys()
        val newSvk = VaultCryptoManager.generateRandomBytes(32)
        val newKeyVersion = vault.keyVersion + 1L
        val remainingMembers = members.filter { it.uid != targetUid }
        val fsMembersUpdated = mutableListOf<FsSharedVaultMember>()

        for (m in remainingMembers) {
            val dir = remote.lookupUserByEmail(m.email).getOrNull()
            val targetPub = dir?.ecdhPublicKey ?: pub
            val wrapped = VaultCryptoManager.wrapKeyForRecipient(newSvk, priv, pub, targetPub)
            fsMembersUpdated += FsSharedVaultMember(
                id = m.uid,
                uid = m.uid,
                email = m.email,
                displayName = m.displayName,
                role = m.role.name,
                wrappedVaultKey = wrapped.wrappedKeyBase64,
                keyWrapIv = wrapped.ivBase64,
                senderPublicKey = pub,
                keyVersion = newKeyVersion,
                canView = m.canView,
                canEdit = m.canEdit,
                canCopy = m.canCopy,
                canShare = m.canShare,
                canDelete = m.canDelete,
                canDownload = m.canDownload,
                ownerUid = vault.ownerUid,
                memberUids = remainingMembers.map { it.uid }
            )
        }

        val editableUids = remainingMembers.filter { it.canEdit || it.uid == vault.ownerUid }.map { it.uid }
        val deletableUids = remainingMembers.filter { it.canDelete || it.uid == vault.ownerUid }.map { it.uid }
        val fsItemsUpdated = currentItems.map { item ->
            val enc = VaultCryptoManager.encryptString(json.encodeToString(item.payload), newSvk)
            FsSharedVaultItem(
                id = item.id,
                vaultId = vault.id,
                category = item.category.name,
                encryptedPayload = enc.ciphertextBase64,
                payloadIv = enc.ivBase64,
                keyVersion = newKeyVersion,
                version = item.version + 1L,
                createdByUid = actorUid,
                updatedByUid = actorUid,
                ownerUid = vault.ownerUid,
                memberUids = remainingMembers.map { it.uid },
                editableUids = editableUids,
                deletableUids = deletableUids,
                trashed = false
            )
        }

        remote.removeMemberOrLeaveSharedVault(fsVault, targetUid, newKeyVersion, fsMembersUpdated, fsItemsUpdated)
            .getOrThrow()
        sessionStore.putSharedVaultKey(vault.id, newSvk)
        remote.addSharedVaultLog(
            vault.id,
            FsSharedVaultLog(
                id = "svl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                vaultId = vault.id,
                actorUid = actorUid,
                actorEmail = actorEmail,
                action = "ACCESS_REVOKED_KEY_ROTATED",
                targetName = targetUid,
                memberUids = remainingMembers.map { it.uid }
            )
        )
    }

    suspend fun transferOwnership(vault: SharedVaultModel, newOwnerUid: String): Result<Unit> {
        val fsVault = FsSharedVault(
            id = vault.id,
            name = vault.name,
            iconName = vault.iconName,
            accentHex = vault.accentHex,
            ownerUid = vault.ownerUid,
            adminUids = vault.adminUids,
            memberUids = vault.memberUids,
            memberCount = vault.memberCount.toLong(),
            maxMembers = vault.maxMembers.toLong(),
            keyVersion = vault.keyVersion.toLong(),
            version = vault.version
        )
        return remote.transferSharedVaultOwnership(fsVault, newOwnerUid)
    }

    suspend fun deleteSharedVault(vaultId: String): Result<Unit> = remote.deleteSharedVault(vaultId)

    // --- Secure Sharing ---

    fun observeOwnedShares(userId: String): Flow<List<SecureShareModel>> =
        remote.observeOwnedShares(userId).map { list -> list.map { it.toDomain() }.sortedByDescending { it.createdAtEpochMs } }

    fun observeReceivedShares(userId: String): Flow<List<SecureShareModel>> =
        remote.observeReceivedShares(userId).map { list -> list.map { it.toDomain() }.sortedByDescending { it.createdAtEpochMs } }

    suspend fun createSecureShare(
        ownerUid: String,
        ownerEmail: String,
        recipientEmail: String?,
        title: String,
        items: List<DecryptedVaultItem>,
        includeAttachments: Boolean,
        viewOnly: Boolean,
        allowCopy: Boolean,
        allowDownload: Boolean,
        expiryHours: Int,
        oneTime: Boolean,
        sharePasscode: String?
    ): Result<String> = runCatching {
        require(items.isNotEmpty()) { "Select at least one item to share." }
        val (pub, priv) = sessionStore.requireEcdhKeys()

        val entries = items.map { item ->
            val sanitizedPayload = if (includeAttachments) item.payload else item.payload.copy(attachments = emptyList())
            SharedBundleEntry(item.primaryTitle, item.category.name, sanitizedPayload)
        }
        var recipientUid: String? = null
        var recipientPub = pub
        if (!recipientEmail.isNullOrBlank()) {
            val dir = remote.lookupUserByEmail(recipientEmail).getOrThrow()
                ?: error("Recipient '$recipientEmail' is not registered in Noir Vault directory.")
            recipientUid = dir.uid
            recipientPub = dir.ecdhPublicKey
        }
        val (encryptedBundle, wrappedKey) = withContext(Dispatchers.Default) {
            val bundleJson = json.encodeToString(DecryptedShareBundle(title, entries))
            val shareKey = VaultCryptoManager.generateRandomBytes(32)
            val encBundle = VaultCryptoManager.encryptString(bundleJson, shareKey)
            val wrapped = if (!sharePasscode.isNullOrBlank()) {
                val salt = VaultCryptoManager.sha256Hex("noir-share-salt:$ownerUid")
                    .take(16).toByteArray()
                val kek = VaultCryptoManager.derivePbkdf2Sha256(sharePasscode.toCharArray(), salt, 40_000)
                val enc = VaultCryptoManager.encryptAesGcm(shareKey, kek)
                kek.fill(0)
                WrappedKeyEnvelope(enc.ciphertextBase64, enc.ivBase64, pub)
            } else {
                VaultCryptoManager.wrapKeyForRecipient(shareKey, priv, pub, recipientPub)
            }
            encBundle to wrapped
        }

        val shareId = "sh_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val expiresAt = System.currentTimeMillis() + expiryHours.coerceIn(1, 720) * 3600_000L
        remote.createSecureShare(
            FsSecureShare(
                id = shareId,
                ownerUid = ownerUid,
                ownerEmail = ownerEmail,
                recipientUid = recipientUid,
                recipientEmail = recipientEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() },
                title = title.take(128),
                itemCount = items.size.toLong(),
                encryptedBundle = encryptedBundle.ciphertextBase64,
                bundleIv = encryptedBundle.ivBase64,
                wrappedShareKey = wrappedKey.wrappedKeyBase64,
                shareKeyIv = wrappedKey.ivBase64,
                senderPublicKey = pub,
                viewOnly = viewOnly,
                allowCopy = if (viewOnly) false else allowCopy,
                allowDownload = if (viewOnly) false else allowDownload,
                includeAttachments = includeAttachments,
                passwordProtected = !sharePasscode.isNullOrBlank(),
                passcodeHash = sharePasscode?.takeIf { it.isNotBlank() }?.let { VaultCryptoManager.sha256Hex(it) },
                oneTime = oneTime,
                accessCount = 0L,
                maxAccessCount = if (oneTime) 1L else 50L,
                expiresAtEpochMs = expiresAt,
                revoked = false
            )
        ).getOrThrow()
        shareId
    }

    suspend fun openSecureShare(shareId: String, passcode: String?): Result<Pair<SecureShareModel, DecryptedShareBundle>> = runCatching {
        val fsShare = remote.getSecureShareById(shareId).getOrThrow() ?: error("Secure share not found.")
        val share = fsShare.toDomain()
        require(!share.revoked) { "This secure share has been revoked by the owner." }
        require(System.currentTimeMillis() <= share.expiresAtEpochMs) { "This secure share has expired." }
        require(share.accessCount < share.maxAccessCount) { "One-time access limit already reached." }

        val bundle = withContext(Dispatchers.Default) {
            val shareKey = if (share.passwordProtected) {
                val pass = passcode?.takeIf { it.isNotBlank() } ?: error("Passcode required.")
                val expectedHash = share.passcodeHash
                if (expectedHash != null && VaultCryptoManager.sha256Hex(pass) != expectedHash) {
                    error("Incorrect share passcode.")
                }
                val salt = VaultCryptoManager.sha256Hex("noir-share-salt:${share.ownerUid}").take(16).toByteArray()
                val kek = VaultCryptoManager.derivePbkdf2Sha256(pass.toCharArray(), salt, 40_000)
                try {
                    VaultCryptoManager.decryptAesGcm(EncryptedBlob(share.wrappedShareKey, share.shareKeyIv), kek)
                } finally {
                    kek.fill(0)
                }
            } else {
                val (_, priv) = sessionStore.requireEcdhKeys()
                VaultCryptoManager.unwrapKeyFromSender(
                    WrappedKeyEnvelope(share.wrappedShareKey, share.shareKeyIv, share.senderPublicKey),
                    priv
                )
            }

            val bundleJson = VaultCryptoManager.decryptString(
                EncryptedBlob(share.encryptedBundle, share.bundleIv),
                shareKey
            )
            json.decodeFromString<DecryptedShareBundle>(bundleJson)
        }
        remote.incrementShareAccessCount(share.id, share.accessCount.toLong())
        share to bundle
    }

    suspend fun revokeSecureShare(shareId: String): Result<Unit> = remote.revokeSecureShare(shareId)

    // --- Emergency Access ---

    fun observeOwnedEmergencyGrants(userId: String): Flow<List<EmergencyGrantModel>> =
        remote.observeOwnedEmergencyGrants(userId).map { list -> list.map { it.toDomain() } }

    fun observeIncomingEmergencyGrants(userId: String): Flow<List<EmergencyGrantModel>> =
        remote.observeIncomingEmergencyGrants(userId).map { list -> list.map { it.toDomain() } }

    suspend fun createEmergencyGrant(
        ownerUid: String,
        ownerEmail: String,
        contactEmail: String,
        scope: EmergencyScope,
        vaultId: String,
        selectedItems: List<DecryptedVaultItem>,
        waitingPeriodHours: Int
    ): Result<Unit> = runCatching {
        val contact = remote.lookupUserByEmail(contactEmail).getOrThrow()
            ?: error("Contact '$contactEmail' must sign in to Noir Vault to register their public key.")
        require(contact.uid != ownerUid) { "Cannot designate yourself as an emergency contact." }
        require(selectedItems.isNotEmpty()) { "No items available for emergency scope." }

        val (pub, priv) = sessionStore.requireEcdhKeys()
        val bundleEntries = selectedItems.map { SharedBundleEntry(it.primaryTitle, it.category.name, it.payload) }
        val bundleJson = json.encodeToString(DecryptedShareBundle("Emergency Access Bundle", bundleEntries))
        val emergKey = VaultCryptoManager.generateRandomBytes(32)
        val encBundle = VaultCryptoManager.encryptString(bundleJson, emergKey)
        val wrapped = VaultCryptoManager.wrapKeyForRecipient(emergKey, priv, pub, contact.ecdhPublicKey)

        remote.createEmergencyGrant(
            FsEmergencyGrant(
                id = "eg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                ownerUid = ownerUid,
                ownerEmail = ownerEmail,
                contactUid = contact.uid,
                contactEmail = contact.email,
                contactVerified = true,
                scope = scope.name,
                vaultId = vaultId,
                selectedItemIds = selectedItems.map { it.id }.take(100),
                waitingPeriodHours = waitingPeriodHours.toLong(),
                encryptedEmergencyBundle = encBundle.ciphertextBase64,
                bundleIv = encBundle.ivBase64,
                wrappedEmergencyKey = wrapped.wrappedKeyBase64,
                keyWrapIv = wrapped.ivBase64,
                senderPublicKey = pub,
                status = "ACTIVE"
            )
        ).getOrThrow()
    }

    suspend fun requestEmergencyAccess(grant: EmergencyGrantModel): Result<Unit> =
        remote.requestEmergencyAccess(grant.id, grant.waitingPeriodHours.toLong())

    suspend fun respondToEmergencyGrant(grantId: String, newStatus: String): Result<Unit> =
        remote.updateEmergencyGrantStatus(grantId, newStatus)

    suspend fun decryptEmergencyGrant(grant: EmergencyGrantModel): Result<DecryptedShareBundle> = runCatching {
        val now = System.currentTimeMillis()
        val eligible = grant.status == "APPROVED" ||
            (grant.status == "REQUESTED" && grant.unlockEligibleAtEpochMs != null && now >= grant.unlockEligibleAtEpochMs)
        require(eligible) { "Emergency access is not yet unlocked." }

        withContext(Dispatchers.Default) {
            val (_, priv) = sessionStore.requireEcdhKeys()
            val emergKey = VaultCryptoManager.unwrapKeyFromSender(
                WrappedKeyEnvelope(grant.wrappedEmergencyKey, grant.keyWrapIv, grant.senderPublicKey),
                priv
            )
            val bundleJson = VaultCryptoManager.decryptString(
                EncryptedBlob(grant.encryptedEmergencyBundle, grant.bundleIv),
                emergKey
            )
            json.decodeFromString<DecryptedShareBundle>(bundleJson)
        }
    }

    private fun FsSecureShare.toDomain() = SecureShareModel(
        id = id,
        ownerUid = ownerUid,
        ownerEmail = ownerEmail,
        recipientUid = recipientUid,
        recipientEmail = recipientEmail,
        title = title,
        itemCount = itemCount.toInt(),
        encryptedBundle = encryptedBundle,
        bundleIv = bundleIv,
        wrappedShareKey = wrappedShareKey,
        shareKeyIv = shareKeyIv,
        senderPublicKey = senderPublicKey,
        viewOnly = viewOnly,
        allowCopy = allowCopy,
        allowDownload = allowDownload,
        includeAttachments = includeAttachments,
        passwordProtected = passwordProtected,
        passcodeHash = passcodeHash,
        oneTime = oneTime,
        accessCount = accessCount.toInt(),
        maxAccessCount = maxAccessCount.toInt(),
        expiresAtEpochMs = expiresAtEpochMs,
        revoked = revoked,
        createdAtEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun FsEmergencyGrant.toDomain() = EmergencyGrantModel(
        id = id,
        ownerUid = ownerUid,
        ownerEmail = ownerEmail,
        contactUid = contactUid,
        contactEmail = contactEmail,
        contactVerified = contactVerified,
        scope = EmergencyScope.fromRaw(scope),
        vaultId = vaultId,
        selectedItemIds = selectedItemIds,
        waitingPeriodHours = waitingPeriodHours.toInt(),
        encryptedEmergencyBundle = encryptedEmergencyBundle,
        bundleIv = bundleIv,
        wrappedEmergencyKey = wrappedEmergencyKey,
        keyWrapIv = keyWrapIv,
        senderPublicKey = senderPublicKey,
        status = status,
        requestedAtEpochMs = requestedAtEpochMs,
        unlockEligibleAtEpochMs = unlockEligibleAtEpochMs,
        respondedAtEpochMs = respondedAtEpochMs,
        createdAtEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
