package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryQueryTest {
    private val first = OnlineSong("1", "Opening", "Band", "Zulu")
    private val second = OnlineSong("2", "Finale", "Guest", "Zulu")
    private val other = OnlineSong("3", "Intro", "Trio", "alpha")
    private val buckets = listOf(first, second, other).groupBy { it.album }

    @Test fun laterMemberMatchesKeepOriginalRepresentative() {
        for (query in listOf("  fiNAle ", "guest", "concerts")) {
            val rows = matchingLibraryGroups(buckets) {
                it.matchesLibraryQuery(query, if (it == second) "Music/Concerts" else "Music")
            }
            assertEquals(listOf(first), rows)
        }
    }

    @Test fun groupsStayOrderedAndAppearOnlyOnce() {
        assertEquals(listOf(other, first), matchingLibraryGroups(buckets) { it.matchesLibraryQuery("  ", "") })
        assertEquals(listOf(first), matchingLibraryGroups(buckets) { it.matchesLibraryQuery("zulu", "") })
        assertTrue(matchingLibraryGroups(buckets) { it.matchesLibraryQuery("missing", "") }.isEmpty())
    }

    @Test fun individualSongsDoNotInheritOtherMembersMatches() {
        assertFalse(first.matchesLibraryQuery("Finale", "Music"))
        assertTrue(second.matchesLibraryQuery("Finale", "Music"))
    }

    @Test fun pinnedFolderUsesFullPathAndNeverFallsBackToOtherTracks() {
        val folders = mapOf(first.id to "/sd/Music", second.id to "/phone/Music")
        val tracks = listOf(first, second, other)
        assertEquals(listOf(second), pinnedTracks(tracks, folders, "/phone/Music"))
        assertTrue(pinnedTracks(tracks, folders, null).isEmpty())
        assertTrue(pinnedTracks(tracks, folders, "/removed/Music").isEmpty())
    }

    @Test fun foldersAndArtistsMatchLaterTracksToo() {
        val tracks = listOf(first, second.copy(artist = first.artist))
        for (groups in listOf(tracks.groupBy { it.artist }, tracks.groupBy { "/phone/Music" })) {
            assertEquals(listOf(first), matchingLibraryGroups(groups) { it.matchesLibraryQuery("Finale", "") })
        }
    }
}
