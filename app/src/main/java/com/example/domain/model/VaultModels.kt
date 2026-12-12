package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class VaultCategory(val displayName: String, val shortLabel: String) {
    SOCIAL_MEDIA("Social Media", "Social"),
    BANK_CARDS("Bank & Cards", "Finance"),
    PASSWORDS_LOGINS("Passwords & Logins", "Logins"),
    PERSONAL_DOCUMENTS("Personal Documents", "Documents"),
    PRIVATE_NOTES("Private Notes", "Notes"),
    EMAIL("Email", "Email"),
    WIFI("Wi-Fi", "Wi-Fi"),
    CUSTOM("Custom Category", "Custom");

    companion object {
        fun fromRaw(raw: String): VaultCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

@Serializable
enum class CustomFieldType(val label: String) {
    TEXT("Text"),
    PASSWORD("Password"),
    NUMBER("Number"),
    DATE("Date"),
    URL("URL"),
    MULTILINE("Multiline")
}

@Serializable
data class CustomField(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val type: CustomFieldType = CustomFieldType.TEXT,
    val value: String = ""
)

@Serializable
enum class AttachmentRole { FRONT, BACK, ADDITIONAL, NOTE }

@Serializable
data class VaultAttachment(
    val id: String = java.util.UUID.randomUUID().toString(),
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val base64Data: String = "",
    val role: AttachmentRole = AttachmentRole.ADDITIONAL
)

@Serializable
data class SecurityQuestionEntry(
    val question: String = "",
    val answer: String = ""
)

/**
 * Full structured payload for all 7+1 NOIR VAULT categories.
 * Serialized to JSON and encrypted with AES-256-GCM before persisting locally or syncing.
 */
@Serializable
data class VaultItemPayload(
    val title: String = "",
    val customCategoryName: String = "",
    // Social Media
    val platformName: String = "",
    val accountTitle: String = "",
    val profileUrl: String = "",
    // Bank & Cards
    val bankName: String = "",
    val accountHolderName: String = "",
    val accountType: String = "",
    val accountNumber: String = "",
    val branchName: String = "",
    val routingNumber: String = "",
    val cardType: String = "",
    val cardholderName: String = "",
    val cardNumber: String = "",
    val expirationDate: String = "",
    val cvv: String = "",
    val pin: String = "",
    val billingAddress: String = "",
    val customerSupportInfo: String = "",
    // Passwords & Logins / Shared auth fields
    val serviceName: String = "",
    val loginUrl: String = "",
    val username: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val password: String = "",
    val passwordLastChangedEpochMs: Long = System.currentTimeMillis(),
    val recoveryEmail: String = "",
    val recoveryPhone: String = "",
    val accountRecoveryInfo: String = "",
    val twoFactorInfo: String = "",
    val securityQuestions: List<SecurityQuestionEntry> = emptyList(),
    // Personal Documents
    val documentType: String = "",
    val fullName: String = "",
    val documentNumber: String = "",
    val issuingAuthority: String = "",
    val issueDate: String = "",
    val expiryDate: String = "",
    val country: String = "",
    // Private Notes
    val noteContent: String = "",
    val richTextEnabled: Boolean = true,
    // Email
    val emailProvider: String = "",
    val imapInfo: String = "",
    val smtpInfo: String = "",
    val securityInfo: String = "",
    // Wi-Fi
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    val wifiSecurityType: String = "WPA3",
    val routerUsername: String = "",
    val routerPassword: String = "",
    val routerIpAddress: String = "",
    val macAddress: String = "",
    val networkLocation: String = "",
    // Common
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val customFields: List<CustomField> = emptyList(),
    val attachments: List<VaultAttachment> = emptyList()
)

data class DecryptedVaultItem(
    val id: String,
    val vaultId: String,
    val category: VaultCategory,
    val payload: VaultItemPayload,
    val favorite: Boolean,
    val trashed: Boolean,
    val trashedAtEpochMs: Long?,
    val lastAccessedEpochMs: Long,
    val version: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val sharedVaultId: String? = null,
    val canEdit: Boolean = true,
    val canCopy: Boolean = true,
    val canShare: Boolean = true,
    val canDelete: Boolean = true,
    val canDownload: Boolean = true
) {
    val primaryTitle: String
        get() = payload.title.ifBlank {
            when (category) {
                VaultCategory.SOCIAL_MEDIA -> payload.accountTitle.ifBlank { payload.platformName }
                VaultCategory.BANK_CARDS -> payload.bankName.ifBlank { payload.cardholderName }
                VaultCategory.PASSWORDS_LOGINS -> payload.serviceName.ifBlank { payload.loginUrl }
                VaultCategory.PERSONAL_DOCUMENTS -> payload.documentType.ifBlank { payload.fullName }
                VaultCategory.PRIVATE_NOTES -> "Untitled Note"
                VaultCategory.EMAIL -> payload.accountTitle.ifBlank { payload.emailProvider.ifBlank { payload.email } }
                VaultCategory.WIFI -> payload.wifiSsid
                VaultCategory.CUSTOM -> payload.customCategoryName.ifBlank { "Custom Entry" }
            }
        }.ifBlank { "Untitled Item" }

    val primarySubtitle: String
        get() = when (category) {
            VaultCategory.SOCIAL_MEDIA -> payload.username.ifBlank { payload.email.ifBlank { payload.platformName } }
            VaultCategory.BANK_CARDS -> {
                val digits = payload.cardNumber.filter { it.isDigit() }
                if (digits.length >= 4) "${payload.cardType.ifBlank { payload.accountType }} •••• ${digits.takeLast(4)}"
                else payload.accountType.ifBlank { payload.accountHolderName }
            }
            VaultCategory.PASSWORDS_LOGINS -> payload.username.ifBlank { payload.email.ifBlank { payload.loginUrl } }
            VaultCategory.PERSONAL_DOCUMENTS -> payload.documentType.ifBlank { payload.country }
            VaultCategory.PRIVATE_NOTES -> payload.noteContent.lineSequence().firstOrNull()?.take(48).orEmpty()
            VaultCategory.EMAIL -> payload.email.ifBlank { payload.emailProvider }
            VaultCategory.WIFI -> "${payload.wifiSecurityType} • ${payload.networkLocation.ifBlank { payload.routerIpAddress }}"
            VaultCategory.CUSTOM -> payload.customCategoryName.ifBlank { "${payload.customFields.size} custom fields" }
        }

    val primarySecret: String
        get() = when (category) {
            VaultCategory.WIFI -> payload.wifiPassword
            VaultCategory.BANK_CARDS -> payload.cardNumber.ifBlank { payload.accountNumber }
            VaultCategory.PERSONAL_DOCUMENTS -> payload.documentNumber
            else -> payload.password
        }
}

data class PersonalVaultModel(
    val id: String,
    val name: String,
    val iconName: String,
    val accentHex: String,
    val wrappedVaultKey: String,
    val vaultKeyIv: String,
    val locked: Boolean,
    val defaultVault: Boolean,
    val sortOrder: Int,
    val version: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class TagModel(
    val id: String,
    val name: String,
    val colorHex: String
)

enum class DeletionType(val label: String) {
    TRASHED("Moved to Trash"),
    PERMANENT("Permanently Deleted"),
    AUTO_PURGED("Auto-Purged"),
    RESTORED("Restored")
}

data class DeleteHistoryModel(
    val id: String,
    val itemName: String,
    val category: VaultCategory,
    val deletionType: DeletionType,
    val deletedAtEpochMs: Long,
    val restoredAtEpochMs: Long?
)

data class SecurityActivityModel(
    val id: String,
    val eventType: String,
    val summary: String,
    val deviceName: String,
    val createdAtEpochMs: Long
)

data class DeviceSessionModel(
    val id: String,
    val deviceName: String,
    val deviceModel: String,
    val osVersion: String,
    val active: Boolean,
    val lastActiveEpochMs: Long,
    val isCurrentDevice: Boolean = false
)

enum class SharedVaultRole(val label: String) {
    OWNER("Owner"),
    ADMIN("Admin"),
    MEMBER("Member"),
    VIEWER("Viewer");

    companion object {
        fun fromRaw(raw: String): SharedVaultRole =
            entries.firstOrNull { it.name == raw } ?: VIEWER
    }
}

data class SharedVaultMemberModel(
    val uid: String,
    val email: String,
    val displayName: String,
    val role: SharedVaultRole,
    val wrappedVaultKey: String,
    val keyWrapIv: String,
    val senderPublicKey: String,
    val keyVersion: Int,
    val canView: Boolean,
    val canEdit: Boolean,
    val canCopy: Boolean,
    val canShare: Boolean,
    val canDelete: Boolean,
    val canDownload: Boolean
)

data class SharedVaultModel(
    val id: String,
    val name: String,
    val iconName: String,
    val accentHex: String,
    val ownerUid: String,
    val adminUids: List<String>,
    val memberUids: List<String>,
    val memberCount: Int,
    val maxMembers: Int,
    val keyVersion: Int,
    val version: Long,
    val members: List<SharedVaultMemberModel> = emptyList()
)

data class SharedVaultInviteModel(
    val id: String,
    val vaultId: String,
    val vaultName: String,
    val inviterUid: String,
    val inviterEmail: String,
    val inviteeUid: String,
    val inviteeEmail: String,
    val role: SharedVaultRole,
    val wrappedVaultKey: String,
    val keyWrapIv: String,
    val senderPublicKey: String,
    val keyVersion: Int,
    val status: String,
    val createdAtEpochMs: Long
)

data class SharedVaultLogModel(
    val id: String,
    val vaultId: String,
    val actorUid: String,
    val actorEmail: String,
    val action: String,
    val targetName: String,
    val createdAtEpochMs: Long
)

data class SecureShareModel(
    val id: String,
    val ownerUid: String,
    val ownerEmail: String,
    val recipientUid: String?,
    val recipientEmail: String?,
    val title: String,
    val itemCount: Int,
    val encryptedBundle: String,
    val bundleIv: String,
    val wrappedShareKey: String,
    val shareKeyIv: String,
    val senderPublicKey: String,
    val viewOnly: Boolean,
    val allowCopy: Boolean,
    val allowDownload: Boolean,
    val includeAttachments: Boolean,
    val passwordProtected: Boolean,
    val passcodeHash: String?,
    val oneTime: Boolean,
    val accessCount: Int,
    val maxAccessCount: Int,
    val expiresAtEpochMs: Long,
    val revoked: Boolean,
    val createdAtEpochMs: Long
)

enum class EmergencyScope(val label: String) {
    SELECTED_ITEMS("Selected Items Only"),
    FULL_VAULT("Full Vault Access");

    companion object {
        fun fromRaw(raw: String): EmergencyScope =
            entries.firstOrNull { it.name == raw } ?: SELECTED_ITEMS
    }
}

data class EmergencyGrantModel(
    val id: String,
    val ownerUid: String,
    val ownerEmail: String,
    val contactUid: String,
    val contactEmail: String,
    val contactVerified: Boolean,
    val scope: EmergencyScope,
    val vaultId: String,
    val selectedItemIds: List<String>,
    val waitingPeriodHours: Int,
    val encryptedEmergencyBundle: String,
    val bundleIv: String,
    val wrappedEmergencyKey: String,
    val keyWrapIv: String,
    val senderPublicKey: String,
    val status: String,
    val requestedAtEpochMs: Long?,
    val unlockEligibleAtEpochMs: Long?,
    val respondedAtEpochMs: Long?,
    val createdAtEpochMs: Long
)

enum class VaultSortOption(val label: String) {
    RECENTLY_ADDED("Recently added"),
    OLDEST_FIRST("Oldest first"),
    ALPHABETICAL_AZ("Alphabetical A–Z"),
    ALPHABETICAL_ZA("Alphabetical Z–A"),
    RECENTLY_MODIFIED("Recently modified"),
    OLDEST_MODIFIED("Oldest modified"),
    RECENTLY_ACCESSED("Recently accessed"),
    CATEGORY("Category"),
    FAVORITES_FIRST("Favorites first")
}

data class VaultFilterState(
    val searchQuery: String = "",
    val category: VaultCategory? = null,
    val favoritesOnly: Boolean = false,
    val recentlyAddedOnly: Boolean = false,
    val recentlyAccessedOnly: Boolean = false,
    val sharedOnly: Boolean = false,
    val modifiedRecentlyOnly: Boolean = false,
    val tag: String? = null
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            category,
            if (favoritesOnly) true else null,
            if (recentlyAddedOnly) true else null,
            if (recentlyAccessedOnly) true else null,
            if (sharedOnly) true else null,
            if (modifiedRecentlyOnly) true else null,
            tag
        ).size
}

data class DuplicateGroup(
    val keyLabel: String,
    val items: List<DecryptedVaultItem>
)

data class SecurityAuditReport(
    val healthScore: Int = 100,
    val weakItems: List<DecryptedVaultItem> = emptyList(),
    val reusedGroups: List<List<DecryptedVaultItem>> = emptyList(),
    val oldPasswordItems: List<DecryptedVaultItem> = emptyList(),
    val incompleteSecurityItems: List<DecryptedVaultItem> = emptyList(),
    val compromisedItemIds: Map<String, Int> = emptyMap(),
    val duplicateGroups: List<DuplicateGroup> = emptyList()
)

data class SyncConflict(
    val itemId: String,
    val localTitle: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long,
    val localVersion: Long,
    val cloudVersion: Long
)

enum class ConflictResolution { KEEP_LOCAL, KEEP_CLOUD, KEEP_BOTH }

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val epochMs: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}
