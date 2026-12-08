package com.tableguard.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2WithHmacSHA256 hasher with constant-time verification for Brother Pass.
 */
object SecurityHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val secureRandom = SecureRandom()

    data class HashedPassword(
        val hash: String,
        val salt: String
    )

    fun hashPassword(password: String): HashedPassword {
        require(password.isNotBlank()) { "Brother Pass cannot be empty or blank." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hashBytes = deriveKey(password, salt)
        return HashedPassword(
            hash = Base64.getEncoder().encodeToString(hashBytes),
            salt = Base64.getEncoder().encodeToString(salt)
        )
    }

    fun verifyPassword(
        candidate: String,
        storedHash: String,
        storedSalt: String
    ): Boolean {
        if (candidate.isEmpty() || storedHash.isEmpty() || storedSalt.isEmpty()) {
            return false
        }
        val expectedHashBytes = decodeBase64OrNull(storedHash) ?: return false
        val saltBytes = decodeBase64OrNull(storedSalt) ?: return false
        if (expectedHashBytes.isEmpty() || saltBytes.isEmpty()) {
            return false
        }
        val computedHashBytes = deriveKey(candidate, saltBytes)
        return MessageDigest.isEqual(computedHashBytes, expectedHashBytes)
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun decodeBase64OrNull(encoded: String): ByteArray? = try {
        Base64.getDecoder().decode(encoded)
    } catch (_: IllegalArgumentException) {
        null
    }
}
