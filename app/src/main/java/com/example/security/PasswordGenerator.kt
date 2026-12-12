package com.example.security

import java.security.SecureRandom
import kotlin.math.log2

enum class PasswordStrengthLevel(val label: String, val scoreFraction: Float) {
    CRITICAL("Critical", 0.15f),
    WEAK("Weak", 0.35f),
    FAIR("Fair", 0.58f),
    STRONG("Strong", 0.82f),
    FORTRESS("Fortress", 1.0f)
}

data class PasswordStrengthAnalysis(
    val level: PasswordStrengthLevel,
    val entropyBits: Int,
    val feedback: String
)

data class PasswordGeneratorConfig(
    val length: Int = 20,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeNumbers: Boolean = true,
    val includeSpecial: Boolean = true,
    val excludeAmbiguous: Boolean = true
)

object PasswordGenerator {
    private val random = SecureRandom()

    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val UPPER_CLEAR = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val LOWER_CLEAR = "abcdefghijkmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val DIGITS_CLEAR = "23456789"
    private const val SPECIAL = "!@#$%^&*()-_=+[]{}|;:,.<>?"

    fun generate(config: PasswordGeneratorConfig): String {
        val pools = mutableListOf<String>()
        if (config.includeUppercase) pools += if (config.excludeAmbiguous) UPPER_CLEAR else UPPER
        if (config.includeLowercase) pools += if (config.excludeAmbiguous) LOWER_CLEAR else LOWER
        if (config.includeNumbers) pools += if (config.excludeAmbiguous) DIGITS_CLEAR else DIGITS
        if (config.includeSpecial) pools += SPECIAL

        if (pools.isEmpty()) pools += LOWER_CLEAR
        val safeLength = config.length.coerceIn(6, 64)
        val combinedPool = pools.joinToString("")
        val chars = CharArray(safeLength)

        // Guarantee at least one character from each enabled pool
        pools.forEachIndexed { idx, pool ->
            if (idx < safeLength) {
                chars[idx] = pool[random.nextInt(pool.length)]
            }
        }
        for (i in pools.size.coerceAtMost(safeLength) until safeLength) {
            chars[i] = combinedPool[random.nextInt(combinedPool.length)]
        }

        // Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun evaluateStrength(password: String): PasswordStrengthAnalysis {
        if (password.isEmpty()) {
            return PasswordStrengthAnalysis(PasswordStrengthLevel.CRITICAL, 0, "Empty password")
        }
        var poolSize = 0
        if (password.any { it.isLowerCase() }) poolSize += 26
        if (password.any { it.isUpperCase() }) poolSize += 26
        if (password.any { it.isDigit() }) poolSize += 10
        if (password.any { !it.isLetterOrDigit() }) poolSize += 26
        if (poolSize == 0) poolSize = 26

        val entropy = (password.length * log2(poolSize.toDouble())).toInt()
        val hasSequentialPenalty = password.lowercase().let { lower ->
            lower == "password" || lower == "123456" || lower == "qwerty" || lower.length < 8
        }
        val adjustedEntropy = if (hasSequentialPenalty) (entropy * 0.45).toInt() else entropy

        val level = when {
            adjustedEntropy < 32 -> PasswordStrengthLevel.CRITICAL
            adjustedEntropy < 50 -> PasswordStrengthLevel.WEAK
            adjustedEntropy < 70 -> PasswordStrengthLevel.FAIR
            adjustedEntropy < 95 -> PasswordStrengthLevel.STRONG
            else -> PasswordStrengthLevel.FORTRESS
        }
        val feedback = when (level) {
            PasswordStrengthLevel.CRITICAL -> "Extremely vulnerable — replace immediately"
            PasswordStrengthLevel.WEAK -> "Too short or predictable — add length & variety"
            PasswordStrengthLevel.FAIR -> "Moderate protection — consider 16+ characters"
            PasswordStrengthLevel.STRONG -> "Strong cryptographic entropy ($adjustedEntropy bits)"
            PasswordStrengthLevel.FORTRESS -> "Maximum resistance ($adjustedEntropy bits)"
        }
        return PasswordStrengthAnalysis(level, adjustedEntropy, feedback)
    }
}
