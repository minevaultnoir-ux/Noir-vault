package com.example

import android.app.Application
import com.example.data.local.NoirVaultDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.repository.CollaborationRepository
import com.example.data.repository.VaultRepository
import com.example.data.repository.VaultSessionStore
import com.example.data.sync.VaultNotificationHelper
import com.example.data.sync.VaultSyncWorker
import com.example.security.ClipboardSecurityManager

class NoirVaultApplication : Application() {
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var database: NoirVaultDatabase
        private set
    lateinit var remoteDataSource: FirestoreSyncDataSource
        private set
    lateinit var sessionStore: VaultSessionStore
        private set
    lateinit var vaultRepository: VaultRepository
        private set
    lateinit var collaborationRepository: CollaborationRepository
        private set
    lateinit var clipboardManager: ClipboardSecurityManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = UserPreferencesRepository(this)
        database = NoirVaultDatabase.getInstance(this)
        remoteDataSource = FirestoreSyncDataSource(this)
        sessionStore = VaultSessionStore(
            context = this,
            dao = database.vaultDao(),
            remote = remoteDataSource,
            prefs = preferencesRepository
        )
        vaultRepository = VaultRepository(
            context = this,
            dao = database.vaultDao(),
            remote = remoteDataSource,
            prefs = preferencesRepository,
            sessionStore = sessionStore
        )
        collaborationRepository = CollaborationRepository(
            remote = remoteDataSource,
            sessionStore = sessionStore
        )
        clipboardManager = ClipboardSecurityManager(this)

        VaultNotificationHelper.ensureChannels(this)
    }
}
