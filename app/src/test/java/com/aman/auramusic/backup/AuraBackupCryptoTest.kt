package com.aman.auramusic.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class AuraBackupCryptoTest {
    @Test
    fun encryptAndDecryptRoundTripWithDefaultIterations() {
        val plain = """{"format":"aura-backup","schemaVersion":1,"secretTest":"ok"}"""
        val pass = "correct-horse-battery".toCharArray()
        val encrypted = AuraBackupCrypto.encrypt(plain, pass)
        assertTrue(AuraBackupCrypto.isEncrypted(encrypted))
        assertFalse(AuraBackupCrypto.isEncrypted(plain))
        assertFalse(encrypted.contains("secretTest"))

        val result = AuraBackupCrypto.decrypt(encrypted, pass)
        assertTrue(result is AuraBackupCrypto.DecryptResult.Success)
        assertEquals(plain, (result as AuraBackupCrypto.DecryptResult.Success).plaintext)
    }

    @Test
    fun wrongPassphraseReturnsWrongPassphraseError() {
        val encrypted = AuraBackupCrypto.encrypt("payload", "pass-1234".toCharArray(), AuraBackupCrypto.MIN_ITERATIONS)
        val result = AuraBackupCrypto.decrypt(encrypted, "wrong-9999".toCharArray())
        assertTrue(result is AuraBackupCrypto.DecryptResult.Failure)
        assertTrue((result as AuraBackupCrypto.DecryptResult.Failure).error is BackupError.WrongPassphrase)
    }

    @Test
    fun tamperingWithCiphertextOrAadHeaderFailsAuthentication() {
        val pass = "my-strong-pass".toCharArray()
        val encrypted = AuraBackupCrypto.encrypt("hello world", pass, AuraBackupCrypto.MIN_ITERATIONS)

        val obj = JSONObject(encrypted)
        val cipherBytes = Base64.getDecoder().decode(obj.getString("ciphertextB64"))
        cipherBytes[0] = (cipherBytes[0].toInt() xor 0xFF).toByte()
        obj.put("ciphertextB64", Base64.getEncoder().encodeToString(cipherBytes))
        val badCipher = AuraBackupCrypto.decrypt(obj.toString(), pass)
        assertTrue(badCipher is AuraBackupCrypto.DecryptResult.Failure)
        assertTrue((badCipher as AuraBackupCrypto.DecryptResult.Failure).error is BackupError.WrongPassphrase)

        val badIterObj = JSONObject(encrypted).put("iterations", AuraBackupCrypto.MIN_ITERATIONS + 1)
        val badAad = AuraBackupCrypto.decrypt(badIterObj.toString(), pass)
        assertTrue(badAad is AuraBackupCrypto.DecryptResult.Failure)
        assertTrue((badAad as AuraBackupCrypto.DecryptResult.Failure).error is BackupError.WrongPassphrase)
    }

    @Test
    fun validatesPassphraseIterationAndEnvelopeBounds() {
        assertThrows(IllegalArgumentException::class.java) {
            AuraBackupCrypto.encrypt("x", "abc".toCharArray(), AuraBackupCrypto.MIN_ITERATIONS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AuraBackupCrypto.encrypt("x", "a".repeat(257).toCharArray(), AuraBackupCrypto.MIN_ITERATIONS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AuraBackupCrypto.encrypt("x", "valid-pass".toCharArray(), 50_000)
        }

        val badIterJson = JSONObject()
            .put("format", AuraBackupCrypto.FORMAT_ENCRYPTED)
            .put("version", 1)
            .put("kdf", AuraBackupCrypto.KDF_NAME)
            .put("iterations", 10_000)
            .put("saltB64", Base64.getEncoder().encodeToString(ByteArray(16)))
            .put("ivB64", Base64.getEncoder().encodeToString(ByteArray(12)))
            .put("ciphertextB64", Base64.getEncoder().encodeToString(ByteArray(32)))
            .toString()
        val iterResult = AuraBackupCrypto.decrypt(badIterJson, "valid-pass".toCharArray())
        assertTrue(iterResult is AuraBackupCrypto.DecryptResult.Failure)
        assertTrue((iterResult as AuraBackupCrypto.DecryptResult.Failure).error is BackupError.InvalidFormat)

        val badSaltJson = JSONObject(badIterJson)
            .put("iterations", AuraBackupCrypto.MIN_ITERATIONS)
            .put("saltB64", Base64.getEncoder().encodeToString(ByteArray(8)))
            .toString()
        val saltResult = AuraBackupCrypto.decrypt(badSaltJson, "valid-pass".toCharArray())
        assertTrue(saltResult is AuraBackupCrypto.DecryptResult.Failure)
        assertTrue((saltResult as AuraBackupCrypto.DecryptResult.Failure).error is BackupError.CorruptedBackup)
    }
}
