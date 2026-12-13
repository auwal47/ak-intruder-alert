package com.akauwal.intruderalert.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PBKDF2-HMAC-SHA256 with a random per-password salt. Stored as "iterations:saltB64:hashB64". */
object PasswordHasher {
    const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private val rng = SecureRandom()

    fun create(secret: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val hash = derive(secret.toCharArray(), salt, iterations)
        val enc = Base64.getEncoder()
        return "$iterations:${enc.encodeToString(salt)}:${enc.encodeToString(hash)}"
    }

    fun verify(secret: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations < 1) return false
        return try {
            val dec = Base64.getDecoder()
            val salt = dec.decode(parts[1])
            val expected = dec.decode(parts[2])
            val actual = derive(secret.toCharArray(), salt, iterations)
            MessageDigest.isEqual(expected, actual) // constant-time comparison
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    private fun derive(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
