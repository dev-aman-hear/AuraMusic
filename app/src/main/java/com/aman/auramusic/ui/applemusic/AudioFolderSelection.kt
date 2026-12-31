package com.aman.auramusic.ui.applemusic

import android.content.SharedPreferences

internal data class AudioFolderSelection(
    val paths: Set<String> = emptySet(),
    val legacyExclusionMode: Boolean = false
) {
    val storageKey: String
        get() = if (legacyExclusionMode) KEY_HIDDEN else KEY_SELECTED

    fun isVisible(path: String): Boolean =
        if (legacyExclusionMode) path !in paths else path in paths

    fun update(targetPaths: Collection<String>, visible: Boolean): AudioFolderSelection {
        if (targetPaths.isEmpty()) return this
        val targets = targetPaths.toSet()
        val updated = if (legacyExclusionMode) {
            if (visible) paths - targets else paths + targets
        } else {
            if (visible) paths + targets else paths - targets
        }
        return if (updated == paths) this else copy(paths = updated)
    }

    fun visibleCount(allPaths: Iterable<String>): Int = allPaths.count(::isVisible)

    fun saveTo(editor: SharedPreferences.Editor): SharedPreferences.Editor {
        editor.putStringSet(storageKey, paths.toSet())
        if (!legacyExclusionMode) editor.remove(KEY_HIDDEN)
        return editor
    }

    companion object {
        const val KEY_SELECTED = "selectedFolders"
        const val KEY_HIDDEN = "hidden"
        const val KEY_PINNED_FOLDER = "pinnedFolder"

        val None = AudioFolderSelection(paths = emptySet(), legacyExclusionMode = false)

        fun readFrom(prefs: SharedPreferences): AudioFolderSelection {
            val selected = prefs.getStringSet(KEY_SELECTED, null)?.toSet()
            if (selected != null) {
                return AudioFolderSelection(paths = selected, legacyExclusionMode = false)
            }
            val hidden = prefs.getStringSet(KEY_HIDDEN, null)?.toSet()
            if (hidden != null) {
                return AudioFolderSelection(paths = hidden, legacyExclusionMode = true)
            }
            val pinned = prefs.getString(KEY_PINNED_FOLDER, null)?.takeIf { it.isNotBlank() }
            if (pinned != null) {
                return AudioFolderSelection(paths = setOf(pinned), legacyExclusionMode = false)
            }
            return None
        }
    }
}
