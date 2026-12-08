package com.frikimusic.player

import android.content.Context
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.LocalLibraryRepository
import com.frikimusic.ui.feedback.AppFeedback
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class RepeatMode {
    OFF, ALL, ONE
}

@Singleton
class QueueManager @Inject constructor(
    private val localLibrary: LocalLibraryRepository,
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("queue_prefs", Context.MODE_PRIVATE)


    private val _originalQueue = MutableStateFlow<List<Song>>(emptyList())
    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    val likedSongs: StateFlow<Set<String>> = localLibrary.likedSongIds

    // Por defecto la lista se repite al terminar (antes se detenía). Lo que el usuario elija se recuerda.
    private val _repeatMode = MutableStateFlow(
        prefs.getString(KEY_REPEAT_MODE, null)
            ?.let { saved -> runCatching { RepeatMode.valueOf(saved) }.getOrNull() }
            ?: RepeatMode.ALL
    )
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _skipPlayed = MutableStateFlow(prefs.getBoolean(KEY_SKIP_PLAYED, false))
    val skipPlayed: StateFlow<Boolean> = _skipPlayed.asStateFlow()

    private val playedIds = HashSet<String>()

    fun setSkipPlayed(value: Boolean) {
        _skipPlayed.value = value
        prefs.edit().putBoolean(KEY_SKIP_PLAYED, value).apply()
    }

    private fun markCurrentPlayed() {
        getCurrentSong()?.let { playedIds.add(it.id) }
    }

    private fun nextUnplayedIndex(from: Int): Int {
        val list = _queue.value
        for (i in (from + 1) until list.size) {
            if (list[i].id !in playedIds) return i
        }
        return -1
    }

    private val _isShuffled = MutableStateFlow(false)
    val isShuffled: StateFlow<Boolean> = _isShuffled.asStateFlow()

     
     
    private val _radioSeedArtist = MutableStateFlow<String?>(null)
    val radioSeedArtist: StateFlow<String?> = _radioSeedArtist.asStateFlow()

    fun setRadioSeedArtist(artist: String?) {
        _radioSeedArtist.value = artist
    }

    fun appendToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        _originalQueue.value = _originalQueue.value + songs
        _queue.value = _queue.value + songs
    }

    fun setQueue(songs: List<Song>, startIndex: Int = 0, radioSeedArtist: String? = null) {
        _radioSeedArtist.value = radioSeedArtist
        playedIds.clear()
        if (songs.isEmpty()) {
            _originalQueue.value = emptyList()
            _queue.value = emptyList()
            _currentIndex.value = -1
            return
        }
        _originalQueue.value = songs

        if (_isShuffled.value) {
            val currentSong = songs.getOrNull(startIndex)
            val shuffled = songs.shuffled().toMutableList()
            if (currentSong != null) {
                shuffled.remove(currentSong)
                shuffled.add(0, currentSong)
            }
            _queue.value = shuffled
            _currentIndex.value = 0
        } else {
            _queue.value = songs
            _currentIndex.value = startIndex.coerceIn(0, songs.size - 1)
        }
        markCurrentPlayed()
    }

    fun toggleShuffle() {
        val currentSong = getCurrentSong()
        _isShuffled.value = !_isShuffled.value

        if (_isShuffled.value) {
            val shuffled = _originalQueue.value.shuffled().toMutableList()
            if (currentSong != null) {
                shuffled.remove(currentSong)
                shuffled.add(0, currentSong)
            }
            _queue.value = shuffled
            _currentIndex.value = 0
        } else {
            _queue.value = _originalQueue.value
            _currentIndex.value = if (currentSong != null) {
                _queue.value.indexOf(currentSong).coerceAtLeast(0)
            } else 0
        }
    }

    fun toggleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        prefs.edit().putString(KEY_REPEAT_MODE, _repeatMode.value.name).apply()
    }

    /**
     * "Repetir lista" con una sola canción no tiene sentido (sería repetir esa canción sin fin):
     * en ese caso se comporta como apagado. Para repetir una canción existe "Repetir una".
     */
    private fun effectiveRepeat(): RepeatMode =
        if (_repeatMode.value == RepeatMode.ALL && _queue.value.size <= 1) RepeatMode.OFF else _repeatMode.value

    fun addToQueue(song: Song, announce: Boolean = true) {
        _originalQueue.value = _originalQueue.value + song
        _queue.value = _queue.value + song
        if (announce) {
            AppFeedback.show(
                text = "Añadida a la cola: ${song.title}",
                actionLabel = "Deshacer",
            ) { removeLastQueued(song) }
        }
    }

     
    private fun removeLastQueued(song: Song) {
        val list = _queue.value
        val index = list.indexOfLast { it.id == song.id }
        if (index < 0 || index <= _currentIndex.value) return
        val mutable = list.toMutableList().apply { removeAt(index) }
        _queue.value = mutable
        _originalQueue.value = _originalQueue.value.toMutableList().also { original ->
            val originalIndex = original.indexOfLast { it.id == song.id }
            if (originalIndex >= 0) original.removeAt(originalIndex)
        }
    }

    fun next(): Song? {
        val idx = _currentIndex.value
        val q = _queue.value
        if (q.isEmpty()) return null

        if (effectiveRepeat() == RepeatMode.ONE) {
            return q[idx]
        }

        if (_skipPlayed.value) {
            val target = nextUnplayedIndex(idx)
            if (target < 0) return null
            _currentIndex.value = target
            markCurrentPlayed()
            return q[target]
        }

        return if (idx < q.size - 1) {
            _currentIndex.value = idx + 1
            q[idx + 1]
        } else if (effectiveRepeat() == RepeatMode.ALL) {
            _currentIndex.value = 0
            q[0]
        } else {
            null
        }
    }

    fun previous(): Song? {
        val idx = _currentIndex.value
        val q = _queue.value
        if (q.isEmpty()) return null

        if (effectiveRepeat() == RepeatMode.ONE) {
            return q[idx]
        }

        return if (idx > 0) {
            _currentIndex.value = idx - 1
            q[idx - 1]
        } else if (effectiveRepeat() == RepeatMode.ALL) {
            _currentIndex.value = q.size - 1
            q[q.size - 1]
        } else {
            null
        }
    }

    fun peekNext(): Song? {
        val idx = _currentIndex.value
        val q = _queue.value
        if (q.isEmpty()) return null

        if (effectiveRepeat() == RepeatMode.ONE) {
            return q.getOrNull(idx)
        }

        if (_skipPlayed.value) {
            return nextUnplayedIndex(idx).takeIf { it >= 0 }?.let { q[it] }
        }

        return if (idx < q.size - 1) {
            q[idx + 1]
        } else if (effectiveRepeat() == RepeatMode.ALL) {
            q.getOrNull(0)
        } else {
            null
        }
    }

    fun hasNext(): Boolean {
        if (_queue.value.isEmpty()) return false
        if (effectiveRepeat() == RepeatMode.ONE) return true
        if (_skipPlayed.value) return nextUnplayedIndex(_currentIndex.value) >= 0
        if (effectiveRepeat() == RepeatMode.ALL) return true
        return _currentIndex.value < _queue.value.size - 1
    }

    fun hasPrevious(): Boolean {
        if (_queue.value.isEmpty()) return false
        if (effectiveRepeat() == RepeatMode.ONE || effectiveRepeat() == RepeatMode.ALL) return true
        return _currentIndex.value > 0
    }

    fun getCurrentSong(): Song? = _queue.value.getOrNull(_currentIndex.value)

    fun syncCurrent(song: Song) {
        val idx = _queue.value.indexOfFirst { it.id == song.id }
        if (idx >= 0) {
            _currentIndex.value = idx
        } else {
            playedIds.clear()
            _originalQueue.value = listOf(song)
            _queue.value = listOf(song)
            _currentIndex.value = 0
        }
        markCurrentPlayed()
    }

    fun toggleLike(song: Song) = localLibrary.toggleLike(song)

    fun isLiked(songId: String): Boolean = likedSongs.value.contains(songId)

    fun moveQueueItem(from: Int, to: Int) {
        val list = _queue.value
        if (from == to) return
        if (from !in list.indices || to !in list.indices) return
        if (from <= _currentIndex.value || to <= _currentIndex.value) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(to, item)
        _queue.value = mutable

        _originalQueue.value = mutable
    }

    fun removeFromQueue(index: Int) {
        val list = _queue.value
        if (index !in list.indices || index <= _currentIndex.value) return
        val mutable = list.toMutableList()
        mutable.removeAt(index)
        _queue.value = mutable
        _originalQueue.value = mutable
    }

    private companion object {
        const val KEY_REPEAT_MODE = "repeat_mode"
        const val KEY_SKIP_PLAYED = "skip_played_in_queue"
    }
}
