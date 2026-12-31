package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.os.SystemClock
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class ListenOutcome { PARTIAL, COMPLETED, SKIPPED }

data class ListenDetail(val elapsedMs: Long, val outcome: ListenOutcome)

internal fun encodeListens(details: Map<String, ListenDetail>): String = JSONObject().apply {
    details.forEach { (id, value) ->
        put(id, JSONObject().put("ms", value.elapsedMs).put("outcome", value.outcome.name))
    }
}.toString()

internal fun decodeListens(raw: String, ids: Set<String>): Map<String, ListenDetail> {
    val data = try { JSONObject(raw) } catch (_: org.json.JSONException) { return emptyMap() }
    return buildMap {
        for (id in ids) {
            val row = data.optJSONObject(id) ?: continue
            val ms = row.optLong("ms", -1L)
            val outcome = ListenOutcome.entries.firstOrNull { it.name == row.optString("outcome") } ?: continue
            if (ms >= 0L) put(id, ListenDetail(ms, outcome))
        }
    }
}

internal class ListenTracker(initial: RecentHistory) {
    var history = initial
        private set
    private var selected: String? = null
    private var started = false
    private var runningSince: Long? = null
    private var suppressed = false
    private var interrupted = false

    fun select(id: String?, now: Long, restart: Boolean = false) {
        if (id == selected && id != null && !restart) {
            pause(now)
            return
        }
        finish(if (id == null || interrupted) ListenOutcome.PARTIAL else ListenOutcome.SKIPPED, now)
        selected = id
        suppressed = false
        interrupted = false
    }

    fun playing(song: OnlineSong, now: Long, wallTime: Long): Boolean {
        if (song.id != selected || suppressed || runningSince != null) return false
        runningSince = now
        interrupted = false
        if (started) return false
        started = true
        val songs = (listOf(song.copy(lyrics = null, syncedLyrics = null)) + history.songs.filterNot { it.id == song.id }).take(100)
        val ids = songs.mapTo(hashSetOf()) { it.id }
        history = RecentHistory(songs, history.timestamps.filterKeys { it in ids } + (song.id to wallTime),
            history.details.filterKeys { it in ids } + (song.id to ListenDetail(0L, ListenOutcome.PARTIAL)))
        return true
    }

    fun checkpoint(now: Long, force: Boolean = false) {
        val since = runningSince ?: return
        val delta = (now - since).coerceAtLeast(0L)
        if (!force && delta < 15_000L) return
        val id = selected ?: return
        val previous = history.details[id] ?: return
        runningSince = now
        if (delta > 0) history = history.copy(details = history.details + (id to previous.copy(elapsedMs = previous.elapsedMs + delta)))
    }

    fun pause(now: Long) {
        checkpoint(now, true)
        runningSince = null
    }

    fun fail(now: Long) {
        pause(now)
        interrupted = true
    }

    fun complete(now: Long) {
        finish(ListenOutcome.COMPLETED, now)
        suppressed = false
    }

    private fun finish(outcome: ListenOutcome, now: Long) {
        pause(now)
        if (!started) return
        started = false
        val id = selected ?: return
        val previous = history.details[id] ?: return
        if (previous.outcome != outcome) history = history.copy(details = history.details + (id to previous.copy(outcome = outcome)))
    }

    fun replaceHistory(next: RecentHistory) {
        history = next
        val active = selected
        if (active == null || next.songs.none { it.id == active }) {
            started = false
            runningSince = null
        }
    }

    fun remove(id: String?) {
        if (id == null || id == selected) {
            runningSince = null
            started = false
            suppressed = true
        }
        history = if (id == null) RecentHistory(emptyList(), emptyMap()) else
            RecentHistory(history.songs.filterNot { it.id == id }, history.timestamps - id, history.details - id)
    }
}

internal class ListeningHistory(context: Context) {
    private val app = context.applicationContext
    private val rows = HistoryRows()
    private val state = MutableStateFlow(RecentHistory(emptyList(), emptyMap()))
    val history = state.asStateFlow()
    private lateinit var tracker: ListenTracker
    private var observedRevision = 0L
    private var closed = false

    init {
        writer.launch {
            observedRevision = persistedRevision
            val loaded = AppleMusicLibraryStore.loadHistory(app)
            tracker = ListenTracker(loaded)
            state.value = loaded
        }
    }

    private fun record(action: ListenTracker.(Long) -> Unit) {
        if (closed) return
        val now = SystemClock.elapsedRealtime()
        writer.launch {
            if (observedRevision != persistedRevision) {
                observedRevision = persistedRevision
                val loaded = AppleMusicLibraryStore.loadHistory(app)
                tracker.replaceHistory(loaded)
                state.value = loaded
            }
            val before = tracker.history
            tracker.action(now)
            val next = tracker.history
            if (before !== next) {
                AppleMusicLibraryStore.saveHistory(app, next, rows, before.songs !== next.songs)
                state.value = next
            }
        }
    }

    fun select(id: String?, restart: Boolean = false) = record { select(id, it, restart) }
    fun playback(song: OnlineSong, active: Boolean) {
        val wallTime = System.currentTimeMillis()
        record { now ->
            if (!active) pause(now)
            else if (playing(song, now, wallTime)) {
                val counts = app.getSharedPreferences("library_play_counts", Context.MODE_PRIVATE)
                val count = counts.getInt(song.id, 0)
                if (count < Int.MAX_VALUE) counts.edit().putInt(song.id, count + 1).apply()
            }
        }
    }
    fun pause() = record { pause(it) }
    fun failed() = record { fail(it) }
    fun completed() = record { complete(it) }
    fun checkpoint() = record { checkpoint(it) }
    fun remove(id: String?) = record { remove(id) }
    fun reload() {
        if (closed) return
        writer.launch {
            observedRevision = persistedRevision
            val loaded = AppleMusicLibraryStore.loadHistory(app)
            tracker.replaceHistory(loaded)
            state.value = loaded
        }
    }
    fun close() {
        select(null)
        closed = true
    }

    companion object {
        private val writerDispatcher = Dispatchers.IO.limitedParallelism(1)
        private val writer = CoroutineScope(writerDispatcher)

        @Volatile
        private var persistedRevision = 0L

        internal fun markPersistedChanged() {
            persistedRevision++
        }

        internal suspend fun <T> withWriter(block: suspend () -> T): T =
            withContext(writerDispatcher) { block() }
    }
}
