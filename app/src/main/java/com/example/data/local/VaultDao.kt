package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    // Root Config
    @Query("SELECT * FROM user_vault_config WHERE userId = :userId LIMIT 1")
    fun observeConfig(userId: String): Flow<UserVaultConfigEntity?>

    @Query("SELECT * FROM user_vault_config WHERE userId = :userId LIMIT 1")
    suspend fun getConfig(userId: String): UserVaultConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: UserVaultConfigEntity)

    // Personal Vaults
    @Query("SELECT * FROM personal_vaults WHERE userId = :userId AND deletedLocally = 0 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeVaults(userId: String): Flow<List<PersonalVaultEntity>>

    @Query("SELECT * FROM personal_vaults WHERE userId = :userId")
    suspend fun getAllVaultsIncludingDeleted(userId: String): List<PersonalVaultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVault(vault: PersonalVaultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaults(vaults: List<PersonalVaultEntity>)

    @Query("DELETE FROM personal_vaults WHERE id = :vaultId AND userId = :userId")
    suspend fun hardDeleteVault(userId: String, vaultId: String)

    // Encrypted Items
    @Query("SELECT * FROM encrypted_vault_items WHERE userId = :userId AND deletedLocally = 0")
    fun observeItems(userId: String): Flow<List<EncryptedVaultItemEntity>>

    @Query("SELECT * FROM encrypted_vault_items WHERE userId = :userId")
    suspend fun getAllItemsIncludingDeleted(userId: String): List<EncryptedVaultItemEntity>

    @Query("SELECT * FROM encrypted_vault_items WHERE id = :itemId AND userId = :userId LIMIT 1")
    suspend fun getItemById(userId: String, itemId: String): EncryptedVaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: EncryptedVaultItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<EncryptedVaultItemEntity>)

    @Query("DELETE FROM encrypted_vault_items WHERE id = :itemId AND userId = :userId")
    suspend fun hardDeleteItem(userId: String, itemId: String)

    @Query("DELETE FROM encrypted_vault_items WHERE vaultId = :vaultId AND userId = :userId")
    suspend fun hardDeleteItemsInVault(userId: String, vaultId: String)

    // Tags
    @Query("SELECT * FROM vault_tags WHERE userId = :userId AND deletedLocally = 0 ORDER BY name ASC")
    fun observeTags(userId: String): Flow<List<VaultTagEntity>>

    @Query("SELECT * FROM vault_tags WHERE userId = :userId")
    suspend fun getAllTagsIncludingDeleted(userId: String): List<VaultTagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: VaultTagEntity)

    @Query("DELETE FROM vault_tags WHERE id = :tagId AND userId = :userId")
    suspend fun hardDeleteTag(userId: String, tagId: String)

    // Delete History
    @Query("SELECT * FROM delete_history WHERE userId = :userId ORDER BY deletedAtEpochMs DESC")
    fun observeDeleteHistory(userId: String): Flow<List<DeleteHistoryEntity>>

    @Query("SELECT * FROM delete_history WHERE userId = :userId AND pendingSync = 1")
    suspend fun getPendingDeleteHistory(userId: String): List<DeleteHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeleteHistory(entry: DeleteHistoryEntity)

    // Security Activity Logs
    @Query("SELECT * FROM security_activity_logs WHERE userId = :userId ORDER BY createdAtEpochMs DESC LIMIT 200")
    fun observeSecurityLogs(userId: String): Flow<List<SecurityActivityEntity>>

    @Query("SELECT * FROM security_activity_logs WHERE userId = :userId AND pendingSync = 1")
    suspend fun getPendingSecurityLogs(userId: String): List<SecurityActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityLog(log: SecurityActivityEntity)

    // Wipe user data (account deletion or sign-out wipe option)
    @Query("DELETE FROM user_vault_config WHERE userId = :userId")
    suspend fun wipeConfig(userId: String)

    @Query("DELETE FROM personal_vaults WHERE userId = :userId")
    suspend fun wipeVaults(userId: String)

    @Query("DELETE FROM encrypted_vault_items WHERE userId = :userId")
    suspend fun wipeItems(userId: String)

    @Query("DELETE FROM vault_tags WHERE userId = :userId")
    suspend fun wipeTags(userId: String)

    @Query("DELETE FROM delete_history WHERE userId = :userId")
    suspend fun wipeDeleteHistory(userId: String)

    @Query("DELETE FROM security_activity_logs WHERE userId = :userId")
    suspend fun wipeSecurityLogs(userId: String)
}
