package com.example.data.backup

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Phase 5.6 — Authenticated Password-Protected Encrypted Backup Crypto Engine.
 *
 * Uses established Android JCA primitives exclusively (zero custom cryptographic algorithms):
 * - Key Derivation: PBKDF2WithHmacSHA256 (16-byte random salt, 210,000 iterations, 256-bit AES key)
 * - Authenticated Encryption: AES/GCM/NoPadding (12-byte random IV, 128-bit authentication tag)
 * - Associated Authenticated Data (AAD): binds envelope format, version, KDF, iterations, and cipher
 *   so any header tampering is rejected by GCM authentication.
 * - Compression: GZIP in-memory before encryption (zero plaintext temporary files written to disk).
 */
object EncryptedBackupCrypto {

    const val FORMAT_ID = "BEAST_ENCRYPTED_BACKUP"
    const val CRYPTO_VERSION = 1
    const val KDF_NAME = "PBKDF2WithHmacSHA256"
    const val CIPHER_NAME = "AES/GCM/NoPadding"
    const val DEFAULT_ITERATIONS = 210_000
    const val MIN_ITERATIONS = 100_000
    const val MAX_ITERATIONS = 1_000_000
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val KEY_BITS = 256
    const val GCM_TAG_BITS = 128
    const val MIN_PASSWORD_LENGTH = 8

    sealed class EncryptResult {
        data class Success(val envelopeJson: String, val plaintextBytes: Int) : EncryptResult()
        data class WeakPassword(val reason: String) : EncryptResult()
        data class Failure(val reason: String) : EncryptResult()
    }

    sealed class DecryptResult {
        data class Success(val plaintextJson: String, val cryptoVersion: Int) : DecryptResult()
        data class WrongPasswordOrCorrupted(val reason: String) : DecryptResult()
        data class CorruptedFormat(val reason: String) : DecryptResult()
        data class UnsupportedVersion(val foundVersion: Int) : DecryptResult()
    }

    fun isEncryptedBackupPayload(text: String): Boolean {
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            val obj = JSONObject(trimmed)
            obj.optString("format") == FORMAT_ID
        }.getOrDefault(false)
    }

    fun encryptJsonPayload(
        plaintextJson: String,
        password: CharArray,
        iterations: Int = DEFAULT_ITERATIONS
    ): EncryptResult {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return EncryptResult.WeakPassword(
                "Password must be at least $MIN_PASSWORD_LENGTH characters long."
            )
        }
        val safeIterations = iterations.coerceIn(MIN_ITERATIONS, MAX_ITERATIONS)
        var derivedKeyBytes: ByteArray? = null
        return try {
            val rawUtf8 = plaintextJson.toByteArray(Charsets.UTF_8)
            val compressed = gzipCompress(rawUtf8)

            val rng = SecureRandom()
            val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
            val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }

            derivedKeyBytes = deriveAesKeyBytes(password, salt, safeIterations)
            val secretKey = SecretKeySpec(derivedKeyBytes, "AES")
            val aadBytes = buildAad(CRYPTO_VERSION, KDF_NAME, safeIterations, CIPHER_NAME)

            val cipher = Cipher.getInstance(CIPHER_NAME)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadBytes)
            val ciphertext = cipher.doFinal(compressed)

            val envelope = JSONObject().apply {
                put("format", FORMAT_ID)
                put("cryptoVersion", CRYPTO_VERSION)
                put("kdf", KDF_NAME)
                put("iterations", safeIterations)
                put("cipher", CIPHER_NAME)
                put("compression", "GZIP")
                put("saltB64", base64Encode(salt))
                put("ivB64", base64Encode(iv))
                put("ciphertextB64", base64Encode(ciphertext))
            }
            EncryptResult.Success(
                envelopeJson = envelope.toString(2),
                plaintextBytes = rawUtf8.size
            )
        } catch (e: Exception) {
            EncryptResult.Failure("Encryption failed: ${e.message ?: "unexpected crypto error"}")
        } finally {
            derivedKeyBytes?.fill(0)
        }
    }

    fun decryptJsonPayload(
        envelopeJson: String,
        password: CharArray
    ): DecryptResult {
        if (password.isEmpty()) {
            return DecryptResult.WrongPasswordOrCorrupted("Please enter the backup password.")
        }
        val obj = runCatching { JSONObject(envelopeJson.trim()) }.getOrNull()
            ?: return DecryptResult.CorruptedFormat("File is not a valid encrypted backup container.")

        if (obj.optString("format") != FORMAT_ID) {
            return DecryptResult.CorruptedFormat("Unrecognized backup format header.")
        }
        val version = obj.optInt("cryptoVersion", -1)
        if (version != CRYPTO_VERSION) {
            return DecryptResult.UnsupportedVersion(version)
        }
        val kdf = obj.optString("kdf")
        val cipherName = obj.optString("cipher")
        val iterations = obj.optInt("iterations", -1)
        if (kdf != KDF_NAME || cipherName != CIPHER_NAME || iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            return DecryptResult.CorruptedFormat("Backup encryption parameters are invalid or tampered.")
        }

        val salt = runCatching { base64Decode(obj.getString("saltB64")) }.getOrNull()
            ?: return DecryptResult.CorruptedFormat("Corrupted salt encoding in backup envelope.")
        val iv = runCatching { base64Decode(obj.getString("ivB64")) }.getOrNull()
            ?: return DecryptResult.CorruptedFormat("Corrupted IV encoding in backup envelope.")
        val ciphertext = runCatching { base64Decode(obj.getString("ciphertextB64")) }.getOrNull()
            ?: return DecryptResult.CorruptedFormat("Corrupted ciphertext encoding in backup envelope.")

        if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.size <= 16) {
            return DecryptResult.CorruptedFormat("Backup cryptographic payload size is invalid.")
        }

        var derivedKeyBytes: ByteArray? = null
        return try {
            derivedKeyBytes = deriveAesKeyBytes(password, salt, iterations)
            val secretKey = SecretKeySpec(derivedKeyBytes, "AES")
            val aadBytes = buildAad(version, kdf, iterations, cipherName)

            val cipher = Cipher.getInstance(CIPHER_NAME)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadBytes)
            val compressed = cipher.doFinal(ciphertext)
            val plaintextBytes = gzipDecompress(compressed)
            DecryptResult.Success(
                plaintextJson = String(plaintextBytes, Charsets.UTF_8),
                cryptoVersion = version
            )
        } catch (_: AEADBadTagException) {
            DecryptResult.WrongPasswordOrCorrupted(
                "Incorrect password or the encrypted backup file has been modified/corrupted."
            )
        } catch (e: Exception) {
            DecryptResult.WrongPasswordOrCorrupted(
                "Could not decrypt backup (${e.message ?: "authentication failed"}). Check password and file integrity."
            )
        } finally {
            derivedKeyBytes?.fill(0)
        }
    }

    private fun deriveAesKeyBytes(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_NAME)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildAad(version: Int, kdf: String, iterations: Int, cipherName: String): ByteArray =
        "$FORMAT_ID|$version|$kdf|$iterations|$cipherName".toByteArray(Charsets.UTF_8)

    private fun gzipCompress(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun gzipDecompress(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(input)).use { gz ->
            val buf = ByteArray(4096)
            while (true) {
                val read = gz.read(buf)
                if (read <= 0) break
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }

    // Pure-Kotlin RFC 4648 Base64 codec (works identically on Android API 24+ and pure JVM unit tests)
    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    internal fun base64Encode(data: ByteArray): String {
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(B64_ALPHABET[(triple shr 18) and 0x3F])
            sb.append(B64_ALPHABET[(triple shr 12) and 0x3F])
            sb.append(if (i + 1 < data.size) B64_ALPHABET[(triple shr 6) and 0x3F] else '=')
            sb.append(if (i + 2 < data.size) B64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    internal fun base64Decode(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        val out = ByteArrayOutputStream((clean.length / 4) * 3)
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i])
            val c1 = decodeChar(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') -1 else decodeChar(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') -1 else decodeChar(clean[i + 3])
            out.write(((c0 shl 2) or (c1 shr 4)) and 0xFF)
            if (c2 != -1) {
                out.write((((c1 and 0x0F) shl 4) or (c2 shr 2)) and 0xFF)
            }
            if (c3 != -1) {
                out.write((((c2 and 0x03) shl 6) or c3) and 0xFF)
            }
            i += 4
        }
        return out.toByteArray()
    }

    private fun decodeChar(c: Char): Int = when (c) {
        in 'A'..'Z' -> c - 'A'
        in 'a'..'z' -> c - 'a' + 26
        in '0'..'9' -> c - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> throw IllegalArgumentException("Invalid Base64 char: $c")
    }
}
