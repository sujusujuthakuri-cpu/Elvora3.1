package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic password hashing & constant-time verification using PBKDF2WithHmacSHA256.
 * Storage format: "pbkdf2_sha256$<iterations>$<base64Salt>$<base64Hash>"
 */
object PasswordHasher {
  private const val PREFIX = "pbkdf2_sha256"
  private const val ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val ITERATIONS = 10_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16

  private val random = SecureRandom()

  fun isHashed(stored: String): Boolean = stored.startsWith("$PREFIX$")

  fun hashPassword(plainPassword: String): String {
    val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
    val hash = pbkdf2(plainPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
    val enc = Base64.getEncoder()
    return "$PREFIX$$ITERATIONS$${enc.encodeToString(salt)}$${enc.encodeToString(hash)}"
  }

  fun verifyPassword(plainPassword: String, storedHash: String): Boolean {
    if (plainPassword.isEmpty() || storedHash.isEmpty()) return false
    if (!isHashed(storedHash)) {
      // Legacy plaintext record compatibility during transition; caller upgrades record on match.
      return MessageDigest.isEqual(
        plainPassword.toByteArray(Charsets.UTF_8),
        storedHash.toByteArray(Charsets.UTF_8)
      )
    }
    val parts = storedHash.split("$")
    if (parts.size != 4 || parts[0] != PREFIX) return false
    val iterations = parts[1].toIntOrNull() ?: return false
    val dec = Base64.getDecoder()
    val salt = try {
      dec.decode(parts[2])
    } catch (_: IllegalArgumentException) {
      return false
    }
    val expectedHash = try {
      dec.decode(parts[3])
    } catch (_: IllegalArgumentException) {
      return false
    }
    val actualHash = pbkdf2(plainPassword.toCharArray(), salt, iterations, expectedHash.size * 8)
    return MessageDigest.isEqual(actualHash, expectedHash)
  }

  private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int, bits: Int): ByteArray {
    val spec = PBEKeySpec(password, salt, iterations, bits)
    return try {
      SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}
