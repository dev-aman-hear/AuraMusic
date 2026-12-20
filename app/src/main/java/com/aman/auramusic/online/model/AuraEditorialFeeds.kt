package com.aman.auramusic.online.model

import java.util.Calendar

data class AuraMoodStop(
    val id: String,
    val phase: String,
    val title: String,
    val subtitle: String,
    val query: String,
    val startHex: Long,
    val endHex: Long
)

data class AuraHomeFeed(
    val year: Int = Calendar.getInstance().get(Calendar.YEAR),
    val newAlbums: List<OnlineSong> = emptyList(),
    val topSongsOfYear: List<OnlineSong> = emptyList(),
    val bestNewSongs: List<OnlineSong> = emptyList(),
    val newThisWeek: List<OnlineSong> = emptyList(),
    val recentReleases: List<OnlineSong> = emptyList(),
    val updatedPlaylists: List<OnlinePlaylist> = emptyList(),
    val trendingSongs: List<OnlineSong> = emptyList(),
    val everyoneListening: List<OnlineSong> = emptyList(),
    val shaadiSeason: List<OnlineSong> = emptyList(),
    val dailyTop100: List<OnlineSong> = emptyList(),
    val cityCharts: List<String> = DEFAULT_CITY_CHARTS
)

data class AuraExploreFeed(
    val newReleases: List<OnlineSong> = emptyList(),
    val samples: List<OnlineSong> = emptyList(),
    val podcasts: List<OnlineSong> = emptyList(),
    val freshCurrents: List<OnlineSong> = emptyList(),
    val trackOfTheMoment: OnlineSong? = null,
    val moodJourney: List<AuraMoodStop> = DEFAULT_MOOD_JOURNEY
)

val DEFAULT_CITY_CHARTS = listOf(
    "Delhi",
    "Mumbai",
    "Bengaluru",
    "London",
    "New York",
    "Tokyo"
)

val DEFAULT_MOOD_JOURNEY = listOf(
    AuraMoodStop("morning", "06:00", "Morning Spark", "Bright hooks & wake-up energy", "Morning feel good pop hits", 0xFFF2994A, 0xFFEB5757),
    AuraMoodStop("afternoon", "13:00", "Afternoon Flow", "Steady beats to lock in", "Focus upbeat indie electronic", 0xFF2D9CDB, 0xFF56CCF2),
    AuraMoodStop("golden", "18:00", "Golden Hour", "Warm grooves & sunset R&B", "Sunset chill R&B songs", 0xFFBB6BD9, 0xFFF2994A),
    AuraMoodStop("midnight", "23:00", "Midnight Drift", "Late-night ambient & slow cuts", "Late night chill lofi hits", 0xFF1A237E, 0xFF4A148C)
)
