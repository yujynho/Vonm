package com.example.network

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge client-side encryption for optional Instagram session sync to Supabase.
 *
 * Uses PBKDF2WithHmacSHA256 (120,000 iterations, random 16-byte salt) to derive an AES-256 key
 * from a user-supplied passphrase, then encrypts the compact session JSON using AES/GCM/NoPadding
 * with a random 12-byte IV and 128-bit authentication tag.
 *
 * Format: "igenc1:<base64(salt[16] || iv[12] || ciphertext+tag)>"
 */
object InstagramCloudCrypto {
    private const val PREFIX = "igenc1:"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val MIN_PASSPHRASE_LENGTH = 6
    const val MAX_ENCRYPTED_PAYLOAD_LENGTH = 4096

    fun validatePassphrase(passphrase: String): String? {
        return when {
            passphrase.length < MIN_PASSPHRASE_LENGTH ->
                "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters."
            passphrase.length > 128 ->
                "Passphrase is too long."
            else -> null
        }
    }

    fun encrypt(plainText: String, passphrase: String): Result<String> {
        val passphraseError = validatePassphrase(passphrase)
        if (passphraseError != null) return Result.failure(IllegalArgumentException(passphraseError))
        if (plainText.isBlank()) return Result.failure(IllegalArgumentException("Session data is empty."))

        return runCatching {
            val random = SecureRandom()
            val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
            val iv = ByteArray(IV_BYTES).also(random::nextBytes)
            val key = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

            val combined = ByteArray(SALT_BYTES + IV_BYTES + cipherBytes.size)
            System.arraycopy(salt, 0, combined, 0, SALT_BYTES)
            System.arraycopy(iv, 0, combined, SALT_BYTES, IV_BYTES)
            System.arraycopy(cipherBytes, 0, combined, SALT_BYTES + IV_BYTES, cipherBytes.size)

            val encoded = PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            if (encoded.length > MAX_ENCRYPTED_PAYLOAD_LENGTH) {
                error("Encrypted session payload exceeds safe limit.")
            }
            encoded
        }
    }

    fun decrypt(payload: String, passphrase: String): Result<String> {
        val trimmed = payload.trim()
        if (!trimmed.startsWith(PREFIX)) {
            return Result.failure(IllegalArgumentException("Unsupported encrypted session format."))
        }
        if (trimmed.length > MAX_ENCRYPTED_PAYLOAD_LENGTH) {
            return Result.failure(IllegalArgumentException("Encrypted session payload is too large."))
        }
        if (passphrase.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your sync passphrase."))
        }

        return runCatching {
            val rawBase64 = trimmed.removePrefix(PREFIX)
            val combined = Base64.decode(rawBase64, Base64.NO_WRAP)
            if (combined.size <= SALT_BYTES + IV_BYTES + 16) {
                error("Encrypted session payload is corrupted.")
            }
            val salt = combined.copyOfRange(0, SALT_BYTES)
            val iv = combined.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
            val cipherBytes = combined.copyOfRange(SALT_BYTES + IV_BYTES, combined.size)

            val key = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.recoverCatching {
            throw IllegalArgumentException("Incorrect passphrase or corrupted cloud session.")
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            return SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
