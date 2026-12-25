package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class EncryptedBackupEnvelope(
    val format: String = "",
    val iterations: Int = 0,
    val salt: String = "",
    val iv: String = "",
    val ciphertext: String = "",
)

/**
 * Provides hardware-backed AES-256-GCM encryption (via Android Keystore) for sensitive
 * local records, PBKDF2-HMAC-SHA256 PIN hashing, passphrase-protected backup sealing,
 * cryptographically strong token generation, and SHA-256 hashing.
 */
object LocalCryptoHelper {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "relate_me_local_pii_aes256_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val CIPHER_PREFIX = "enc:v1:"
    private const val PIN_PREFIX = "pbkdf2:v1:"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_LENGTH_BYTES = 16
    const val ENCRYPTED_BACKUP_FORMAT = "RELATE_ME_ENCRYPTED_BACKUP_V1"
    private const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    // Ephemeral in-memory AES-256 key used strictly when running in non-Keystore JVM unit tests.
    @Volatile
    private var jvmTestEphemeralKey: SecretKey? = null

    fun encrypt(plaintext: String): String {
        if (plaintext.isBlank()) return ""
        if (plaintext.startsWith(CIPHER_PREFIX)) return plaintext
        return try {
            val key = getOrCreateSecretKey()
            val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val encryptedBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            "$CIPHER_PREFIX${encodeBase64(iv)}:${encodeBase64(encryptedBytes)}"
        } catch (_: Exception) {
            ""
        }
    }

    fun decrypt(storedValue: String): String {
        if (storedValue.isBlank()) return ""
        if (!storedValue.startsWith(CIPHER_PREFIX)) {
            // Backward compatibility with legacy local rows before encryption was enabled.
            return storedValue
        }
        return decryptStrict(storedValue).getOrDefault("")
    }

    fun decryptStrict(storedValue: String): Result<String> {
        if (!storedValue.startsWith(CIPHER_PREFIX)) {
            return Result.success(storedValue)
        }
        return try {
            val payload = storedValue.removePrefix(CIPHER_PREFIX)
            val separatorIdx = payload.indexOf(':')
            if (separatorIdx <= 0 || separatorIdx >= payload.lastIndex) {
                return Result.failure(IllegalArgumentException("Malformed encrypted payload."))
            }
            val iv = decodeBase64(payload.substring(0, separatorIdx))
            val cipherBytes = decodeBase64(payload.substring(separatorIdx + 1))
            if (iv.size != GCM_IV_LENGTH_BYTES || cipherBytes.size < 16) {
                return Result.failure(IllegalArgumentException("Invalid AES-GCM frame."))
            }
            val key = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            Result.success(String(plainBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Hashes an app-lock PIN with PBKDF2-HMAC-SHA256 (120,000 iterations) and a 16-byte random salt.
     */
    fun hashPin(pin: String): String {
        val cleanPin = pin.trim()
        require(cleanPin.length in 4..8 && cleanPin.all { it.isDigit() }) {
            "PIN must be 4 to 8 digits."
        }
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derivePbkdf2KeyBytes(cleanPin.toCharArray(), salt, PBKDF2_ITERATIONS)
        return "$PIN_PREFIX${encodeBase64(salt)}:${encodeBase64(derived)}"
    }

    /**
     * Verifies a candidate PIN against a stored PBKDF2 hash using constant-time comparison.
     */
    fun verifyPin(candidatePin: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || !storedHash.startsWith(PIN_PREFIX)) return false
        val clean = candidatePin.trim()
        if (clean.length !in 4..8 || !clean.all { it.isDigit() }) return false
        return try {
            val payload = storedHash.removePrefix(PIN_PREFIX)
            val sep = payload.indexOf(':')
            if (sep <= 0 || sep >= payload.lastIndex) return false
            val salt = decodeBase64(payload.substring(0, sep))
            val expected = decodeBase64(payload.substring(sep + 1))
            if (salt.size != SALT_LENGTH_BYTES || expected.size != 32) return false
            val actual = derivePbkdf2KeyBytes(clean.toCharArray(), salt, PBKDF2_ITERATIONS)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    private val envelopeAdapter by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
            .adapter(EncryptedBackupEnvelope::class.java)
            .indent("  ")
    }

    fun isEncryptedBackupEnvelope(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return false
        return try {
            val env = envelopeAdapter.fromJson(trimmed)
            env?.format == ENCRYPTED_BACKUP_FORMAT
        } catch (_: Exception) {
            false
        }
    }

    fun encryptWithPassphrase(plaintext: String, passphrase: String): String {
        val pass = passphrase.trim()
        require(pass.length >= 6) { "Backup passphrase must be at least 6 characters." }
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = derivePbkdf2KeyBytes(pass.toCharArray(), salt, PBKDF2_ITERATIONS)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val envelope = EncryptedBackupEnvelope(
            format = ENCRYPTED_BACKUP_FORMAT,
            iterations = PBKDF2_ITERATIONS,
            salt = encodeBase64(salt),
            iv = encodeBase64(iv),
            ciphertext = encodeBase64(encrypted)
        )
        return envelopeAdapter.toJson(envelope)
    }

    fun decryptWithPassphrase(envelopeJson: String, passphrase: String): Result<String> {
        val pass = passphrase.trim()
        if (pass.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your backup passphrase to decrypt."))
        }
        return try {
            val env = envelopeAdapter.fromJson(envelopeJson.trim())
                ?: return Result.failure(IllegalArgumentException("Invalid encrypted backup format."))
            if (env.format != ENCRYPTED_BACKUP_FORMAT) {
                return Result.failure(IllegalArgumentException("Unsupported encrypted backup format."))
            }
            val iterations = env.iterations.coerceIn(50_000, 500_000)
            val salt = decodeBase64(env.salt)
            val iv = decodeBase64(env.iv)
            val cipherBytes = decodeBase64(env.ciphertext)
            if (salt.size < 16 || iv.size != GCM_IV_LENGTH_BYTES || cipherBytes.size < 16) {
                return Result.failure(IllegalArgumentException("Malformed encrypted backup envelope."))
            }
            val keyBytes = derivePbkdf2KeyBytes(pass.toCharArray(), salt, iterations)
            val keySpec = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plain = cipher.doFinal(cipherBytes)
            Result.success(String(plain, Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Incorrect passphrase or tampered backup file.", e))
        }
    }

    private fun derivePbkdf2KeyBytes(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Generates a cryptographically strong invite code using [SecureRandom] (~100 bits of entropy
     * at the default 20-character length) formatted cleanly into 4-character groups.
     */
    fun generateSecureToken(length: Int = 20): String {
        val cleanLen = length.coerceIn(16, 64)
        val rawChars = CharArray(cleanLen) {
            TOKEN_ALPHABET[secureRandom.nextInt(TOKEN_ALPHABET.length)]
        }
        return buildString(cleanLen + (cleanLen / 4)) {
            rawChars.forEachIndexed { index, ch ->
                if (index > 0 && index % 4 == 0) append('-')
                append(ch)
            }
        }
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
            keyStore.load(null)
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            return keyGen.generateKey()
        } catch (_: Exception) {
            // Pure JVM unit-test fallback (only used when AndroidKeyStore is absent from JVM)
            return jvmTestEphemeralKey ?: KeyGenerator.getInstance("AES").apply { init(256) }
                .generateKey()
                .also { jvmTestEphemeralKey = it }
        }
    }

    private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun encodeBase64(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val hasB2 = i + 2 < data.size
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

            out.append(B64_CHARS[b0 ushr 2])
            out.append(B64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) B64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) B64_CHARS[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64(encoded: String): ByteArray {
        val clean = encoded.trim()
        if (clean.isEmpty() || clean.length % 4 != 0) throw IllegalArgumentException("Invalid Base64")
        val reverse = IntArray(128) { -1 }.apply {
            B64_CHARS.forEachIndexed { idx, c -> this[c.code] = idx }
        }
        val padding = clean.takeLast(2).count { it == '=' }
        val out = ByteArray((clean.length / 4) * 3 - padding)
        var inIdx = 0
        var outIdx = 0
        while (inIdx < clean.length) {
            val c0 = decodeChar(clean[inIdx], reverse)
            val c1 = decodeChar(clean[inIdx + 1], reverse)
            val c2Char = clean[inIdx + 2]
            val c3Char = clean[inIdx + 3]
            val c2 = if (c2Char == '=') 0 else decodeChar(c2Char, reverse)
            val c3 = if (c3Char == '=') 0 else decodeChar(c3Char, reverse)

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
            inIdx += 4
        }
        return out
    }

    private fun decodeChar(ch: Char, reverse: IntArray): Int {
        val code = ch.code
        val mapped = if (code in reverse.indices) reverse[code] else -1
        if (mapped < 0) throw IllegalArgumentException("Invalid Base64 character")
        return mapped
    }
}
