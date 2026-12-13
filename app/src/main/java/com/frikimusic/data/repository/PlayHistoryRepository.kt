package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.Song
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayHistoryRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val ledger: YearLedgerRepository,
) {
    private val preferences = context.getSharedPreferences("play_history", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<PlayEvent>>() {}.type
    private val _events = MutableStateFlow(load())
    val events: StateFlow<List<PlayEvent>> = _events.asStateFlow()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingWrites = Channel<List<PlayEvent>>(Channel.CONFLATED)

    init {
        ledger.backfill(_events.value)
        persistenceScope.launch {
            for (events in pendingWrites) {
                preferences.edit().putString(KEY_EVENTS, gson.toJson(events)).apply()
            }
        }
    }

    // Escucha en curso: se va sumando en vivo y se cierra con record().
    private class OpenSession(val songId: String, val playedAtMillis: Long, var credited: Int)
    private var open: OpenSession? = null

    private fun newEvent(song: Song, listenedSeconds: Int) = PlayEvent(
        songId = song.id,
        title = song.title,
        artist = song.artist,
        thumbnailUrl = song.thumbnailUrl,
        album = song.album,
        durationSeconds = song.durationSeconds,
        playedAtMillis = System.currentTimeMillis(),
        listenedSeconds = listenedSeconds,
    )

    private fun publish(events: List<PlayEvent>) {
        val trimmed = events.take(MAX_EVENTS)
        _events.value = trimmed
        pendingWrites.trySend(trimmed)
    }

    /** Progreso en vivo: el reproductor lo llama cada pocos segundos con lo escuchado de la canción actual. */
    @Synchronized
    fun recordProgress(song: Song, listenedSeconds: Int) {
        if (listenedSeconds < MIN_LISTENED_SECONDS) return
        val session = open
        if (session == null || session.songId != song.id) {
            val event = newEvent(song, listenedSeconds)
            open = OpenSession(song.id, event.playedAtMillis, listenedSeconds)
            publish(listOf(event) + _events.value)
            ledger.add(event)
        } else {
            creditOpen(session, listenedSeconds)
        }
    }

    /** Cierre de la escucha (cambio de canción, fin, parar): deja el total final. */
    @Synchronized
    fun record(song: Song, listenedSeconds: Int) {
        val session = open
        open = null
        if (session != null && session.songId == song.id) {
            creditOpen(session, listenedSeconds)
            return
        }
        if (listenedSeconds < MIN_LISTENED_SECONDS) return
        val event = newEvent(song, listenedSeconds)
        publish(listOf(event) + _events.value)
        ledger.add(event)
    }

    private fun creditOpen(session: OpenSession, listenedSeconds: Int) {
        val delta = listenedSeconds - session.credited
        if (delta <= 0) return
        session.credited = listenedSeconds
        val current = _events.value
        val index = current.indexOfFirst { it.songId == session.songId && it.playedAtMillis == session.playedAtMillis }
        if (index < 0) return
        val updated = current[index].copy(listenedSeconds = listenedSeconds)
        publish(current.toMutableList().also { it[index] = updated })
        ledger.addSeconds(updated, delta)
    }

    private fun load(): List<PlayEvent> = runCatching {
        gson.fromJson<List<PlayEvent>>(preferences.getString(KEY_EVENTS, "[]"), type).orEmpty()
    }.getOrDefault(emptyList())

    private companion object {
        const val KEY_EVENTS = "events"
        const val MAX_EVENTS = 5000
        const val MIN_LISTENED_SECONDS = 5
    }
}
