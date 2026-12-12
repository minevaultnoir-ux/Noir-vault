package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_vault_config")
data class UserVaultConfigEntity(
    @PrimaryKey val userId: String,
    val email: String,
    val displayName: String,
    val kdfSalt: String,
    val kdfIterations: Int,
    val wrappedDek: String,
    val wrappedDekIv: String,
    val verifierHash: String,
    val recoveryWrappedDek: String?,
    val recoveryWrappedDekIv: String?,
    val recoveryKeyHash: String?,
    val ecdhPublicKey: String,
    val encryptedEcdhPrivateKey: String,
    val ecdhPrivateKeyIv: String,
    val recoveryEmail: String?,
    val recoveryPhone: String?,
    val recoveryKeySaved: Boolean,
    val autoSync: Boolean,
    val trashRetentionDays: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "personal_vaults")
data class PersonalVaultEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val iconName: String,
    val accentHex: String,
    val wrappedVaultKey: String,
    val vaultKeyIv: String,
    val locked: Boolean,
    val defaultVault: Boolean,
    val sortOrder: Int,
    val version: Long,
    val pendingSync: Boolean,
    val deletedLocally: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "encrypted_vault_items")
data class EncryptedVaultItemEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val vaultId: String,
    val category: String,
    val encryptedPayload: String,
    val payloadIv: String,
    val favorite: Boolean,
    val trashed: Boolean,
    val trashedAtEpochMs: Long?,
    val lastAccessedEpochMs: Long,
    val version: Long,
    val pendingSync: Boolean,
    val deletedLocally: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "vault_tags")
data class VaultTagEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val colorHex: String,
    val pendingSync: Boolean,
    val deletedLocally: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "delete_history")
data class DeleteHistoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val itemName: String,
    val category: String,
    val deletionType: String,
    val deletedAtEpochMs: Long,
    val restoredAtEpochMs: Long?,
    val pendingSync: Boolean,
    val createdAtEpochMs: Long
)

@Entity(tableName = "security_activity_logs")
data class SecurityActivityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val eventType: String,
    val summary: String,
    val deviceName: String,
    val pendingSync: Boolean,
    val createdAtEpochMs: Long
)
