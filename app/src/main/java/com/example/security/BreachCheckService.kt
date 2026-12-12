package com.example.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed interface BreachCheckResult {
    data class Safe(val checkedPrefix: String) : BreachCheckResult
    data class Compromised(val breachCount: Int) : BreachCheckResult
    data class Unavailable(val reason: String) : BreachCheckResult
}

/**
 * Privacy-preserving k-Anonymity compromised credential check.
 * Only the first 5 hex characters of the SHA-1 hash are sent over TLS;
 * the password and full hash never leave the device.
 */
object BreachCheckService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun checkPassword(password: String): BreachCheckResult = withContext(Dispatchers.IO) {
        if (password.isBlank()) return@withContext BreachCheckResult.Unavailable("Empty password")
        val fullHash = VaultCryptoManager.sha1HexUpper(password)
        val prefix = fullHash.substring(0, 5)
        val suffix = fullHash.substring(5)
        try {
            val request = Request.Builder()
                .url("https://api.pwnedpasswords.com/range/$prefix")
                .header("Add-Padding", "true")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext BreachCheckResult.Unavailable("Service returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val matchLine = body.lineSequence().firstOrNull { line ->
                    line.startsWith(suffix, ignoreCase = true)
                }
                if (matchLine != null) {
                    val count = matchLine.substringAfter(':', "1").trim().toIntOrNull() ?: 1
                    if (count > 0) BreachCheckResult.Compromised(count) else BreachCheckResult.Safe(prefix)
                } else {
                    BreachCheckResult.Safe(prefix)
                }
            }
        } catch (e: Exception) {
            BreachCheckResult.Unavailable(e.localizedMessage ?: "Offline or unreachable")
        }
    }
}
