package com.aman.auramusic.data.model

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val dateAdded: Long = 0L,
    val uri: String,
    val filePath: String,
    val artworkUri: String?,
    val mimeType: String,
    val isOnline: Boolean = false,
    val onlineId: String? = null,
    val genre: String = "",
    val year: Int = 0,
    val composer: String = "",
    val albumArtist: String = "",
    val discNumber: Int = 0,
    val trackNumber: Int = 0,
    val sizeBytes: Long = 0L,
    val modifiedSeconds: Long = 0L
)
