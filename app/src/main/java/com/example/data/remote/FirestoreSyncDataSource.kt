package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.security.VaultCryptoManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncDataSource(
    dbProvider: () -> FirebaseFirestore,
    authProvider: () -> FirebaseAuth = { Firebase.auth }
) {
    private val db: FirebaseFirestore by lazy(dbProvider)
    private val auth: FirebaseAuth by lazy(authProvider)

    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(
        dbProvider = { db },
        authProvider = { auth }
    )

    constructor(context: Context) : this(
        dbProvider = {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
            FirebaseFirestore.getInstance(
                appCtx.getString(R.string.firestore_database_id)
            )
        }
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun cleanMap(raw: Map<String, Any?>): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        for ((k, v) in raw) {
            if (v != null) out[k] = v
        }
        return out
    }

    // --- User Directory (SHA-256 Email Keyed Lookup) ---

    suspend fun lookupUserByEmail(email: String): Result<FsUserDirectoryEntry?> {
        val normalized = email.trim().lowercase()
        val emailHash = VaultCryptoManager.sha256Hex(normalized)
        val path = "userDirectory/$emailHash"
        return try {
            requireUserId()
            val snap = db.collection("userDirectory").document(emailHash).get().await()
            val entry = if (snap.exists()) {
                snap.toObject(FsUserDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserDirectory(email: String, displayName: String, ecdhPublicKey: String): Result<Unit> {
        val normalized = email.trim().lowercase()
        val emailHash = VaultCryptoManager.sha256Hex(normalized)
        val path = "userDirectory/$emailHash"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("userDirectory").document(emailHash)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "email" to normalized,
                            "displayName" to displayName.take(128),
                            "ecdhPublicKey" to ecdhPublicKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "uid" to uid,
                            "email" to normalized,
                            "displayName" to displayName.take(128),
                            "ecdhPublicKey" to ecdhPublicKey,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- User Vault Root Config ---

    suspend fun fetchUserVaultConfig(userId: String): Result<FsUserVaultConfig?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val snap = db.collection("users").document(userId).get().await()
            val cfg = if (snap.exists()) {
                snap.toObject(FsUserVaultConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(cfg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserVaultConfig(config: FsUserVaultConfig): Result<Unit> {
        val path = "users/${config.userId}"
        return try {
            val uid = requireUserId()
            check(uid == config.userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "email" to config.email,
                            "displayName" to config.displayName,
                            "kdfSalt" to config.kdfSalt,
                            "kdfIterations" to config.kdfIterations,
                            "wrappedDek" to config.wrappedDek,
                            "wrappedDekIv" to config.wrappedDekIv,
                            "verifierHash" to config.verifierHash,
                            "recoveryWrappedDek" to config.recoveryWrappedDek,
                            "recoveryWrappedDekIv" to config.recoveryWrappedDekIv,
                            "recoveryKeyHash" to config.recoveryKeyHash,
                            "ecdhPublicKey" to config.ecdhPublicKey,
                            "encryptedEcdhPrivateKey" to config.encryptedEcdhPrivateKey,
                            "ecdhPrivateKeyIv" to config.ecdhPrivateKeyIv,
                            "recoveryEmail" to config.recoveryEmail,
                            "recoveryPhone" to config.recoveryPhone,
                            "recoveryKeySaved" to config.recoveryKeySaved,
                            "autoSync" to config.autoSync,
                            "trashRetentionDays" to config.trashRetentionDays,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "email" to config.email,
                            "displayName" to config.displayName,
                            "kdfSalt" to config.kdfSalt,
                            "kdfIterations" to config.kdfIterations,
                            "wrappedDek" to config.wrappedDek,
                            "wrappedDekIv" to config.wrappedDekIv,
                            "verifierHash" to config.verifierHash,
                            "recoveryWrappedDek" to config.recoveryWrappedDek,
                            "recoveryWrappedDekIv" to config.recoveryWrappedDekIv,
                            "recoveryKeyHash" to config.recoveryKeyHash,
                            "ecdhPublicKey" to config.ecdhPublicKey,
                            "encryptedEcdhPrivateKey" to config.encryptedEcdhPrivateKey,
                            "ecdhPrivateKeyIv" to config.ecdhPrivateKeyIv,
                            "recoveryEmail" to config.recoveryEmail,
                            "recoveryPhone" to config.recoveryPhone,
                            "recoveryKeySaved" to config.recoveryKeySaved,
                            "autoSync" to config.autoSync,
                            "trashRetentionDays" to config.trashRetentionDays,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Personal Vaults ---

    suspend fun fetchPersonalVaults(userId: String): Result<List<FsPersonalVault>> {
        val path = "users/$userId/vaults"
        return try {
            requireUserId()
            val snap = db.collection("users").document(userId).collection("vaults").get().await()
            Result.success(snap.toObjects(FsPersonalVault::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPersonalVault(userId: String, vault: FsPersonalVault): Result<Unit> {
        val path = "users/$userId/vaults/${vault.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("vaults").document(vault.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "name" to vault.name.take(80),
                            "iconName" to vault.iconName,
                            "accentHex" to vault.accentHex,
                            "wrappedVaultKey" to vault.wrappedVaultKey,
                            "vaultKeyIv" to vault.vaultKeyIv,
                            "locked" to vault.locked,
                            "defaultVault" to vault.defaultVault,
                            "sortOrder" to vault.sortOrder,
                            "version" to vault.version,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "name" to vault.name.take(80),
                            "iconName" to vault.iconName,
                            "accentHex" to vault.accentHex,
                            "wrappedVaultKey" to vault.wrappedVaultKey,
                            "vaultKeyIv" to vault.vaultKeyIv,
                            "locked" to vault.locked,
                            "defaultVault" to vault.defaultVault,
                            "sortOrder" to vault.sortOrder,
                            "version" to vault.version,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePersonalVault(userId: String, vaultId: String): Result<Unit> {
        val path = "users/$userId/vaults/$vaultId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("vaults").document(vaultId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Encrypted Personal Items ---

    suspend fun fetchPersonalItems(userId: String): Result<List<FsEncryptedVaultItem>> {
        val path = "users/$userId/items"
        return try {
            requireUserId()
            val snap = db.collection("users").document(userId).collection("items").get().await()
            Result.success(snap.toObjects(FsEncryptedVaultItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPersonalItem(userId: String, item: FsEncryptedVaultItem): Result<Unit> {
        val path = "users/$userId/items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("items").document(item.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "vaultId" to item.vaultId,
                            "category" to item.category,
                            "encryptedPayload" to item.encryptedPayload,
                            "payloadIv" to item.payloadIv,
                            "favorite" to item.favorite,
                            "trashed" to item.trashed,
                            "trashedAtEpochMs" to item.trashedAtEpochMs,
                            "lastAccessedEpochMs" to item.lastAccessedEpochMs,
                            "version" to item.version,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "vaultId" to item.vaultId,
                            "category" to item.category,
                            "encryptedPayload" to item.encryptedPayload,
                            "payloadIv" to item.payloadIv,
                            "favorite" to item.favorite,
                            "trashed" to item.trashed,
                            "trashedAtEpochMs" to item.trashedAtEpochMs,
                            "lastAccessedEpochMs" to item.lastAccessedEpochMs,
                            "version" to item.version,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePersonalItem(userId: String, itemId: String): Result<Unit> {
        val path = "users/$userId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Tags, Delete History, Activity Logs, Sessions ---

    suspend fun fetchTags(userId: String): Result<List<FsVaultTag>> {
        val path = "users/$userId/tags"
        return try {
            requireUserId()
            val snap = db.collection("users").document(userId).collection("tags").get().await()
            Result.success(snap.toObjects(FsVaultTag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTag(userId: String, tag: FsVaultTag): Result<Unit> {
        val path = "users/$userId/tags/${tag.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("tags").document(tag.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "name" to tag.name.take(48),
                            "colorHex" to tag.colorHex,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "name" to tag.name.take(48),
                            "colorHex" to tag.colorHex,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTag(userId: String, tagId: String): Result<Unit> {
        val path = "users/$userId/tags/$tagId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("tags").document(tagId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDeleteHistory(userId: String, entry: FsDeleteHistoryEntry): Result<Unit> {
        val path = "users/$userId/deleteHistory/${entry.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("deleteHistory").document(entry.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "deletionType" to entry.deletionType,
                            "restoredAtEpochMs" to entry.restoredAtEpochMs
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "itemName" to entry.itemName.take(128),
                            "category" to entry.category,
                            "deletionType" to entry.deletionType,
                            "deletedAtEpochMs" to entry.deletedAtEpochMs,
                            "restoredAtEpochMs" to entry.restoredAtEpochMs,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createActivityLog(userId: String, log: FsSecurityActivityLog): Result<Unit> {
        val path = "users/$userId/activityLogs/${log.id}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("activityLogs").document(log.id)
                .set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "eventType" to log.eventType.take(64),
                            "summary" to log.summary.take(240),
                            "deviceName" to log.deviceName.take(128),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeDeviceSessions(userId: String): Flow<List<FsDeviceSession>> = flow {
        val path = "users/$userId/sessions"
        emit(emptyList())
        db.collection("users").document(userId).collection("sessions")
            .snapshots()
            .map { snap -> snap.toObjects(FsDeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun upsertDeviceSession(userId: String, session: FsDeviceSession): Result<Unit> {
        val path = "users/$userId/sessions/${session.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sessions").document(session.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "deviceName" to session.deviceName.take(128),
                            "active" to session.active,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "userId" to uid,
                            "deviceName" to session.deviceName.take(128),
                            "deviceModel" to session.deviceModel.take(128),
                            "osVersion" to session.osVersion.take(64),
                            "active" to session.active,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeDeviceSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("sessions").document(sessionId)
                .update(
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Shared Vaults (2-10 Members) ---

    fun observeSharedVaults(userId: String): Flow<List<FsSharedVault>> = flow {
        val path = "sharedVaults"
        db.collection(path)
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap -> snap.toObjects(FsSharedVault::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeSharedVaultMembers(vaultId: String): Flow<List<FsSharedVaultMember>> = flow {
        val path = "sharedVaults/$vaultId/members"
        val uid = requireUserId()
        db.collection("sharedVaults").document(vaultId).collection("members")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(FsSharedVaultMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeSharedVaultItems(vaultId: String): Flow<List<FsSharedVaultItem>> = flow {
        val path = "sharedVaults/$vaultId/items"
        val uid = requireUserId()
        db.collection("sharedVaults").document(vaultId).collection("items")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(FsSharedVaultItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeSharedVaultLogs(vaultId: String): Flow<List<FsSharedVaultLog>> = flow {
        val path = "sharedVaults/$vaultId/logs"
        val uid = requireUserId()
        db.collection("sharedVaults").document(vaultId).collection("logs")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(FsSharedVaultLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeIncomingSharedInvites(userId: String): Flow<List<FsSharedVaultInvite>> = flow {
        val path = "sharedVaultInvites"
        db.collection(path)
            .whereEqualTo("inviteeUid", userId)
            .snapshots()
            .map { snap -> snap.toObjects(FsSharedVaultInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun createSharedVault(vault: FsSharedVault, ownerMember: FsSharedVaultMember): Result<Unit> {
        val path = "sharedVaults/${vault.id}"
        return try {
            val uid = requireUserId()
            check(uid == vault.ownerUid)
            val batch = db.batch()
            val vaultRef = db.collection("sharedVaults").document(vault.id)
            batch.set(
                vaultRef,
                cleanMap(
                    mapOf(
                        "name" to vault.name.take(80),
                        "iconName" to vault.iconName,
                        "accentHex" to vault.accentHex,
                        "ownerUid" to vault.ownerUid,
                        "adminUids" to vault.adminUids,
                        "memberUids" to vault.memberUids,
                        "memberCount" to vault.memberCount,
                        "maxMembers" to vault.maxMembers,
                        "keyVersion" to vault.keyVersion,
                        "version" to vault.version,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            val memberRef = vaultRef.collection("members").document(ownerMember.uid)
            batch.set(
                memberRef,
                cleanMap(
                    mapOf(
                        "uid" to ownerMember.uid,
                        "email" to ownerMember.email,
                        "displayName" to ownerMember.displayName,
                        "role" to ownerMember.role,
                        "wrappedVaultKey" to ownerMember.wrappedVaultKey,
                        "keyWrapIv" to ownerMember.keyWrapIv,
                        "senderPublicKey" to ownerMember.senderPublicKey,
                        "keyVersion" to ownerMember.keyVersion,
                        "canView" to ownerMember.canView,
                        "canEdit" to ownerMember.canEdit,
                        "canCopy" to ownerMember.canCopy,
                        "canShare" to ownerMember.canShare,
                        "canDelete" to ownerMember.canDelete,
                        "canDownload" to ownerMember.canDownload,
                        "ownerUid" to ownerMember.ownerUid,
                        "memberUids" to ownerMember.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createSharedVaultInvite(invite: FsSharedVaultInvite): Result<Unit> {
        val path = "sharedVaultInvites/${invite.id}"
        return try {
            requireUserId()
            db.collection("sharedVaultInvites").document(invite.id).set(
                cleanMap(
                    mapOf(
                        "vaultId" to invite.vaultId,
                        "vaultName" to invite.vaultName.take(80),
                        "inviterUid" to invite.inviterUid,
                        "inviterEmail" to invite.inviterEmail,
                        "inviteeUid" to invite.inviteeUid,
                        "inviteeEmail" to invite.inviteeEmail,
                        "role" to invite.role,
                        "wrappedVaultKey" to invite.wrappedVaultKey,
                        "keyWrapIv" to invite.keyWrapIv,
                        "senderPublicKey" to invite.senderPublicKey,
                        "keyVersion" to invite.keyVersion,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToSharedInvite(
        invite: FsSharedVaultInvite,
        accept: Boolean,
        inviteeDisplayName: String
    ): Result<Unit> {
        val path = "sharedVaultInvites/${invite.id}"
        return try {
            val uid = requireUserId()
            check(uid == invite.inviteeUid)
            if (!accept) {
                db.collection("sharedVaultInvites").document(invite.id)
                    .update(mapOf("status" to "REJECTED", "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
                return Result.success(Unit)
            }

            val vaultRef = db.collection("sharedVaults").document(invite.vaultId)
            val vaultSnap = vaultRef.get().await()
            val vault = vaultSnap.toObject(FsSharedVault::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Shared vault no longer exists.")
            require(vault.memberUids.size < vault.maxMembers) { "Shared vault has reached its maximum member limit (${vault.maxMembers})." }

            val newMemberUids = (vault.memberUids + uid).distinct()
            val newAdminUids = if (invite.role == "ADMIN") (vault.adminUids + uid).distinct() else vault.adminUids
            val isEditor = invite.role == "ADMIN" || invite.role == "MEMBER"

            val batch = db.batch()
            batch.update(
                db.collection("sharedVaultInvites").document(invite.id),
                mapOf("status" to "ACCEPTED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                vaultRef,
                mapOf(
                    "memberUids" to newMemberUids,
                    "adminUids" to newAdminUids,
                    "memberCount" to newMemberUids.size,
                    "version" to (vault.version + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                vaultRef.collection("members").document(uid),
                cleanMap(
                    mapOf(
                        "uid" to uid,
                        "email" to invite.inviteeEmail,
                        "displayName" to inviteeDisplayName.take(128),
                        "role" to invite.role,
                        "wrappedVaultKey" to invite.wrappedVaultKey,
                        "keyWrapIv" to invite.keyWrapIv,
                        "senderPublicKey" to invite.senderPublicKey,
                        "keyVersion" to invite.keyVersion,
                        "canView" to true,
                        "canEdit" to isEditor,
                        "canCopy" to true,
                        "canShare" to isEditor,
                        "canDelete" to (invite.role == "ADMIN"),
                        "canDownload" to true,
                        "ownerUid" to vault.ownerUid,
                        "memberUids" to newMemberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharedMemberPermissions(
        vaultId: String,
        member: FsSharedVaultMember,
        newAdminUids: List<String>
    ): Result<Unit> {
        val path = "sharedVaults/$vaultId/members/${member.uid}"
        return try {
            requireUserId()
            val vaultRef = db.collection("sharedVaults").document(vaultId)
            val batch = db.batch()
            batch.update(
                vaultRef,
                mapOf(
                    "adminUids" to newAdminUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vaultRef.collection("members").document(member.uid),
                cleanMap(
                    mapOf(
                        "role" to member.role,
                        "canView" to member.canView,
                        "canEdit" to member.canEdit,
                        "canCopy" to member.canCopy,
                        "canShare" to member.canShare,
                        "canDelete" to member.canDelete,
                        "canDownload" to member.canDownload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSharedVaultItem(vaultId: String, item: FsSharedVaultItem): Result<Unit> {
        val path = "sharedVaults/$vaultId/items/${item.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("sharedVaults").document(vaultId).collection("items").document(item.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "category" to item.category,
                            "encryptedPayload" to item.encryptedPayload,
                            "payloadIv" to item.payloadIv,
                            "keyVersion" to item.keyVersion,
                            "version" to item.version,
                            "updatedByUid" to uid,
                            "memberUids" to item.memberUids,
                            "editableUids" to item.editableUids,
                            "deletableUids" to item.deletableUids,
                            "trashed" to item.trashed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "vaultId" to vaultId,
                            "category" to item.category,
                            "encryptedPayload" to item.encryptedPayload,
                            "payloadIv" to item.payloadIv,
                            "keyVersion" to item.keyVersion,
                            "version" to item.version,
                            "createdByUid" to uid,
                            "updatedByUid" to uid,
                            "ownerUid" to item.ownerUid,
                            "memberUids" to item.memberUids,
                            "editableUids" to item.editableUids,
                            "deletableUids" to item.deletableUids,
                            "trashed" to item.trashed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedVaultItem(vaultId: String, itemId: String): Result<Unit> {
        val path = "sharedVaults/$vaultId/items/$itemId"
        return try {
            requireUserId()
            db.collection("sharedVaults").document(vaultId).collection("items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSharedVaultLog(vaultId: String, log: FsSharedVaultLog): Result<Unit> {
        val path = "sharedVaults/$vaultId/logs/${log.id}"
        return try {
            val uid = requireUserId()
            db.collection("sharedVaults").document(vaultId).collection("logs").document(log.id)
                .set(
                    cleanMap(
                        mapOf(
                            "vaultId" to vaultId,
                            "actorUid" to uid,
                            "actorEmail" to log.actorEmail,
                            "action" to log.action.take(64),
                            "targetName" to log.targetName.take(128),
                            "memberUids" to log.memberUids,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMemberOrLeaveSharedVault(
        vault: FsSharedVault,
        targetUid: String,
        rotatedKeyVersion: Long?,
        updatedMembers: List<FsSharedVaultMember>?,
        updatedItems: List<FsSharedVaultItem>?
    ): Result<Unit> {
        val path = "sharedVaults/${vault.id}"
        return try {
            requireUserId()
            val vaultRef = db.collection("sharedVaults").document(vault.id)
            val remainingMembers = vault.memberUids.filter { it != targetUid }
            val remainingAdmins = vault.adminUids.filter { it != targetUid }

            val batch = db.batch()
            batch.delete(vaultRef.collection("members").document(targetUid))
            batch.update(
                vaultRef,
                cleanMap(
                    mapOf(
                        "memberUids" to remainingMembers,
                        "adminUids" to remainingAdmins,
                        "memberCount" to remainingMembers.size,
                        "keyVersion" to (rotatedKeyVersion ?: vault.keyVersion),
                        "version" to (vault.version + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            updatedMembers?.forEach { m ->
                batch.update(
                    vaultRef.collection("members").document(m.uid),
                    cleanMap(
                        mapOf(
                            "wrappedVaultKey" to m.wrappedVaultKey,
                            "keyWrapIv" to m.keyWrapIv,
                            "senderPublicKey" to m.senderPublicKey,
                            "keyVersion" to m.keyVersion,
                            "memberUids" to remainingMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            updatedItems?.forEach { item ->
                batch.update(
                    vaultRef.collection("items").document(item.id),
                    cleanMap(
                        mapOf(
                            "encryptedPayload" to item.encryptedPayload,
                            "payloadIv" to item.payloadIv,
                            "keyVersion" to item.keyVersion,
                            "version" to item.version,
                            "memberUids" to remainingMembers,
                            "editableUids" to item.editableUids.filter { it in remainingMembers },
                            "deletableUids" to item.deletableUids.filter { it in remainingMembers },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun transferSharedVaultOwnership(vault: FsSharedVault, newOwnerUid: String): Result<Unit> {
        val path = "sharedVaults/${vault.id}"
        return try {
            val uid = requireUserId()
            check(uid == vault.ownerUid)
            val vaultRef = db.collection("sharedVaults").document(vault.id)
            val batch = db.batch()
            batch.update(
                vaultRef,
                mapOf(
                    "ownerUid" to newOwnerUid,
                    "adminUids" to (vault.adminUids + uid).distinct().filter { it != newOwnerUid },
                    "version" to (vault.version + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vaultRef.collection("members").document(newOwnerUid),
                mapOf(
                    "role" to "OWNER",
                    "ownerUid" to newOwnerUid,
                    "canView" to true,
                    "canEdit" to true,
                    "canCopy" to true,
                    "canShare" to true,
                    "canDelete" to true,
                    "canDownload" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vaultRef.collection("members").document(uid),
                mapOf(
                    "role" to "ADMIN",
                    "ownerUid" to newOwnerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedVault(vaultId: String): Result<Unit> {
        val path = "sharedVaults/$vaultId"
        return try {
            requireUserId()
            db.collection("sharedVaults").document(vaultId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Secure Shares ---

    fun observeOwnedShares(userId: String): Flow<List<FsSecureShare>> = flow {
        val path = "secureShares"
        db.collection(path)
            .whereEqualTo("ownerUid", userId)
            .snapshots()
            .map { it.toObjects(FsSecureShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeReceivedShares(userId: String): Flow<List<FsSecureShare>> = flow {
        val path = "secureShares"
        db.collection(path)
            .whereEqualTo("recipientUid", userId)
            .snapshots()
            .map { it.toObjects(FsSecureShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun createSecureShare(share: FsSecureShare): Result<Unit> {
        val path = "secureShares/${share.id}"
        return try {
            val uid = requireUserId()
            check(uid == share.ownerUid)
            db.collection("secureShares").document(share.id).set(
                cleanMap(
                    mapOf(
                        "ownerUid" to uid,
                        "ownerEmail" to share.ownerEmail,
                        "recipientUid" to share.recipientUid,
                        "recipientEmail" to share.recipientEmail,
                        "title" to share.title.take(128),
                        "itemCount" to share.itemCount,
                        "encryptedBundle" to share.encryptedBundle,
                        "bundleIv" to share.bundleIv,
                        "wrappedShareKey" to share.wrappedShareKey,
                        "shareKeyIv" to share.shareKeyIv,
                        "senderPublicKey" to share.senderPublicKey,
                        "viewOnly" to share.viewOnly,
                        "allowCopy" to share.allowCopy,
                        "allowDownload" to share.allowDownload,
                        "includeAttachments" to share.includeAttachments,
                        "passwordProtected" to share.passwordProtected,
                        "passcodeHash" to share.passcodeHash,
                        "oneTime" to share.oneTime,
                        "accessCount" to 0L,
                        "maxAccessCount" to share.maxAccessCount,
                        "expiresAtEpochMs" to share.expiresAtEpochMs,
                        "revoked" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun getSecureShareById(shareId: String): Result<FsSecureShare?> {
        val path = "secureShares/$shareId"
        return try {
            requireUserId()
            val snap = db.collection("secureShares").document(shareId).get().await()
            val share = if (snap.exists()) {
                snap.toObject(FsSecureShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(share)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareAccessCount(shareId: String, currentCount: Long): Result<Unit> {
        val path = "secureShares/$shareId"
        return try {
            requireUserId()
            db.collection("secureShares").document(shareId)
                .update(
                    mapOf(
                        "accessCount" to (currentCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeSecureShare(shareId: String): Result<Unit> {
        val path = "secureShares/$shareId"
        return try {
            requireUserId()
            db.collection("secureShares").document(shareId)
                .update(mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Emergency Access Grants ---

    fun observeOwnedEmergencyGrants(userId: String): Flow<List<FsEmergencyGrant>> = flow {
        val path = "emergencyGrants"
        db.collection(path)
            .whereEqualTo("ownerUid", userId)
            .snapshots()
            .map { it.toObjects(FsEmergencyGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeIncomingEmergencyGrants(userId: String): Flow<List<FsEmergencyGrant>> = flow {
        val path = "emergencyGrants"
        db.collection(path)
            .whereEqualTo("contactUid", userId)
            .snapshots()
            .map { it.toObjects(FsEmergencyGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun createEmergencyGrant(grant: FsEmergencyGrant): Result<Unit> {
        val path = "emergencyGrants/${grant.id}"
        return try {
            val uid = requireUserId()
            check(uid == grant.ownerUid)
            db.collection("emergencyGrants").document(grant.id).set(
                cleanMap(
                    mapOf(
                        "ownerUid" to uid,
                        "ownerEmail" to grant.ownerEmail,
                        "contactUid" to grant.contactUid,
                        "contactEmail" to grant.contactEmail,
                        "contactVerified" to grant.contactVerified,
                        "scope" to grant.scope,
                        "vaultId" to grant.vaultId,
                        "selectedItemIds" to grant.selectedItemIds,
                        "waitingPeriodHours" to grant.waitingPeriodHours,
                        "encryptedEmergencyBundle" to grant.encryptedEmergencyBundle,
                        "bundleIv" to grant.bundleIv,
                        "wrappedEmergencyKey" to grant.wrappedEmergencyKey,
                        "keyWrapIv" to grant.keyWrapIv,
                        "senderPublicKey" to grant.senderPublicKey,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestEmergencyAccess(grantId: String, waitingPeriodHours: Long): Result<Unit> {
        val path = "emergencyGrants/$grantId"
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            val eligibleAt = now + waitingPeriodHours * 3600_000L
            db.collection("emergencyGrants").document(grantId)
                .update(
                    mapOf(
                        "status" to "REQUESTED",
                        "requestedAtEpochMs" to now,
                        "unlockEligibleAtEpochMs" to eligibleAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmergencyGrantStatus(grantId: String, status: String): Result<Unit> {
        val path = "emergencyGrants/$grantId"
        return try {
            requireUserId()
            db.collection("emergencyGrants").document(grantId)
                .update(
                    mapOf(
                        "status" to status,
                        "respondedAtEpochMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val subCollections = listOf("vaults", "items", "tags", "deleteHistory", "activityLogs", "sessions")
            for (sub in subCollections) {
                val docs = db.collection("users").document(uid).collection(sub).get().await()
                docs.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
