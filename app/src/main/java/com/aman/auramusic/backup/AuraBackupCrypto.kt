package com.aman.auramusic.backup

import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object AuraBackupCrypto {
    const val FORMAT_ENCRYPTED = "aura-backup-enc"
    const val ENVELOPE_VERSION = 1
    const val KDF_NAME = "PBKDF2WithHmacSHA256"
    const val CIPHER_NAME = "AES/GCM/NoPadding"
    const val DEFAULT_ITERATIONS = 210_000
    const val MIN_ITERATIONS = 100_000
    const val MAX_ITERATIONS = 1_000_000
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val KEY_BITS = 256
    const val MIN_PASSPHRASE_LENGTH = 4
    const val MAX_PASSPHRASE_LENGTH = 256
    const val MAX_ENCRYPTED_BYTES = ((AuraBackupCodec.MAX_BACKUP_BYTES.toLong() * 4L) / 3L) + 4096L

    sealed class DecryptResult {
        data class Success(val plaintext: String) : DecryptResult()
        data class Failure(val error: BackupError) : DecryptResult()
    }

    fun isEncrypted(raw: String): Boolean {
        if (raw.isBlank() || raw.length.toLong() > MAX_ENCRYPTED_BYTES) return false
        if (!raw.contains("\"$FORMAT_ENCRYPTED\"")) return false
        if (raw.toByteArray(Charsets.UTF_8).size > MAX_ENCRYPTED_BYTES) return false
        return try {
            JSONObject(raw).optString("format", "") == FORMAT_ENCRYPTED
        } catch (_: JSONException) {
            false
        }
    }

    fun encrypt(
        plaintext: String,
        passphrase: CharArray,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        require(passphrase.size in MIN_PASSPHRASE_LENGTH..MAX_PASSPHRASE_LENGTH) {
            "Passphrase must be between $MIN_PASSPHRASE_LENGTH and $MAX_PASSPHRASE_LENGTH characters."
        }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "Iteration count must be between $MIN_ITERATIONS and $MAX_ITERATIONS."
        }
        val plainBytes = plaintext.toByteArray(Charsets.UTF_8)
        require(plainBytes.size <= AuraBackupCodec.MAX_BACKUP_BYTES) {
            "Backup exceeds maximum allowed size."
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val passCopy = passphrase.copyOf()
        val spec = PBEKeySpec(passCopy, salt, iterations, KEY_BITS)
        var keyBytes = ByteArray(0)
        var aad = ByteArray(0)
        return try {
            keyBytes = SecretKeyFactory.getInstance(KDF_NAME).generateSecret(spec).encoded
            aad = buildAad(ENVELOPE_VERSION, iterations, salt)
            val cipher = Cipher.getInstance(CIPHER_NAME)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(plainBytes)
            val encoder = Base64.getEncoder()
            JSONObject()
                .put("format", FORMAT_ENCRYPTED)
                .put("version", ENVELOPE_VERSION)
                .put("kdf", KDF_NAME)
                .put("iterations", iterations)
                .put("saltB64", encoder.encodeToString(salt))
                .put("ivB64", encoder.encodeToString(iv))
                .put("ciphertextB64", encoder.encodeToString(ciphertext))
                .toString()
        } finally {
            spec.clearPassword()
            passCopy.fill('\u0000')
            keyBytes.fill(0)
            plainBytes.fill(0)
            aad.fill(0)
        }
    }

    fun decrypt(raw: String, passphrase: CharArray): DecryptResult {
        if (raw.length.toLong() > MAX_ENCRYPTED_BYTES || raw.toByteArray(Charsets.UTF_8).size > MAX_ENCRYPTED_BYTES) {
            return DecryptResult.Failure(BackupError.SizeLimitExceeded(MAX_ENCRYPTED_BYTES))
        }
        if (passphrase.isEmpty()) {
            return DecryptResult.Failure(BackupError.WrongPassphrase("Passphrase is required."))
        }
        val obj = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            return DecryptResult.Failure(BackupError.CorruptedBackup())
        }
        if (obj.optString("format", "") != FORMAT_ENCRYPTED) {
            return DecryptResult.Failure(BackupError.InvalidFormat())
        }
        val version = (obj.opt("version") as? Number)?.toInt()
            ?: return DecryptResult.Failure(BackupError.InvalidFormat())
        if (version != ENVELOPE_VERSION) {
            return DecryptResult.Failure(BackupError.UnsupportedVersion(version))
        }
        if (obj.optString("kdf", "") != KDF_NAME) {
            return DecryptResult.Failure(BackupError.InvalidFormat())
        }
        val iterations = (obj.opt("iterations") as? Number)?.toInt()
            ?: return DecryptResult.Failure(BackupError.InvalidFormat())
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            return DecryptResult.Failure(BackupError.InvalidFormat("Unsupported key derivation iteration count."))
        }
        val decoder = Base64.getDecoder()
        val salt = try {
            decoder.decode(obj.optString("saltB64", ""))
        } catch (_: IllegalArgumentException) {
            return DecryptResult.Failure(BackupError.CorruptedBackup())
        }
        val iv = try {
            decoder.decode(obj.optString("ivB64", ""))
        } catch (_: IllegalArgumentException) {
            return DecryptResult.Failure(BackupError.CorruptedBackup())
        }
        val ciphertext = try {
            decoder.decode(obj.optString("ciphertextB64", ""))
        } catch (_: IllegalArgumentException) {
            return DecryptResult.Failure(BackupError.CorruptedBackup())
        }
        if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.size < TAG_BITS / 8) {
            return DecryptResult.Failure(BackupError.CorruptedBackup())
        }

        val passCopy = passphrase.copyOf()
        val spec = PBEKeySpec(passCopy, salt, iterations, KEY_BITS)
        var keyBytes = ByteArray(0)
        var aad = ByteArray(0)
        var plaintextBytes = ByteArray(0)
        return try {
            keyBytes = SecretKeyFactory.getInstance(KDF_NAME).generateSecret(spec).encoded
            aad = buildAad(version, iterations, salt)
            val cipher = Cipher.getInstance(CIPHER_NAME)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad)
            plaintextBytes = cipher.doFinal(ciphertext)
            if (plaintextBytes.size > AuraBackupCodec.MAX_BACKUP_BYTES) {
                DecryptResult.Failure(BackupError.SizeLimitExceeded(AuraBackupCodec.MAX_BACKUP_BYTES.toLong()))
            } else {
                DecryptResult.Success(String(plaintextBytes, Charsets.UTF_8))
            }
        } catch (_: AEADBadTagException) {
            DecryptResult.Failure(BackupError.WrongPassphrase())
        } catch (_: GeneralSecurityException) {
            DecryptResult.Failure(BackupError.CorruptedBackup())
        } finally {
            spec.clearPassword()
            passCopy.fill('\u0000')
            keyBytes.fill(0)
            aad.fill(0)
            plaintextBytes.fill(0)
        }
    }

    private fun buildAad(version: Int, iterations: Int, salt: ByteArray): ByteArray {
        val header = "$FORMAT_ENCRYPTED|$version|$iterations|".toByteArray(Charsets.UTF_8)
        return ByteArray(header.size + salt.size).also {
            System.arraycopy(header, 0, it, 0, header.size)
            System.arraycopy(salt, 0, it, header.size, salt.size)
        }
    }
}
