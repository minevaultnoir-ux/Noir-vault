package com.example.security

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBlob(
    val ciphertextBase64: String,
    val ivBase64: String
)

data class MasterKeyBundle(
    val kdfSaltBase64: String,
    val kdfIterations: Int,
    val wrappedDek: EncryptedBlob,
    val verifierHashBase64: String,
    val dekBytes: ByteArray
)

data class RecoveryKeyBundle(
    val formattedRecoveryKey: String,
    val recoveryWrappedDek: EncryptedBlob,
    val recoveryKeyHashBase64: String
)

data class EcdhKeyBundle(
    val publicKeyBase64: String,
    val privateKeyBytes: ByteArray
)

data class WrappedKeyEnvelope(
    val wrappedKeyBase64: String,
    val ivBase64: String,
    val senderPublicKeyBase64: String
)

/**
 * Zero-knowledge cryptographic core for NOIR VAULT.
 * Implements RFC 2898 PBKDF2-HMAC-SHA256 (compatible across Android 7-18),
 * AES-256-GCM authenticated encryption, 256-bit Recovery Key wrapping,
 * and ECDH P-256 + HKDF-SHA256 key exchange for multi-person shared vaults and secure shares.
 */
object VaultCryptoManager {
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val KEY_BYTES = 32
    const val DEFAULT_KDF_ITERATIONS = 120_000
    private val secureRandom = SecureRandom()

    fun generateRandomBytes(length: Int = KEY_BYTES): ByteArray =
        ByteArray(length).also { secureRandom.nextBytes(it) }

    fun toBase64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun fromBase64(encoded: String): ByteArray =
        Base64.decode(encoded, Base64.NO_WRAP)

    fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun sha256Hex(text: String): String =
        sha256(text.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun sha1HexUpper(text: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(text.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02X".format(it) }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean =
        MessageDigest.isEqual(a, b)

    /**
     * Pure JCE Mac("HmacSHA256") implementation of PBKDF2 (RFC 2898) so behavior is
     * deterministic and supported identically from Android 7 (API 24) through Android 18.
     */
    fun derivePbkdf2Sha256(
        passwordChars: CharArray,
        salt: ByteArray,
        iterations: Int = DEFAULT_KDF_ITERATIONS,
        keyLengthBytes: Int = KEY_BYTES
    ): ByteArray {
        val passwordBytes = StandardCharsets.UTF_8.encode(java.nio.CharBuffer.wrap(passwordChars))
            .let { buf -> ByteArray(buf.remaining()).also { buf.get(it) } }
        try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
            val hLen = mac.macLength
            val blocks = (keyLengthBytes + hLen - 1) / hLen
            val derived = ByteArray(blocks * hLen)
            val blockInput = ByteArray(salt.size + 4)
            System.arraycopy(salt, 0, blockInput, 0, salt.size)

            for (blockIndex in 1..blocks) {
                blockInput[salt.size] = (blockIndex ushr 24).toByte()
                blockInput[salt.size + 1] = (blockIndex ushr 16).toByte()
                blockInput[salt.size + 2] = (blockIndex ushr 8).toByte()
                blockInput[salt.size + 3] = blockIndex.toByte()

                var u = mac.doFinal(blockInput)
                val t = u.clone()
                for (iter in 2..iterations) {
                    u = mac.doFinal(u)
                    for (j in t.indices) {
                        t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                    }
                }
                System.arraycopy(t, 0, derived, (blockIndex - 1) * hLen, hLen)
            }
            return derived.copyOf(keyLengthBytes)
        } finally {
            passwordBytes.fill(0)
        }
    }

    fun encryptAesGcm(plaintext: ByteArray, keyBytes: ByteArray, aad: ByteArray? = null): EncryptedBlob {
        require(keyBytes.size == KEY_BYTES) { "AES-256 key must be 32 bytes" }
        val iv = generateRandomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(toBase64(ciphertext), toBase64(iv))
    }

    fun decryptAesGcm(blob: EncryptedBlob, keyBytes: ByteArray, aad: ByteArray? = null): ByteArray {
        require(keyBytes.size == KEY_BYTES) { "AES-256 key must be 32 bytes" }
        val iv = fromBase64(blob.ivBase64)
        val ciphertext = fromBase64(blob.ciphertextBase64)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    fun encryptString(plaintext: String, keyBytes: ByteArray, aad: String? = null): EncryptedBlob =
        encryptAesGcm(
            plaintext.toByteArray(StandardCharsets.UTF_8),
            keyBytes,
            aad?.toByteArray(StandardCharsets.UTF_8)
        )

    fun decryptString(blob: EncryptedBlob, keyBytes: ByteArray, aad: String? = null): String =
        String(
            decryptAesGcm(blob, keyBytes, aad?.toByteArray(StandardCharsets.UTF_8)),
            StandardCharsets.UTF_8
        )

    fun createMasterKeyBundle(masterPassword: CharArray, existingDek: ByteArray? = null): MasterKeyBundle {
        val salt = generateRandomBytes(16)
        val kek = derivePbkdf2Sha256(masterPassword, salt, DEFAULT_KDF_ITERATIONS)
        val dek = existingDek?.clone() ?: generateRandomBytes(KEY_BYTES)
        try {
            val wrappedDek = encryptAesGcm(dek, kek)
            val verifierHash = sha256(kek + "noir-vault-verifier".toByteArray(StandardCharsets.UTF_8))
            return MasterKeyBundle(
                kdfSaltBase64 = toBase64(salt),
                kdfIterations = DEFAULT_KDF_ITERATIONS,
                wrappedDek = wrappedDek,
                verifierHashBase64 = toBase64(verifierHash),
                dekBytes = dek
            )
        } finally {
            kek.fill(0)
        }
    }

    fun unwrapDekWithMasterPassword(
        masterPassword: CharArray,
        kdfSaltBase64: String,
        kdfIterations: Int,
        wrappedDek: EncryptedBlob,
        expectedVerifierHashBase64: String
    ): ByteArray? {
        val salt = fromBase64(kdfSaltBase64)
        val kek = derivePbkdf2Sha256(masterPassword, salt, kdfIterations)
        return try {
            val verifierHash = sha256(kek + "noir-vault-verifier".toByteArray(StandardCharsets.UTF_8))
            val expectedBytes = fromBase64(expectedVerifierHashBase64)
            if (!constantTimeEquals(verifierHash, expectedBytes)) {
                null
            } else {
                decryptAesGcm(wrappedDek, kek)
            }
        } catch (_: Exception) {
            null
        } finally {
            kek.fill(0)
        }
    }

    fun generateRecoveryKeyBundle(dekBytes: ByteArray): RecoveryKeyBundle {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val groups = (1..8).map {
            buildString(4) {
                repeat(4) {
                    append(alphabet[secureRandom.nextInt(alphabet.length)])
                }
            }
        }
        val formatted = groups.joinToString("-")
        val normalized = groups.joinToString("")
        val recoveryKek = sha256(("NOIR-RECOVERY-V1:$normalized").toByteArray(StandardCharsets.UTF_8))
        val wrapped = encryptAesGcm(dekBytes, recoveryKek)
        val hash = sha256(recoveryKek + "noir-recovery-verify".toByteArray(StandardCharsets.UTF_8))
        recoveryKek.fill(0)
        return RecoveryKeyBundle(
            formattedRecoveryKey = formatted,
            recoveryWrappedDek = wrapped,
            recoveryKeyHashBase64 = toBase64(hash)
        )
    }

    fun unwrapDekWithRecoveryKey(
        recoveryKeyInput: String,
        recoveryWrappedDek: EncryptedBlob,
        expectedRecoveryHashBase64: String
    ): ByteArray? {
        val normalized = recoveryKeyInput.uppercase().replace("-", "").replace(" ", "").trim()
        if (normalized.length < 16) return null
        val recoveryKek = sha256(("NOIR-RECOVERY-V1:$normalized").toByteArray(StandardCharsets.UTF_8))
        return try {
            val hash = sha256(recoveryKek + "noir-recovery-verify".toByteArray(StandardCharsets.UTF_8))
            if (!constantTimeEquals(hash, fromBase64(expectedRecoveryHashBase64))) {
                null
            } else {
                decryptAesGcm(recoveryWrappedDek, recoveryKek)
            }
        } catch (_: Exception) {
            null
        } finally {
            recoveryKek.fill(0)
        }
    }

    // --- ECDH P-256 + HKDF-SHA256 Key Exchange for Shared Vaults & Secure Sharing ---

    fun generateEcdhKeyPair(): EcdhKeyBundle {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val keyPair = generator.generateKeyPair()
        return EcdhKeyBundle(
            publicKeyBase64 = toBase64(keyPair.public.encoded),
            privateKeyBytes = keyPair.private.encoded
        )
    }

    private fun decodePublicKey(base64: String): PublicKey {
        val spec = X509EncodedKeySpec(fromBase64(base64))
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    private fun decodePrivateKey(bytes: ByteArray): PrivateKey {
        val spec = PKCS8EncodedKeySpec(bytes)
        return KeyFactory.getInstance("EC").generatePrivate(spec)
    }

    private fun deriveSharedTransportKey(
        myPrivateKeyBytes: ByteArray,
        peerPublicKeyBase64: String,
        contextInfo: String
    ): ByteArray {
        val keyAgreement = KeyAgreement.getInstance("ECDH")
        keyAgreement.init(decodePrivateKey(myPrivateKeyBytes))
        keyAgreement.doPhase(decodePublicKey(peerPublicKeyBase64), true)
        val sharedSecret = keyAgreement.generateSecret()
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(sharedSecret, "HmacSHA256"))
            mac.doFinal(contextInfo.toByteArray(StandardCharsets.UTF_8)).copyOf(KEY_BYTES)
        } finally {
            sharedSecret.fill(0)
        }
    }

    fun wrapKeyForRecipient(
        keyToWrap: ByteArray,
        senderPrivateKeyBytes: ByteArray,
        senderPublicKeyBase64: String,
        recipientPublicKeyBase64: String,
        contextInfo: String = "noir-vault-ecdh-v1"
    ): WrappedKeyEnvelope {
        val transportKey = deriveSharedTransportKey(senderPrivateKeyBytes, recipientPublicKeyBase64, contextInfo)
        return try {
            val blob = encryptAesGcm(keyToWrap, transportKey)
            WrappedKeyEnvelope(
                wrappedKeyBase64 = blob.ciphertextBase64,
                ivBase64 = blob.ivBase64,
                senderPublicKeyBase64 = senderPublicKeyBase64
            )
        } finally {
            transportKey.fill(0)
        }
    }

    fun unwrapKeyFromSender(
        envelope: WrappedKeyEnvelope,
        recipientPrivateKeyBytes: ByteArray,
        contextInfo: String = "noir-vault-ecdh-v1"
    ): ByteArray {
        val transportKey = deriveSharedTransportKey(recipientPrivateKeyBytes, envelope.senderPublicKeyBase64, contextInfo)
        return try {
            decryptAesGcm(EncryptedBlob(envelope.wrappedKeyBase64, envelope.ivBase64), transportKey)
        } finally {
            transportKey.fill(0)
        }
    }
}
