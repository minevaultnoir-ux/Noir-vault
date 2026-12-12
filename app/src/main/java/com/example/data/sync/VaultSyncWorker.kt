package com.example.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.NoirVaultDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.remote.FsEncryptedVaultItem
import com.example.data.remote.FsPersonalVault
import com.example.data.remote.FsVaultTag
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class VaultSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (com.google.firebase.FirebaseApp.getApps(applicationContext).isEmpty()) {
            runCatching { com.google.firebase.FirebaseApp.initializeApp(applicationContext) }
        }
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return Result.success()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferences.first()
        if (!prefs.autoSyncEnabled) return Result.success()

        val dao = NoirVaultDatabase.getInstance(applicationContext).vaultDao()
        val remote = FirestoreSyncDataSource(applicationContext)

        return try {
            val localVaults = dao.getAllVaultsIncludingDeleted(uid)
            for (v in localVaults.filter { it.pendingSync }) {
                val res = if (v.deletedLocally) {
                    remote.deletePersonalVault(uid, v.id).also {
                        if (it.isSuccess) dao.hardDeleteVault(uid, v.id)
                    }
                } else {
                    remote.upsertPersonalVault(
                        uid,
                        FsPersonalVault(
                            id = v.id,
                            userId = uid,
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
                    ).also {
                        if (it.isSuccess) dao.upsertVault(v.copy(pendingSync = false))
                    }
                }
                if (res.isFailure) return Result.retry()
            }

            val localItems = dao.getAllItemsIncludingDeleted(uid)
            for (item in localItems.filter { it.pendingSync }) {
                val res = if (item.deletedLocally) {
                    remote.deletePersonalItem(uid, item.id).also {
                        if (it.isSuccess) dao.hardDeleteItem(uid, item.id)
                    }
                } else {
                    remote.upsertPersonalItem(
                        uid,
                        FsEncryptedVaultItem(
                            id = item.id,
                            userId = uid,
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
                    ).also {
                        if (it.isSuccess) dao.upsertItem(item.copy(pendingSync = false))
                    }
                }
                if (res.isFailure) return Result.retry()
            }

            val localTags = dao.getAllTagsIncludingDeleted(uid)
            for (tag in localTags.filter { it.pendingSync }) {
                if (tag.deletedLocally) {
                    remote.deleteTag(uid, tag.id).onSuccess { dao.hardDeleteTag(uid, tag.id) }
                } else {
                    remote.upsertTag(
                        uid,
                        FsVaultTag(id = tag.id, userId = uid, name = tag.name, colorHex = tag.colorHex)
                    ).onSuccess { dao.upsertTag(tag.copy(pendingSync = false)) }
                }
            }

            prefsRepo.setLastSyncEpochMs(System.currentTimeMillis())
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "noir_vault_auto_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<VaultSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
