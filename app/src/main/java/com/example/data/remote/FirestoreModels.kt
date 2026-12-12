package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsUserVaultConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val kdfSalt: String = "",
    val kdfIterations: Long = 120_000L,
    val wrappedDek: String = "",
    val wrappedDekIv: String = "",
    val verifierHash: String = "",
    val recoveryWrappedDek: String? = null,
    val recoveryWrappedDekIv: String? = null,
    val recoveryKeyHash: String? = null,
    val ecdhPublicKey: String = "",
    val encryptedEcdhPrivateKey: String = "",
    val ecdhPrivateKeyIv: String = "",
    val recoveryEmail: String? = null,
    val recoveryPhone: String? = null,
    val recoveryKeySaved: Boolean = false,
    val autoSync: Boolean = true,
    val trashRetentionDays: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsUserDirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val ecdhPublicKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsPersonalVault(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconName: String = "shield",
    val accentHex: String = "#D4AF37",
    val wrappedVaultKey: String = "",
    val vaultKeyIv: String = "",
    val locked: Boolean = false,
    val defaultVault: Boolean = false,
    val sortOrder: Long = 0L,
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsEncryptedVaultItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val vaultId: String = "",
    val category: String = "",
    val encryptedPayload: String = "",
    val payloadIv: String = "",
    val favorite: Boolean = false,
    val trashed: Boolean = false,
    val trashedAtEpochMs: Long? = null,
    val lastAccessedEpochMs: Long? = null,
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsVaultTag(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#D4AF37",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsDeleteHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemName: String = "",
    val category: String = "",
    val deletionType: String = "TRASHED",
    val deletedAtEpochMs: Long = 0L,
    val restoredAtEpochMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSecurityActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val summary: String = "",
    val deviceName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsDeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val deviceModel: String = "",
    val osVersion: String = "",
    val active: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedVault(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconName: String = "group",
    val accentHex: String = "#2FD388",
    val ownerUid: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    val maxMembers: Long = 10L,
    val keyVersion: Long = 1L,
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedVaultMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "VIEWER",
    val wrappedVaultKey: String = "",
    val keyWrapIv: String = "",
    val senderPublicKey: String = "",
    val keyVersion: Long = 1L,
    val canView: Boolean = true,
    val canEdit: Boolean = false,
    val canCopy: Boolean = true,
    val canShare: Boolean = false,
    val canDelete: Boolean = false,
    val canDownload: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedVaultItem(
    @DocumentId val id: String = "",
    val vaultId: String = "",
    val category: String = "",
    val encryptedPayload: String = "",
    val payloadIv: String = "",
    val keyVersion: Long = 1L,
    val version: Long = 1L,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val editableUids: List<String> = emptyList(),
    val deletableUids: List<String> = emptyList(),
    val trashed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedVaultLog(
    @DocumentId val id: String = "",
    val vaultId: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedVaultInvite(
    @DocumentId val id: String = "",
    val vaultId: String = "",
    val vaultName: String = "",
    val inviterUid: String = "",
    val inviterEmail: String = "",
    val inviteeUid: String = "",
    val inviteeEmail: String = "",
    val role: String = "MEMBER",
    val wrappedVaultKey: String = "",
    val keyWrapIv: String = "",
    val senderPublicKey: String = "",
    val keyVersion: Long = 1L,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSecureShare(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val recipientUid: String? = null,
    val recipientEmail: String? = null,
    val title: String = "",
    val itemCount: Long = 1L,
    val encryptedBundle: String = "",
    val bundleIv: String = "",
    val wrappedShareKey: String = "",
    val shareKeyIv: String = "",
    val senderPublicKey: String = "",
    val viewOnly: Boolean = false,
    val allowCopy: Boolean = true,
    val allowDownload: Boolean = false,
    val includeAttachments: Boolean = false,
    val passwordProtected: Boolean = false,
    val passcodeHash: String? = null,
    val oneTime: Boolean = false,
    val accessCount: Long = 0L,
    val maxAccessCount: Long = 10L,
    val expiresAtEpochMs: Long = 0L,
    val revoked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsEmergencyGrant(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val contactUid: String = "",
    val contactEmail: String = "",
    val contactVerified: Boolean = false,
    val scope: String = "SELECTED_ITEMS",
    val vaultId: String = "",
    val selectedItemIds: List<String> = emptyList(),
    val waitingPeriodHours: Long = 48L,
    val encryptedEmergencyBundle: String = "",
    val bundleIv: String = "",
    val wrappedEmergencyKey: String = "",
    val keyWrapIv: String = "",
    val senderPublicKey: String = "",
    val status: String = "ACTIVE",
    val requestedAtEpochMs: Long? = null,
    val unlockEligibleAtEpochMs: Long? = null,
    val respondedAtEpochMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
