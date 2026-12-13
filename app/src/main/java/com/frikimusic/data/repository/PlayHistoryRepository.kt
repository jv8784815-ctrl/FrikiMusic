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

    fun record(song: Song, listenedSeconds: Int) {
        if (listenedSeconds < MIN_LISTENED_SECONDS) return
        val event = PlayEvent(
            songId = song.id,
            title = song.title,
            artist = song.artist,
            thumbnailUrl = song.thumbnailUrl,
            album = song.album,
            durationSeconds = song.durationSeconds,
            playedAtMillis = System.currentTimeMillis(),
            listenedSeconds = listenedSeconds,
        )
        val updatedEvents = (listOf(event) + _events.value).take(MAX_EVENTS)
        _events.value = updatedEvents
         
         
         
        pendingWrites.trySend(updatedEvents)
        ledger.add(event)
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
