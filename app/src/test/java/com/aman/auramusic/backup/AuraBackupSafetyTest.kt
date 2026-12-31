package com.aman.auramusic.backup

import com.aman.auramusic.ui.applemusic.PendingBackupSave
import com.aman.auramusic.ui.applemusic.PendingSaveResolution
import com.aman.auramusic.ui.applemusic.resolvePendingBackupSave
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.Base64

class AuraBackupSafetyTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolvePendingBackupSaveFailsClosedOnMissingOrMismatchedState() {
        assertTrue(resolvePendingBackupSave(null, uriPresent = true) is PendingSaveResolution.Abort)

        val pass = "secret".toCharArray()
        assertEquals(
            PendingSaveResolution.Cancelled,
            resolvePendingBackupSave(
                PendingBackupSave(setOf(BackupSection.LIBRARY), encrypted = true, passphrase = pass),
                uriPresent = false
            )
        )
        assertArrayEquals(CharArray(pass.size) { '\u0000' }, pass)

        assertTrue(
            resolvePendingBackupSave(
                PendingBackupSave(emptySet(), encrypted = false, passphrase = null),
                uriPresent = true
            ) is PendingSaveResolution.Abort
        )

        assertTrue(
            resolvePendingBackupSave(
                PendingBackupSave(setOf(BackupSection.LIBRARY), encrypted = true, passphrase = null),
                uriPresent = true
            ) is PendingSaveResolution.Abort
        )

        val unexpectedPass = "pw".toCharArray()
        assertTrue(
            resolvePendingBackupSave(
                PendingBackupSave(setOf(BackupSection.LIBRARY), encrypted = false, passphrase = unexpectedPass),
                uriPresent = true
            ) is PendingSaveResolution.Abort
        )
        assertArrayEquals(CharArray(unexpectedPass.size) { '\u0000' }, unexpectedPass)

        val validPass = "pw1234".toCharArray()
        val ok = resolvePendingBackupSave(
            PendingBackupSave(setOf(BackupSection.PLAYLISTS), encrypted = true, passphrase = validPass),
            uriPresent = true
        )
        assertTrue(ok is PendingSaveResolution.Proceed)
        ok as PendingSaveResolution.Proceed
        assertEquals(setOf(BackupSection.PLAYLISTS), ok.sections)
        assertEquals("pw1234", String(ok.passphrase!!))
    }

    @Test
    fun restoreImportedLyricsPreservesExistingFilesOnInvalidInputOrWriteFailure() {
        val dir = tempFolder.newFolder("lyrics")
        val existingName = "000000000000000000000001.json"
        val incomingName = "000000000000000000000002.json"
        val existingFile = File(dir, existingName).apply { writeText("""{"plainLyrics":"keep"}""") }

        val invalidWarnings = mutableListOf<String>()
        val threwInvalid = try {
            restoreImportedLyricsIntoDir(
                dir = dir,
                items = listOf(
                    BackupImportedLyric(incomingName, """{"plainLyrics":"new"}"""),
                    BackupImportedLyric("../bad.json", """{"plainLyrics":"x"}""")
                ),
                mode = RestoreMode.REPLACE,
                warnings = invalidWarnings
            )
            false
        } catch (_: IOException) {
            true
        }
        assertTrue(threwInvalid)
        assertTrue(existingFile.exists())
        assertEquals("""{"plainLyrics":"keep"}""", existingFile.readText())
        assertFalse(File(dir, incomingName).exists())

        val failWarnings = mutableListOf<String>()
        val threwWriteFail = try {
            restoreImportedLyricsIntoDir(
                dir = dir,
                items = listOf(BackupImportedLyric(incomingName, """{"plainLyrics":"new"}""")),
                mode = RestoreMode.REPLACE,
                warnings = failWarnings,
                writeFile = { _, _ -> false }
            )
            false
        } catch (_: IOException) {
            true
        }
        assertTrue(threwWriteFail)
        assertTrue(existingFile.exists())
        assertEquals("""{"plainLyrics":"keep"}""", existingFile.readText())

        val okWarnings = mutableListOf<String>()
        val restored = restoreImportedLyricsIntoDir(
            dir = dir,
            items = listOf(BackupImportedLyric(incomingName, """{"plainLyrics":"new"}""")),
            mode = RestoreMode.REPLACE,
            warnings = okWarnings
        )
        assertEquals(1, restored)
        assertFalse(existingFile.exists())
        assertEquals("""{"plainLyrics":"new"}""", File(dir, incomingName).readText())
    }

    @Test
    fun restoreLocalTagsPreservesPreExistingCoverAndStaleFilesOnWriteFailure() {
        val dir = tempFolder.newFolder("tags")
        val staleTag = File(dir, "99.json").apply { writeText("""{"TITLE":"old"}""") }
        val existingCoverName = "11111111-1111-1111-1111-111111111111.jpg"
        val existingCover = File(dir, existingCoverName).apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val newCoverName = "22222222-2222-2222-2222-222222222222.jpg"
        val coverB64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3))

        val badThrown = try {
            restoreLocalTagsIntoDir(
                dir = dir,
                items = listOf(
                    BackupLocalTag("1.json", """{"TITLE":"A"}""", "bad.jpg", coverB64)
                ),
                mode = RestoreMode.REPLACE,
                warnings = mutableListOf()
            )
            false
        } catch (_: IOException) {
            true
        }
        assertTrue(badThrown)
        assertTrue(staleTag.exists())
        assertTrue(existingCover.exists())

        val existingCoverThrown = try {
            restoreLocalTagsIntoDir(
                dir = dir,
                items = listOf(
                    BackupLocalTag("1.json", """{"TITLE":"A","cover":"$existingCoverName"}""", existingCoverName, coverB64)
                ),
                mode = RestoreMode.REPLACE,
                warnings = mutableListOf(),
                writeFile = { target, bytes ->
                    if (target.name == "1.json") false else writeAtomicFile(target, bytes)
                }
            )
            false
        } catch (_: IOException) {
            true
        }
        assertTrue(existingCoverThrown)
        assertTrue(existingCover.exists())
        assertTrue(staleTag.exists())

        val newCoverThrown = try {
            restoreLocalTagsIntoDir(
                dir = dir,
                items = listOf(
                    BackupLocalTag("2.json", """{"TITLE":"B","cover":"$newCoverName"}""", newCoverName, coverB64)
                ),
                mode = RestoreMode.REPLACE,
                warnings = mutableListOf(),
                writeFile = { target, bytes ->
                    if (target.name == "2.json") false else writeAtomicFile(target, bytes)
                }
            )
            false
        } catch (_: IOException) {
            true
        }
        assertTrue(newCoverThrown)
        assertFalse(File(dir, newCoverName).exists())
        assertTrue(staleTag.exists())

        val count = restoreLocalTagsIntoDir(
            dir = dir,
            items = listOf(
                BackupLocalTag("3.json", """{"TITLE":"C","cover":"$newCoverName"}""", newCoverName, coverB64)
            ),
            mode = RestoreMode.REPLACE,
            warnings = mutableListOf()
        )
        assertEquals(1, count)
        assertFalse(staleTag.exists())
        assertFalse(existingCover.exists())
        assertTrue(File(dir, "3.json").exists())
        assertTrue(File(dir, newCoverName).exists())
    }

    @Test
    fun writeAtomicFileReplacesExistingContentCleanly() {
        val dir = tempFolder.newFolder("atomic")
        val target = File(dir, "sample.json").apply { writeText("old") }
        assertTrue(writeAtomicFile(target, "new-data".toByteArray(Charsets.UTF_8)))
        assertEquals("new-data", target.readText())
        assertEquals(listOf("sample.json"), dir.list()?.toList())
    }
}
