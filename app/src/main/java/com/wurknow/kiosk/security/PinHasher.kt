package com.wurknow.kiosk.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2-HMAC-SHA256, built into Android. The server must hash employee PINs the same way
 * (same salt and iterations) for offline PIN checks to match. Switch both sides together if
 * the backend prefers bcrypt or Argon2.
 */
object PinHasher {
    private const val ITERATIONS = 60_000
    private const val KEY_BITS = 256

    fun hash(secret: String, salt: String): String {
        val spec = PBEKeySpec(secret.toCharArray(), salt.toByteArray(), ITERATIONS, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun matches(secret: String, salt: String, expected: String): Boolean =
        MessageDigest.isEqual(hash(secret, salt).toByteArray(), expected.toByteArray())

    fun newSalt(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Base64.getEncoder().encodeToString(bytes)
    }
}
