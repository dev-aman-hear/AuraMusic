package com.aman.auramusic.backup

enum class BackupSection(
    val label: String,
    val description: String,
    val defaultIncluded: Boolean = true
) {
    LIBRARY(
        label = "Library & Liked",
        description = "Liked songs, saved songs, albums, and artists"
    ),
    PLAYLISTS(
        label = "Playlists",
        description = "Custom playlists, track lists, and imported IDs"
    ),
    SMART_PLAYLISTS(
        label = "Smart Playlists",
        description = "Saved smart playlist rules"
    ),
    HISTORY_AND_COUNTS(
        label = "History & Play Counts",
        description = "Listening history, timestamps, listen details, and play counts"
    ),
    APPEARANCE(
        label = "Appearance & Studio",
        description = "Theme, glass settings, Player Studio, navigation bar, and custom palettes"
    ),
    AUDIO(
        label = "Audio & Equalizer",
        description = "Equalizer, Audio Pro DSP, playback options, and download preferences"
    ),
    LYRICS_SYNC(
        label = "Lyrics Sync Offsets",
        description = "Per-song lyrics timing adjustments"
    ),
    IMPORTED_LYRICS(
        label = "Imported Lyrics",
        description = "Manually imported custom lyrics files"
    ),
    LOCAL_TAGS(
        label = "Local Tag Overrides",
        description = "Device-specific tag edits and covers tied to MediaStore IDs",
        defaultIncluded = false
    ),
    APP_SETTINGS(
        label = "App Settings",
        description = "Library display pins, hidden categories, and app preferences"
    )
}

enum class RestoreMode {
    MERGE,
    REPLACE
}

sealed class BackupError(val message: String) {
    class WrongPassphrase(
        message: String = "Incorrect passphrase or tampered backup."
    ) : BackupError(message)

    class CorruptedBackup(
        message: String = "Backup file is corrupted or incomplete."
    ) : BackupError(message)

    class UnsupportedVersion(
        val version: Int,
        message: String = "Unsupported backup schema version: $version."
    ) : BackupError(message)

    class SizeLimitExceeded(
        val limitBytes: Long,
        message: String = "Backup exceeds the maximum allowed size."
    ) : BackupError(message)

    class InvalidFormat(
        message: String = "Selected file is not a valid Aura Music backup."
    ) : BackupError(message)
}

sealed class TypedPrefValue {
    data class BoolValue(val value: Boolean) : TypedPrefValue()
    data class IntValue(val value: Int) : TypedPrefValue()
    data class LongValue(val value: Long) : TypedPrefValue()
    data class FloatValue(val value: Float) : TypedPrefValue()
    data class StringValue(val value: String) : TypedPrefValue()
    data class StringSetValue(val value: Set<String>) : TypedPrefValue()
}

data class BackupSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val durationSeconds: Long = 0L,
    val source: String = "YOUTUBE",
    val streamUrl: String = "",
    val bitrate: String = "",
    val format: String = "",
    val extractorTier: String = "",
    val audioCodec: String = "",
    val localSizeBytes: Long = 0L,
    val localDurationMs: Long = 0L,
    val originalLocalTags: String? = null
)

data class BackupListenDetail(
    val ms: Long,
    val outcome: String
)

data class BackupLibraryData(
    val likedSongs: List<BackupSong> = emptyList(),
    val librarySongs: List<BackupSong> = emptyList(),
    val albums: List<Pair<String, String>> = emptyList(),
    val artists: List<Pair<String, String>> = emptyList(),
    val localOnlyMode: Boolean? = null,
    val allowedLocalFolders: Set<String>? = null
)

data class BackupPlaylist(
    val name: String,
    val songs: List<BackupSong>,
    val browseId: String? = null
)

data class BackupPlaylistsData(
    val pairs: List<Pair<String, String>> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList()
)

data class BackupHistoryData(
    val recentSongs: List<BackupSong> = emptyList(),
    val timestamps: Map<String, Long> = emptyMap(),
    val listenDetails: Map<String, BackupListenDetail> = emptyMap(),
    val playCounts: Map<String, Int> = emptyMap()
)

data class BackupAppearanceData(
    val libraryPrefs: Map<String, TypedPrefValue> = emptyMap(),
    val themeEnginePrefs: Map<String, TypedPrefValue> = emptyMap(),
    val playerStudioPrefs: Map<String, TypedPrefValue> = emptyMap()
)

data class BackupAudioData(
    val audioQualityBitrate: String? = null,
    val playbackOptions: Map<String, TypedPrefValue> = emptyMap(),
    val downloadSettings: Map<String, TypedPrefValue> = emptyMap()
)

data class BackupAppSettingsData(
    val libraryDisplayPrefs: Map<String, TypedPrefValue> = emptyMap(),
    val dataStorePrefs: Map<String, TypedPrefValue> = emptyMap()
)

data class BackupImportedLyric(
    val fileName: String,
    val contentJson: String
)

data class BackupLocalTag(
    val fileName: String,
    val contentJson: String,
    val coverFileName: String? = null,
    val coverBase64: String? = null
)

data class AuraBackupEnvelope(
    val schemaVersion: Int = AuraBackupCodec.SCHEMA_VERSION,
    val createdAt: Long,
    val appVersion: String,
    val includedSections: Set<BackupSection>,
    val library: BackupLibraryData? = null,
    val playlists: BackupPlaylistsData? = null,
    val smartPlaylistsJson: String? = null,
    val history: BackupHistoryData? = null,
    val appearance: BackupAppearanceData? = null,
    val audio: BackupAudioData? = null,
    val lyricsSyncJson: String? = null,
    val importedLyrics: List<BackupImportedLyric>? = null,
    val localTags: List<BackupLocalTag>? = null,
    val appSettings: BackupAppSettingsData? = null
)

data class BackupSummary(
    val createdAt: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val encrypted: Boolean,
    val sectionCounts: Map<BackupSection, Int>,
    val warnings: List<String>
)

data class RestoreResult(
    val restoredSections: Set<BackupSection>,
    val itemsRestored: Int,
    val warnings: List<String>
)
