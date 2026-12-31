package com.aman.auramusic.ui.applemusic

import android.content.SharedPreferences
import com.aman.auramusic.data.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFolderSelectionTest {

    private fun song(id: Long, folder: String) = Song(
        id = id,
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        duration = 120000L,
        uri = "content://media/external/audio/media/$id",
        filePath = "$folder/$id.flac",
        artworkUri = null,
        mimeType = "audio/flac",
        sizeBytes = 1000L + id
    )

    @Test
    fun missingPrefsDefaultToOptInNoneVisible() = runBlocking {
        val prefs = InMemorySharedPreferences()
        val selection = AudioFolderSelection.readFrom(prefs)

        assertFalse(selection.legacyExclusionMode)
        assertTrue(selection.paths.isEmpty())
        assertFalse(selection.isVisible("/Music"))
        assertFalse(prefs.data.containsKey(AudioFolderSelection.KEY_SELECTED))

        val s1 = song(1, "/Music")
        val s2 = song(2, "/Podcasts")
        var editedCount = -1
        val library = projectDeviceLibrary(listOf(s1, s2), selection) {
            editedCount = it.size
            it
        }

        assertEquals(0, editedCount)
        assertTrue(library.visible.isEmpty())
        assertEquals(mapOf("/Music" to 1, "/Podcasts" to 1), library.folders)
        assertTrue(s1.uri in library.locations && s2.filePath in library.locations)
        assertFalse(s1.canEditTags(selection))
    }

    @Test
    fun bulkAndSingleUpdatesAffectOnlyTargetPathsAndKeepNewFoldersUnchecked() {
        val initial = AudioFolderSelection.None
        val showFiltered = initial.update(listOf("/Music", "/Music/Rock"), visible = true)
        assertTrue(showFiltered.isVisible("/Music"))
        assertTrue(showFiltered.isVisible("/Music/Rock"))
        assertFalse(showFiltered.isVisible("/Downloads"))

        val hideOne = showFiltered.update(listOf("/Music/Rock"), visible = false)
        assertTrue(hideOne.isVisible("/Music"))
        assertFalse(hideOne.isVisible("/Music/Rock"))
        assertEquals(1, hideOne.visibleCount(listOf("/Music", "/Music/Rock", "/NewFolder")))

        val prefs = InMemorySharedPreferences()
        val editor = prefs.edit()
        hideOne.saveTo(editor).apply()

        val reloaded = AudioFolderSelection.readFrom(prefs)
        assertFalse(reloaded.legacyExclusionMode)
        assertTrue(reloaded.isVisible("/Music"))
        assertFalse(reloaded.isVisible("/Music/Rock"))
        assertFalse(reloaded.isVisible("/NewFolder"))
    }

    @Test
    fun legacyHiddenKeyPreservesBlacklistSemanticsIncludingEmptySet() = runBlocking {
        val emptyHiddenPrefs = InMemorySharedPreferences(
            mutableMapOf(AudioFolderSelection.KEY_HIDDEN to emptySet<String>())
        )
        val allowAll = AudioFolderSelection.readFrom(emptyHiddenPrefs)
        assertTrue(allowAll.legacyExclusionMode)
        assertTrue(allowAll.isVisible("/Music"))
        assertTrue(allowAll.isVisible("/AnyNewFolder"))

        val excludedPrefs = InMemorySharedPreferences(
            mutableMapOf(AudioFolderSelection.KEY_HIDDEN to setOf("/Private"))
        )
        val excluded = AudioFolderSelection.readFrom(excludedPrefs)
        assertTrue(excluded.legacyExclusionMode)
        assertTrue(excluded.isVisible("/Music"))
        assertFalse(excluded.isVisible("/Private"))
        assertTrue(excluded.isVisible("/NewFolder"))

        val sMusic = song(1, "/Music")
        val sPrivate = song(2, "/Private")
        val library = projectDeviceLibrary(listOf(sMusic, sPrivate), excluded)
        assertEquals(listOf(sMusic), library.visible)
        assertTrue(sMusic.canEditTags(excluded))
        assertFalse(sPrivate.canEditTags(excluded))
    }

    @Test
    fun legacyPinnedFolderAloneRemainsVisibleUntilExplicitSelectionOverridesIt() {
        val pinOnlyPrefs = InMemorySharedPreferences(
            mutableMapOf(AudioFolderSelection.KEY_PINNED_FOLDER to "/Music/Favorites")
        )
        val pinOnly = AudioFolderSelection.readFrom(pinOnlyPrefs)
        assertFalse(pinOnly.legacyExclusionMode)
        assertTrue(pinOnly.isVisible("/Music/Favorites"))
        assertFalse(pinOnly.isVisible("/Music/Other"))

        val editor = pinOnlyPrefs.edit()
        pinOnly.update(listOf("/Music/Favorites"), visible = false).saveTo(editor).apply()
        val afterUncheck = AudioFolderSelection.readFrom(pinOnlyPrefs)
        assertFalse(afterUncheck.isVisible("/Music/Favorites"))
        assertTrue(pinOnlyPrefs.contains(AudioFolderSelection.KEY_SELECTED))
    }

    @Test
    fun savingOptInSelectionRemovesLegacyHiddenKey() {
        val prefs = InMemorySharedPreferences(
            mutableMapOf(AudioFolderSelection.KEY_HIDDEN to setOf("/Private"))
        )
        val optIn = AudioFolderSelection(paths = setOf("/Music"), legacyExclusionMode = false)
        optIn.saveTo(prefs.edit()).apply()

        assertEquals(setOf("/Music"), prefs.getStringSet(AudioFolderSelection.KEY_SELECTED, null))
        assertFalse(prefs.contains(AudioFolderSelection.KEY_HIDDEN))
    }
}

private class InMemorySharedPreferences(
    val data: MutableMap<String, Any?> = mutableMapOf()
) : SharedPreferences {
    override fun getAll(): MutableMap<String, *> = HashMap(data)
    override fun getString(key: String?, defValue: String?): String? =
        (data[key] as? String) ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (data[key] as? Set<String>)?.toMutableSet() ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = data.containsKey(key)
    override fun edit(): SharedPreferences.Editor = InMemoryEditor(data)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private class InMemoryEditor(private val target: MutableMap<String, Any?>) : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var clearAll = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
            if (key != null) pending[key] = values?.toSet()
        }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) pending[key] = REMOVE }
        override fun clear() = apply { clearAll = true; pending.clear() }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clearAll) target.clear()
            pending.forEach { (k, v) ->
                if (v === REMOVE) target.remove(k) else target[k] = v
            }
            pending.clear()
            clearAll = false
        }
    }

    private object REMOVE
}
