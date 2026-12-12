package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.data.local.SecurityActivityEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserVaultConfigEntity
import com.example.data.local.VaultDao
import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.remote.FsDeviceSession
import com.example.data.remote.FsSecurityActivityLog
import com.example.data.remote.FsUserVaultConfig
import com.example.security.BiometricKeystoreHelper
import com.example.security.EncryptedBlob
import com.example.security.VaultCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface VaultLockState {
    data object Loading : VaultLockState
    data object NeedsMasterSetup : VaultLockState
    data class Locked(val hasBiometric: Boolean, val email: String) : VaultLockState
    data object Unlocked : VaultLockState
}

class VaultSessionStore(
    private val context: Context,
    private val dao: VaultDao,
    private val remote: FirestoreSyncDataSource,
    private val prefs: UserPreferencesRepository
) {
    private var dekBytes: ByteArray? = null
    private var ecdhPrivateKeyBytes: ByteArray? = null
    private var ecdhPublicKeyBase64: String? = null
    private val unlockedPersonalVaultKeys = mutableMapOf<String, ByteArray>()
    private val unlockedSharedVaultKeys = mutableMapOf<String, ByteArray>()

    private val _lockState = MutableStateFlow<VaultLockState>(VaultLockState.Loading)
    val lockState: StateFlow<VaultLockState> = _lockState.asStateFlow()

    private val _lastGeneratedRecoveryKey = MutableStateFlow<String?>(null)
    val lastGeneratedRecoveryKey: StateFlow<String?> = _lastGeneratedRecoveryKey.asStateFlow()

    fun requireDek(): ByteArray =
        dekBytes ?: throw IllegalStateException("Vault is locked.")

    fun requireEcdhKeys(): Pair<String, ByteArray> {
        val pub = ecdhPublicKeyBase64 ?: throw IllegalStateException("ECDH key unavailable.")
        val priv = ecdhPrivateKeyBytes ?: throw IllegalStateException("Vault is locked.")
        return pub to priv
    }

    fun getPersonalVaultKey(vaultId: String): ByteArray? = unlockedPersonalVaultKeys[vaultId]

    fun putPersonalVaultKey(vaultId: String, key: ByteArray) {
        unlockedPersonalVaultKeys[vaultId] = key
    }

    fun clearPersonalVaultKey(vaultId: String) {
        unlockedPersonalVaultKeys.remove(vaultId)?.fill(0)
    }

    fun getSharedVaultKey(vaultId: String): ByteArray? = unlockedSharedVaultKeys[vaultId]

    fun putSharedVaultKey(vaultId: String, key: ByteArray) {
        unlockedSharedVaultKeys[vaultId] = key
    }

    suspend fun initializeForUser(userId: String, email: String, displayName: String) {
        _lockState.value = VaultLockState.Loading
        var localConfig = dao.getConfig(userId)
        if (localConfig == null) {
            val remoteConfig = kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                remote.fetchUserVaultConfig(userId).getOrNull()
            }
            if (remoteConfig != null) {
                localConfig = remoteConfig.toEntity()
                dao.upsertConfig(localConfig)
            }
        }
        val prefState = prefs.preferences.first()
        _lockState.value = if (localConfig == null) {
            VaultLockState.NeedsMasterSetup
        } else {
            val bioReady = prefState.biometricEnabled &&
                BiometricKeystoreHelper.canUseBiometrics(context) &&
                BiometricKeystoreHelper.hasEnrolledBiometricVaultKey(context)
            VaultLockState.Locked(hasBiometric = bioReady, email = localConfig.email.ifBlank { email })
        }
    }

    suspend fun setupMasterPassword(
        userId: String,
        email: String,
        displayName: String,
        masterPassword: CharArray,
        recoveryEmail: String?,
        recoveryPhone: String?
    ): Result<String> {
        return try {
            val (masterBundle, recoveryBundle, ecdh, encEcdhPriv) = withContext(Dispatchers.Default) {
                val mb = VaultCryptoManager.createMasterKeyBundle(masterPassword)
                val rb = VaultCryptoManager.generateRecoveryKeyBundle(mb.dekBytes)
                val ec = VaultCryptoManager.generateEcdhKeyPair()
                val encPriv = VaultCryptoManager.encryptAesGcm(ec.privateKeyBytes, mb.dekBytes)
                MasterSetupArtifacts(mb, rb, ec, encPriv)
            }
            val now = System.currentTimeMillis()

            val entity = UserVaultConfigEntity(
                userId = userId,
                email = email,
                displayName = displayName,
                kdfSalt = masterBundle.kdfSaltBase64,
                kdfIterations = masterBundle.kdfIterations,
                wrappedDek = masterBundle.wrappedDek.ciphertextBase64,
                wrappedDekIv = masterBundle.wrappedDek.ivBase64,
                verifierHash = masterBundle.verifierHashBase64,
                recoveryWrappedDek = recoveryBundle.recoveryWrappedDek.ciphertextBase64,
                recoveryWrappedDekIv = recoveryBundle.recoveryWrappedDek.ivBase64,
                recoveryKeyHash = recoveryBundle.recoveryKeyHashBase64,
                ecdhPublicKey = ecdh.publicKeyBase64,
                encryptedEcdhPrivateKey = encEcdhPriv.ciphertextBase64,
                ecdhPrivateKeyIv = encEcdhPriv.ivBase64,
                recoveryEmail = recoveryEmail?.takeIf { it.isNotBlank() },
                recoveryPhone = recoveryPhone?.takeIf { it.isNotBlank() },
                recoveryKeySaved = false,
                autoSync = true,
                trashRetentionDays = 30,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            dao.upsertConfig(entity)

            dekBytes = masterBundle.dekBytes
            ecdhPublicKeyBase64 = ecdh.publicKeyBase64
            ecdhPrivateKeyBytes = ecdh.privateKeyBytes
            _lastGeneratedRecoveryKey.value = recoveryBundle.formattedRecoveryKey
            _lockState.value = VaultLockState.Unlocked

            remote.saveUserVaultConfig(entity.toRemote())
            if (email.isNotBlank()) {
                remote.upsertUserDirectory(email, displayName, ecdh.publicKeyBase64)
            }
            registerCurrentSession(userId)
            recordSecurityLog(userId, "MASTER_SETUP", "Master Password & zero-knowledge keys initialized")
            Result.success(recoveryBundle.formattedRecoveryKey)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unlockWithMasterPassword(userId: String, masterPassword: CharArray): Result<Unit> {
        val prefState = prefs.preferences.first()
        val now = System.currentTimeMillis()
        if (prefState.lockoutUntilEpochMs > now) {
            val waitSec = ((prefState.lockoutUntilEpochMs - now) / 1000L).coerceAtLeast(1L)
            return Result.failure(IllegalStateException("Too many attempts. Try again in ${waitSec}s."))
        }

        val config = dao.getConfig(userId)
            ?: return Result.failure(IllegalStateException("Vault configuration missing."))

        val unwrappedDek = withContext(Dispatchers.Default) {
            VaultCryptoManager.unwrapDekWithMasterPassword(
                masterPassword = masterPassword,
                kdfSaltBase64 = config.kdfSalt,
                kdfIterations = config.kdfIterations,
                wrappedDek = EncryptedBlob(config.wrappedDek, config.wrappedDekIv),
                expectedVerifierHashBase64 = config.verifierHash
            )
        }

        if (unwrappedDek == null) {
            val attempts = prefState.failedMasterAttempts + 1
            val lockoutMs = when {
                attempts >= 7 -> 300_000L
                attempts >= 5 -> 60_000L
                attempts >= 3 -> 15_000L
                else -> 0L
            }
            prefs.recordFailedAttempt(attempts, if (lockoutMs > 0) now + lockoutMs else 0L)
            recordSecurityLog(userId, "AUTH_FAILED", "Failed Master Password attempt (#$attempts)")
            return Result.failure(
                IllegalArgumentException(
                    if (lockoutMs > 0) "Incorrect Master Password. Locked for ${lockoutMs / 1000}s."
                    else "Incorrect Master Password."
                )
            )
        }

        prefs.clearFailedAttempts()
        return activateUnlockedSession(userId, config, unwrappedDek, "Master Password")
    }

    suspend fun unlockWithBiometrics(userId: String): Result<Unit> {
        val config = dao.getConfig(userId)
            ?: return Result.failure(IllegalStateException("Vault configuration missing."))
        val dek = BiometricKeystoreHelper.unwrapBiometricDek(context)
            ?: return Result.failure(IllegalStateException("Biometric key unavailable. Use Master Password."))
        return activateUnlockedSession(userId, config, dek, "Biometrics")
    }

    suspend fun verifyMasterPassword(userId: String, masterPassword: CharArray): Boolean {
        val config = dao.getConfig(userId) ?: return false
        val unwrapped = withContext(Dispatchers.Default) {
            VaultCryptoManager.unwrapDekWithMasterPassword(
                masterPassword = masterPassword,
                kdfSaltBase64 = config.kdfSalt,
                kdfIterations = config.kdfIterations,
                wrappedDek = EncryptedBlob(config.wrappedDek, config.wrappedDekIv),
                expectedVerifierHashBase64 = config.verifierHash
            )
        }
        val ok = unwrapped != null
        unwrapped?.fill(0)
        return ok
    }

    suspend fun changeMasterPassword(
        userId: String,
        oldPassword: CharArray,
        newPassword: CharArray
    ): Result<Unit> {
        val config = dao.getConfig(userId)
            ?: return Result.failure(IllegalStateException("Vault configuration missing."))
        val dek = withContext(Dispatchers.Default) {
            VaultCryptoManager.unwrapDekWithMasterPassword(
                masterPassword = oldPassword,
                kdfSaltBase64 = config.kdfSalt,
                kdfIterations = config.kdfIterations,
                wrappedDek = EncryptedBlob(config.wrappedDek, config.wrappedDekIv),
                expectedVerifierHashBase64 = config.verifierHash
            )
        } ?: return Result.failure(IllegalArgumentException("Current Master Password is incorrect."))

        val rewrapped = withContext(Dispatchers.Default) {
            VaultCryptoManager.createMasterKeyBundle(newPassword, existingDek = dek).also {
                dek.fill(0)
            }
        }
        val updated = config.copy(
            kdfSalt = rewrapped.kdfSaltBase64,
            kdfIterations = rewrapped.kdfIterations,
            wrappedDek = rewrapped.wrappedDek.ciphertextBase64,
            wrappedDekIv = rewrapped.wrappedDek.ivBase64,
            verifierHash = rewrapped.verifierHashBase64,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        dao.upsertConfig(updated)
        remote.saveUserVaultConfig(updated.toRemote())
        recordSecurityLog(userId, "MASTER_CHANGED", "Master Password rotated (zero-knowledge DEK re-wrapped)")
        return Result.success(Unit)
    }

    suspend fun recoverWithRecoveryKey(
        userId: String,
        recoveryKey: String,
        newMasterPassword: CharArray
    ): Result<Unit> {
        val config = dao.getConfig(userId)
            ?: return Result.failure(IllegalStateException("Vault configuration missing."))
        val encKey = config.recoveryWrappedDek
        val encIv = config.recoveryWrappedDekIv
        val hash = config.recoveryKeyHash
        if (encKey.isNullOrBlank() || encIv.isNullOrBlank() || hash.isNullOrBlank()) {
            recordSecurityLog(userId, "RECOVERY_FAILED", "Recovery attempt failed (no recovery key configured)")
            return Result.failure(IllegalStateException("No Recovery Key configured for this vault."))
        }
        val dek = withContext(Dispatchers.Default) {
            VaultCryptoManager.unwrapDekWithRecoveryKey(
                recoveryKeyInput = recoveryKey,
                recoveryWrappedDek = EncryptedBlob(encKey, encIv),
                expectedRecoveryHashBase64 = hash
            )
        }
        if (dek == null) {
            recordSecurityLog(userId, "RECOVERY_FAILED", "Invalid Recovery Key submitted")
            return Result.failure(IllegalArgumentException("Invalid Recovery Key."))
        }
        val rewrapped = withContext(Dispatchers.Default) {
            VaultCryptoManager.createMasterKeyBundle(newMasterPassword, existingDek = dek)
        }
        val updated = config.copy(
            kdfSalt = rewrapped.kdfSaltBase64,
            kdfIterations = rewrapped.kdfIterations,
            wrappedDek = rewrapped.wrappedDek.ciphertextBase64,
            wrappedDekIv = rewrapped.wrappedDek.ivBase64,
            verifierHash = rewrapped.verifierHashBase64,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        dao.upsertConfig(updated)
        remote.saveUserVaultConfig(updated.toRemote())
        recordSecurityLog(userId, "RECOVERY_SUCCESS", "Vault recovered via 256-bit Recovery Key")
        return activateUnlockedSession(userId, updated, dek, "Recovery Key")
    }

    suspend fun regenerateRecoveryKey(userId: String): Result<String> {
        val dek = dekBytes ?: return Result.failure(IllegalStateException("Unlock vault first."))
        val config = dao.getConfig(userId) ?: return Result.failure(IllegalStateException("Config missing."))
        val bundle = withContext(Dispatchers.Default) {
            VaultCryptoManager.generateRecoveryKeyBundle(dek)
        }
        val updated = config.copy(
            recoveryWrappedDek = bundle.recoveryWrappedDek.ciphertextBase64,
            recoveryWrappedDekIv = bundle.recoveryWrappedDek.ivBase64,
            recoveryKeyHash = bundle.recoveryKeyHashBase64,
            recoveryKeySaved = false,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        dao.upsertConfig(updated)
        remote.saveUserVaultConfig(updated.toRemote())
        _lastGeneratedRecoveryKey.value = bundle.formattedRecoveryKey
        recordSecurityLog(userId, "RECOVERY_KEY_ROTATED", "New 256-bit Recovery Key generated")
        return Result.success(bundle.formattedRecoveryKey)
    }

    suspend fun markRecoveryKeySaved(userId: String) {
        val config = dao.getConfig(userId) ?: return
        val updated = config.copy(recoveryKeySaved = true, updatedAtEpochMs = System.currentTimeMillis())
        dao.upsertConfig(updated)
        remote.saveUserVaultConfig(updated.toRemote())
        _lastGeneratedRecoveryKey.value = null
    }

    suspend fun updateRecoveryPreferences(userId: String, recoveryEmail: String?, recoveryPhone: String?) {
        val config = dao.getConfig(userId) ?: return
        val updated = config.copy(
            recoveryEmail = recoveryEmail?.trim()?.takeIf { it.isNotBlank() },
            recoveryPhone = recoveryPhone?.trim()?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = System.currentTimeMillis()
        )
        dao.upsertConfig(updated)
        remote.saveUserVaultConfig(updated.toRemote())
        recordSecurityLog(userId, "RECOVERY_PREFS", "Recovery contact preferences updated")
    }

    suspend fun enableBiometricUnlock(enabled: Boolean): Boolean {
        return if (enabled) {
            val dek = dekBytes ?: return false
            val ok = BiometricKeystoreHelper.storeBiometricWrappedDek(context, dek)
            if (ok) prefs.setBiometricEnabled(true)
            ok
        } else {
            BiometricKeystoreHelper.clearBiometricEnrollment(context)
            prefs.setBiometricEnabled(false)
            true
        }
    }

    private suspend fun activateUnlockedSession(
        userId: String,
        config: UserVaultConfigEntity,
        dek: ByteArray,
        methodLabel: String
    ): Result<Unit> {
        return try {
            val privBytes = withContext(Dispatchers.Default) {
                VaultCryptoManager.decryptAesGcm(
                    EncryptedBlob(config.encryptedEcdhPrivateKey, config.ecdhPrivateKeyIv),
                    dek
                )
            }
            dekBytes = dek
            ecdhPublicKeyBase64 = config.ecdhPublicKey
            ecdhPrivateKeyBytes = privBytes
            if (prefs.preferences.first().biometricEnabled) {
                BiometricKeystoreHelper.storeBiometricWrappedDek(context, dek)
            }
            if (config.email.isNotBlank()) {
                remote.upsertUserDirectory(config.email, config.displayName, config.ecdhPublicKey)
            }
            registerCurrentSession(userId)
            recordSecurityLog(userId, "AUTH_SUCCESS", "Vault unlocked via $methodLabel")
            _lockState.value = VaultLockState.Unlocked
            Result.success(Unit)
        } catch (e: Exception) {
            dek.fill(0)
            Result.failure(e)
        }
    }

    private suspend fun registerCurrentSession(userId: String) {
        val sessionId = prefs.deviceSessionId.first() ?: UUID.randomUUID().toString().also {
            prefs.setDeviceSessionId(it)
        }
        val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        remote.upsertDeviceSession(
            userId,
            FsDeviceSession(
                id = sessionId,
                userId = userId,
                deviceName = deviceName.take(128),
                deviceModel = Build.MODEL.take(128),
                osVersion = "Android ${Build.VERSION.RELEASE}",
                active = true
            )
        )
    }

    suspend fun recordSecurityLog(userId: String, eventType: String, summary: String) {
        val id = UUID.randomUUID().toString()
        val device = "${Build.MANUFACTURER} ${Build.MODEL}".take(128)
        val now = System.currentTimeMillis()
        dao.upsertSecurityLog(
            SecurityActivityEntity(
                id = id,
                userId = userId,
                eventType = eventType,
                summary = summary,
                deviceName = device,
                pendingSync = true,
                createdAtEpochMs = now
            )
        )
        remote.createActivityLog(
            userId,
            FsSecurityActivityLog(
                id = id,
                userId = userId,
                eventType = eventType,
                summary = summary,
                deviceName = device
            )
        )
    }

    fun lockVault(email: String = "") {
        dekBytes?.fill(0)
        dekBytes = null
        ecdhPrivateKeyBytes?.fill(0)
        ecdhPrivateKeyBytes = null
        unlockedPersonalVaultKeys.values.forEach { it.fill(0) }
        unlockedPersonalVaultKeys.clear()
        unlockedSharedVaultKeys.values.forEach { it.fill(0) }
        unlockedSharedVaultKeys.clear()
        if (_lockState.value == VaultLockState.Unlocked) {
            val bioReady = BiometricKeystoreHelper.canUseBiometrics(context) &&
                BiometricKeystoreHelper.hasEnrolledBiometricVaultKey(context)
            _lockState.value = VaultLockState.Locked(hasBiometric = bioReady, email = email)
        }
    }

    private fun FsUserVaultConfig.toEntity() = UserVaultConfigEntity(
        userId = userId,
        email = email,
        displayName = displayName,
        kdfSalt = kdfSalt,
        kdfIterations = kdfIterations.toInt(),
        wrappedDek = wrappedDek,
        wrappedDekIv = wrappedDekIv,
        verifierHash = verifierHash,
        recoveryWrappedDek = recoveryWrappedDek,
        recoveryWrappedDekIv = recoveryWrappedDekIv,
        recoveryKeyHash = recoveryKeyHash,
        ecdhPublicKey = ecdhPublicKey,
        encryptedEcdhPrivateKey = encryptedEcdhPrivateKey,
        ecdhPrivateKeyIv = ecdhPrivateKeyIv,
        recoveryEmail = recoveryEmail,
        recoveryPhone = recoveryPhone,
        recoveryKeySaved = recoveryKeySaved,
        autoSync = autoSync,
        trashRetentionDays = trashRetentionDays.toInt(),
        createdAtEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun UserVaultConfigEntity.toRemote() = FsUserVaultConfig(
        id = userId,
        userId = userId,
        email = email,
        displayName = displayName,
        kdfSalt = kdfSalt,
        kdfIterations = kdfIterations.toLong(),
        wrappedDek = wrappedDek,
        wrappedDekIv = wrappedDekIv,
        verifierHash = verifierHash,
        recoveryWrappedDek = recoveryWrappedDek,
        recoveryWrappedDekIv = recoveryWrappedDekIv,
        recoveryKeyHash = recoveryKeyHash,
        ecdhPublicKey = ecdhPublicKey,
        encryptedEcdhPrivateKey = encryptedEcdhPrivateKey,
        ecdhPrivateKeyIv = ecdhPrivateKeyIv,
        recoveryEmail = recoveryEmail,
        recoveryPhone = recoveryPhone,
        recoveryKeySaved = recoveryKeySaved,
        autoSync = autoSync,
        trashRetentionDays = trashRetentionDays.toLong()
    )

    private data class MasterSetupArtifacts(
        val masterBundle: com.example.security.MasterKeyBundle,
        val recoveryBundle: com.example.security.RecoveryKeyBundle,
        val ecdh: com.example.security.EcdhKeyBundle,
        val encEcdhPriv: EncryptedBlob
    )
}
