package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserVaultConfigEntity::class,
        PersonalVaultEntity::class,
        EncryptedVaultItemEntity::class,
        VaultTagEntity::class,
        DeleteHistoryEntity::class,
        SecurityActivityEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NoirVaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        @Volatile
        private var INSTANCE: NoirVaultDatabase? = null

        fun getInstance(context: Context): NoirVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoirVaultDatabase::class.java,
                    "noir_vault_encrypted.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
