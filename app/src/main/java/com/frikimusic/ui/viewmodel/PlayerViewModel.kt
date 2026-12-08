package com.frikimusic.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.repository.toDisplayLines
import com.frikimusic.data.repository.plainTextToDisplayLines
import com.frikimusic.data.repository.withWordSpacing
import com.frikimusic.data.model.Song
import com.frikimusic.data.remote.LrcParser
import com.frikimusic.data.remote.lyrics.LyricsTranslationProvider
import com.frikimusic.data.repository.LyricsRepository
import com.frikimusic.data.repository.LyricsTranslationSettingsRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.PlayerAudioSettingsRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import com.frikimusic.player.RepeatMode
import com.frikimusic.widget.PlayerWidgetUpdater
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val appContext: android.content.Context,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val lyricsTranslationProvider: LyricsTranslationProvider,
    private val lyricsTranslationSettings: LyricsTranslationSettingsRepository,
    private val audioSettings: PlayerAudioSettingsRepository,
    val queueManager: QueueManager,
    val musicPlayer: MusicPlayer
) : ViewModel() {

    companion object {
        const val TAG = "Frikimusic"

        private const val CROSSFADE_PRELOAD_LEAD_MS = 50_000L
        private const val CROSSFADE_ARM_LEAD_MS = 6_000L
        private const val LYRICS_OFFSET_LIMIT_MS = 30_000L
    }

     
    private var lyricsJob: Job? = null

    val currentSong = musicPlayer.currentSong
    val isPlaying = musicPlayer.isPlaying
    val isCrossfading = musicPlayer.crossfadeMixing
    val isLoadingPlayback = musicPlayer.isLoading
    val progress = musicPlayer.progress
    val duration = musicPlayer.duration
    val audioFormatInfo = musicPlayer.audioFormatInfo
    val audioQuality = musicPlayer.audioQuality
    val qualityUpgrading = musicPlayer.qualityUpgrading
    val audioTechInfo = musicPlayer.audioTechInfo
    val likedSongs = queueManager.likedSongs

    val queue = queueManager.queue
    val currentIndex = queueManager.currentIndex
    val repeatMode = queueManager.repeatMode
    val isShuffled = queueManager.isShuffled

    val hasNext = queueManager.queue.combine(queueManager.currentIndex) { _, _ -> queueManager.hasNext() }
    val hasPrevious = queueManager.queue.combine(queueManager.currentIndex) { _, _ -> queueManager.hasPrevious() }

    private val _lyrics = MutableStateFlow<List<LyricsLine>>(emptyList())
    val lyrics: StateFlow<List<LyricsLine>> = _lyrics.asStateFlow()

    private val _currentLyricIndex = MutableStateFlow(-1)
    val currentLyricIndex: StateFlow<Int> = _currentLyricIndex.asStateFlow()

    private val lyricsOffsetPrefs by lazy {
        appContext.getSharedPreferences("lyrics_offsets", android.content.Context.MODE_PRIVATE)
    }
    /** Ajuste manual de sincronía (ms). Positivo = la letra se adelanta, negativo = se atrasa. */
    private val _lyricsOffsetMs = MutableStateFlow(0L)
    val lyricsOffsetMs: StateFlow<Long> = _lyricsOffsetMs.asStateFlow()

    private val _showLyrics = MutableStateFlow(false)
    val showLyrics: StateFlow<Boolean> = _showLyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _lyricsSource = MutableStateFlow<String?>(null)
    val lyricsSource: StateFlow<String?> = _lyricsSource.asStateFlow()

    private val _sleepTimerMinutes = MutableStateFlow(0)
    val sleepTimerMinutes: StateFlow<Int> = _sleepTimerMinutes.asStateFlow()


    private var sleepTimerJob: Job? = null

    private var crossfadePreloadedSongId: String? = null
    private var crossfadePreloadedStreamUrl: String? = null
    private var crossfadeTriggeredSongId: String? = null

    private var midpointPreloadedSongId: String? = null

    private var translationJob: Job? = null
    private var crossfadePreloadJob: Job? = null
    private var crossfadePreloadRequestedSongId: String? = null

    init {
        viewModelScope.launch {
            combine(
                musicPlayer.currentSong,
                musicPlayer.isPlaying,
                musicPlayer.progress,
                musicPlayer.duration,
                combine(lyrics, currentLyricIndex) { list, index ->
                    list.getOrNull(index)?.text?.takeIf { it.isNotBlank() }
                },
            ) { song, playing, progress, duration, lyricLine ->
                PlayerWidgetUpdater.update(appContext, song, playing, progress, duration, lyricLine)
            }.collect { }
        }
        viewModelScope.launch {
            combine(musicPlayer.progress, lyrics) { _, _ -> Unit }.collect {
                updateCurrentLyric()
                if (musicPlayer.isPlaying.value) checkCrossfade()
            }
        }

        viewModelScope.launch {
            currentSong.collect { song ->
                crossfadePreloadJob?.cancel()
                crossfadePreloadJob = null
                crossfadePreloadRequestedSongId = null
                crossfadePreloadedSongId = null
                crossfadePreloadedStreamUrl = null
                crossfadeTriggeredSongId = null
                midpointPreloadedSongId = null
                song?.let {
                    _lyricsOffsetMs.value = lyricsOffsetPrefs.getLong(it.id, 0L)
                    _lyrics.value = emptyList()
                    _currentLyricIndex.value = -1
                    _lyricsSource.value = null
                    fetchLyrics(it)
                }
            }
        }

        viewModelScope.launch {
            lyricsTranslationSettings.enabled
                .combine(lyricsTranslationSettings.targetLanguage) { enabled, language -> enabled to language }
                .drop(1)
                .collect { (enabled, _) ->
                    if (enabled) translateLyricsIfNeeded() else clearTranslations()
                }
        }

        viewModelScope.launch {
            musicPlayer.isEnded.collect { ended ->
                if (ended) {
                    if (queueManager.hasNext()) {
                        playNext()
                    } else if (repeatMode.value == RepeatMode.ALL && !queueManager.skipPlayed.value) {
                        playNext()
                    } else {
                        val radioSeedArtist = queueManager.radioSeedArtist.value
                        if (radioSeedArtist != null) {
                            continueRadio(radioSeedArtist)
                        } else {
                            musicPlayer.recordCurrentSessionPlay()
                        }
                    }
                }
            }
        }
    }

     
    private fun continueRadio(seedArtist: String) {
        musicPlayer.recordCurrentSessionPlay()
        viewModelScope.launch {
            try {
                val exclude = queueManager.queue.value.map { it.id }.toSet()
                val more = musicRepository.getRadioSongs(seedArtist, exclude)
                if (more.isNotEmpty()) {
                    queueManager.appendToQueue(more)
                    playNext()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error extendiendo radio para $seedArtist", e)
            }
        }
    }

    private fun fetchLyrics(song: Song) {
        translationJob?.cancel()
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            try {
                // Desktop waits for the active player's duration when search results omit it.
                // Some lyric providers need this value to find the matching version of a song.
                val durationSeconds = resolveLyricsDurationSeconds(song)
                val cachedLocalLyrics = if (song.localUri != null || song.id.startsWith("device-")) {
                    File(appContext.filesDir, "offline/lyrics/${song.id}.lyrics.json")
                        .takeIf { it.isFile }
                        ?.absolutePath
                } else {
                    null
                }
                val localLyrics = withContext(Dispatchers.IO) {
                    readOfflineLyrics(cachedLocalLyrics ?: song.localLyricsPath, durationSeconds)
                }
                val localHasReliableTiming = hasReliableLyricTiming(localLyrics)
                val result = if (localLyrics.isEmpty() || !localHasReliableTiming) lyricsRepository.getLyrics(
                    title = song.title,
                    artist = song.artist,
                    durationSeconds = durationSeconds,
                    videoId = song.videoId.takeUnless { it.startsWith("device-") },
                    album = song.album,
                ) else null
                val onlineLyrics = result?.toDisplayLines(durationSeconds).orEmpty()
                val onlineHasReliableTiming = hasReliableLyricTiming(onlineLyrics)
                val useOnlineLyrics = localLyrics.isEmpty() || (
                    onlineLyrics.isNotEmpty() && !localHasReliableTiming &&
                        (onlineHasReliableTiming || onlineLyrics.size > localLyrics.size)
                    )
                val resolvedLyrics = if (useOnlineLyrics) onlineLyrics else localLyrics
                _lyrics.value = addExplicitInstrumentalEdges(
                    lines = resolvedLyrics,
                    durationMs = durationSeconds * 1_000L,
                )
                if (song.localUri != null && useOnlineLyrics && result != null && _lyrics.value.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val directory = File(appContext.filesDir, "offline/lyrics").apply { mkdirs() }
                            File(directory, "${song.id}.lyrics.json").writeText(Gson().toJson(_lyrics.value), Charsets.UTF_8)
                        }
                    }
                }
                _lyricsSource.value = when {
                    !useOnlineLyrics && localLyrics.isNotEmpty() -> "Letra local"
                    result == null -> null
                    result.syncedLyrics.orEmpty().any { it.text.isNotBlank() || it.words.isNotEmpty() } -> result.source
                    else -> "${result.source} · sin sincronización"
                }
                Log.d(TAG, "Lyrics cargados: ${_lyrics.value.size} líneas via ${_lyricsSource.value}")
                translateLyricsIfNeeded()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error cargando lyrics", e)
                _lyrics.value = emptyList()
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    private suspend fun resolveLyricsDurationSeconds(song: Song): Int {
        if (song.durationSeconds > 0) return song.durationSeconds
        val previousDuration = musicPlayer.duration.value
        val currentDuration = withTimeoutOrNull(5_000L) {
            musicPlayer.duration.first { it > 0L && it != previousDuration }
        } ?: musicPlayer.duration.value
        return (currentDuration / 1_000L).toInt().coerceAtLeast(0)
    }

    private fun hasReliableLyricTiming(lines: List<LyricsLine>): Boolean {
        val vocalLines = lines.filter { !it.isInstrumental && it.text.isNotBlank() }
        if (vocalLines.any { it.isSynced || it.words.isNotEmpty() }) return true
        if (vocalLines.size < 2) return false

        // Older cached LRC files predate LyricsLine.isSynced. Plain-text fallbacks receive
        // evenly spaced synthetic times, while real LRC timestamps usually have varied gaps.
        val gaps = vocalLines.zipWithNext { current, next -> next.timeMs - current.timeMs }
        return gaps.all { it > 0L } && gaps.distinct().size > 1
    }

    private fun translateLyricsIfNeeded() {
        translationJob?.cancel()
        if (!lyricsTranslationSettings.enabled.value) return
        val lines = _lyrics.value
        if (lines.isEmpty()) return
        translationJob = viewModelScope.launch {
            val targetLanguage = lyricsTranslationSettings.targetLanguage.value
            val translations = try {
                lyricsTranslationProvider.translateLines(lines.map { it.text }, targetLanguage)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudieron traducir las letras", error)
                return@launch
            }
            val current = _lyrics.value
            if (current.size == translations.size) {
                _lyrics.value = current.mapIndexed { index, line -> line.copy(translatedText = translations[index]) }
            }
        }
    }

    private fun clearTranslations() {
        translationJob?.cancel()
        _lyrics.value = _lyrics.value.map { it.copy(translatedText = null) }
    }

    private fun readOfflineLyrics(path: String?, durationSeconds: Int): List<LyricsLine> {
        if (path.isNullOrBlank()) return emptyList()
        return runCatching {
            val uri = android.net.Uri.parse(path)
            val contents = if (uri.scheme == "content") {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: return emptyList()
            } else {
                File(path).readText(Charsets.UTF_8)
            }
            val type = object : TypeToken<List<LyricsLine>>() {}.type
            val savedLyrics = runCatching { Gson().fromJson<List<LyricsLine>>(contents, type).orEmpty() }
                .getOrDefault(emptyList())
            savedLyrics.map(LyricsLine::withWordSpacing).ifEmpty {
                LrcParser.parse(contents).map(LyricsLine::withWordSpacing).ifEmpty {
                    if (contents.trimStart().startsWith("{")) emptyList()
                    else plainTextToDisplayLines(contents, durationSeconds)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun addExplicitInstrumentalEdges(lines: List<LyricsLine>, durationMs: Long): List<LyricsLine> {
        if (lines.isEmpty()) return lines
        val result = lines.toMutableList()
        if (lines.first().timeMs >= 6_000L) {
            result.add(0, LyricsLine(timeMs = 0L, text = "", isInstrumental = true))
        }
        val lastTime = lines.last().timeMs
        if (durationMs > 0L && durationMs - lastTime >= 7_000L) {
            result.add(LyricsLine(timeMs = lastTime + 1_000L, text = "", isInstrumental = true))
        }
        return result
    }

    fun retryLyrics() {
        currentSong.value?.let { fetchLyrics(it) }
    }

    private fun updateCurrentLyric() {
        val currentMs = progress.value + _lyricsOffsetMs.value
        val lines = _lyrics.value
        if (lines.isEmpty()) return

        val index = lines.indexOfLast { it.timeMs <= currentMs }
        if (index != _currentLyricIndex.value) {
            _currentLyricIndex.value = index
        }
    }

    fun setLyricsOffset(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-LYRICS_OFFSET_LIMIT_MS, LYRICS_OFFSET_LIMIT_MS)
        _lyricsOffsetMs.value = clamped
        currentSong.value?.id?.let { id ->
            lyricsOffsetPrefs.edit().apply {
                if (clamped == 0L) remove(id) else putLong(id, clamped)
            }.apply()
        }
        updateCurrentLyric()
    }

    fun toggleLyrics() {
        _showLyrics.value = !_showLyrics.value
    }

    fun togglePlayPause() {
        musicPlayer.togglePlayPause()
    }

    fun seekTo(position: Long) {
        musicPlayer.seekTo(position)
    }

    fun playSong(song: Song) {
        if (musicPlayer.currentSong.value?.id == song.id && musicPlayer.isPlaying.value) {
            Log.d(TAG, "Ya reproduciendo ${song.title}, ignorando duplicado")
            return
        }
        queueManager.syncCurrent(song)
        musicPlayer.setLoading(true)
        viewModelScope.launch {
            try {
                val streamUrl = musicRepository.getAudioStreamUrlOrNotify(song)
                if (streamUrl != null) {
                    musicPlayer.playSong(song, streamUrl)
                } else {
                    Log.e(TAG, "No se pudo obtener stream")
                    musicPlayer.setLoading(false)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo", e)
                musicPlayer.setLoading(false)
            }
        }
    }

    private fun checkCrossfade() {
        if (musicPlayer.crossfadeActive.value) return
        if (repeatMode.value == RepeatMode.ONE) return

        val song = currentSong.value ?: return
        val totalDuration = duration.value
        if (totalDuration <= 0L) return
        val remaining = totalDuration - progress.value
        if (remaining <= 0L) return

        val crossfadeEnabled = audioSettings.crossfadeEnabled.value
        val fadeSeconds = audioSettings.crossfadeSeconds.value
        if (!crossfadeEnabled || fadeSeconds <= 0) return
        val fadeMs = minOf(fadeSeconds * 1_000L, totalDuration / 3L)
        if (fadeMs <= 0L) return

        if (progress.value >= totalDuration / 2 && midpointPreloadedSongId != song.id) {
            val upcoming = queueManager.peekNext()
            if (upcoming != null) {
                midpointPreloadedSongId = song.id
                requestCrossfadePreload(song, upcoming, force = true)
            }
        }

        if (remaining <= fadeMs + CROSSFADE_PRELOAD_LEAD_MS && crossfadePreloadedSongId != song.id) {
            val upcoming = queueManager.peekNext() ?: return
            requestCrossfadePreload(song, upcoming, force = false)
        }

        if (remaining <= fadeMs + CROSSFADE_ARM_LEAD_MS && crossfadeTriggeredSongId != song.id) {
            val next = queueManager.next() ?: return
            crossfadeTriggeredSongId = song.id
            val preloadedUrl = crossfadePreloadedStreamUrl.takeIf { crossfadePreloadedSongId == song.id }
            viewModelScope.launch {
                try {
                    val streamUrl = preloadedUrl ?: musicRepository.getAudioStreamUrlOrNotify(next)
                    if (streamUrl != null) {
                        musicPlayer.crossfadeTo(next, streamUrl, fadeMs)
                    }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error en la mezcla de audio hacia la siguiente canción", e)
                }
            }
        }
    }

    fun playNext() {
        val next = queueManager.next() ?: return
        musicPlayer.setLoading(true)
        viewModelScope.launch {
            try {
                val streamUrl = musicRepository.getAudioStreamUrlOrNotify(next)
                if (streamUrl != null) musicPlayer.playSong(next, streamUrl)
                else musicPlayer.setLoading(false)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo siguiente canción", e)
                musicPlayer.setLoading(false)
            }
        }
    }

    fun playPrevious() {
        val prev = queueManager.previous() ?: return
        musicPlayer.setLoading(true)
        viewModelScope.launch {
            try {
                val streamUrl = musicRepository.getAudioStreamUrlOrNotify(prev)
                if (streamUrl != null) musicPlayer.playSong(prev, streamUrl)
                else musicPlayer.setLoading(false)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.e(TAG, "Error reproduciendo canción anterior", e)
                musicPlayer.setLoading(false)
            }
        }
    }

    fun toggleLike(song: Song) = queueManager.toggleLike(song)
    fun isLiked(songId: String): Boolean = queueManager.isLiked(songId)

    fun toggleShuffle() = queueManager.toggleShuffle()
    fun toggleRepeatMode() = queueManager.toggleRepeatMode()
    fun moveQueueItem(from: Int, to: Int) = queueManager.moveQueueItem(from, to)
    fun removeFromQueue(index: Int) = queueManager.removeFromQueue(index)
    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    private fun requestCrossfadePreload(current: Song, upcoming: Song, force: Boolean) {
        if (
            crossfadePreloadedSongId == current.id ||
                crossfadePreloadRequestedSongId == current.id
        ) return

        crossfadePreloadRequestedSongId = current.id
        crossfadePreloadJob?.cancel()
        crossfadePreloadJob = viewModelScope.launch {
            try {
                val url = musicRepository.getAudioStreamUrl(upcoming)
                if (currentSong.value?.id != current.id || url == null) return@launch

                musicPlayer.preloadUpcoming(upcoming, url, force)
                crossfadePreloadedSongId = current.id
                crossfadePreloadedStreamUrl = url
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo precargar la siguiente canción", error)
            } finally {
                if (crossfadePreloadRequestedSongId == current.id) {
                    crossfadePreloadRequestedSongId = null
                }
            }
        }
    }

    fun setSleepTimer(minutes: Int) {
        _sleepTimerMinutes.value = minutes
        sleepTimerJob?.cancel()
        if (minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes * 60 * 1000L)
                if (musicPlayer.isPlaying.value) {
                    musicPlayer.togglePlayPause()
                }
                _sleepTimerMinutes.value = 0
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        lyricsJob?.cancel()
        translationJob?.cancel()
        crossfadePreloadJob?.cancel()
    }
}
