package com.frikimusic.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.frikimusic.data.model.WrappedSong
import com.frikimusic.player.MusicPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Canción del mes dentro del Wrapped.
 *
 * - [prefetchIfDue] guarda el audio de la canción más escuchada el último día del mes
 *   (un día antes de que salga el Wrapped).
 * - [ensureCached] lo descarga al momento si todavía no está (modo prueba, o si la canción
 *   cambió desde la precarga).
 * - [play] / [pause] / [stop] la reproducen con fundido, aparte del reproductor principal.
 */
@Singleton
class WrappedSongPreview @Inject constructor(
    @ApplicationContext context: Context,
    private val musicRepository: MusicRepository,
    private val wrappedRepository: WrappedRepository,
    private val musicPlayer: MusicPlayer,
) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.cacheDir, "wrapped_preview")
    private val downloadLock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var currentId: String? = null
    private var highlightApplied = false
    private var fadeJob: Job? = null
    private var pausedMainPlayer = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private fun fileFor(songId: String): File =
        File(directory, songId.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".audio")

    fun isCached(songId: String): Boolean = fileFor(songId).let { it.exists() && it.length() > 0L }

    /** Última noche del mes: deja lista la canción más escuchada para cuando salga el Wrapped. */
    suspend fun prefetchIfDue() {
        val today = LocalDate.now()
        if (today.isBefore(YearMonth.from(today).atEndOfMonth())) return
        val top = wrappedRepository.load(wrappedRepository.currentKey())?.topSongs?.firstOrNull() ?: return
        if (ensureCached(top)) trim(keepId = top.songId)
    }

    /** Descarga la canción si no está guardada. Devuelve true si ya se puede reproducir. */
    suspend fun ensureCached(song: WrappedSong): Boolean = withContext(Dispatchers.IO) {
        if (song.songId.startsWith("demo_")) return@withContext false
        if (isCached(song.songId)) return@withContext true
        downloadLock.withLock {
            if (isCached(song.songId)) return@withLock true
            try {
                directory.mkdirs()
                val url = musicRepository.getAudioStreamUrl(song.songId, preferLocal = true)
                    ?: return@withLock false
                if (url.contains(".m3u8", ignoreCase = true)) return@withLock false
                val target = fileFor(song.songId)
                val temp = File(directory, target.name + ".part")
                val uri = Uri.parse(url)
                when (uri.scheme) {
                    "content", "file" -> appContext.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { out -> input.copyTo(out) }
                    } ?: return@withLock false
                    else -> downloadHttp(url, temp)
                }
                if (temp.length() <= 0L) {
                    temp.delete()
                    return@withLock false
                }
                temp.renameTo(target)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo guardar la canción del Wrapped: ${error.message}")
                false
            }
        }
    }

    private fun downloadHttp(url: String, destination: File) {
        val source = DefaultHttpDataSource.Factory().createDataSource()
        try {
            source.open(DataSpec(Uri.parse(url)))
            destination.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                var total = 0L
                while (total < MAX_BYTES) {
                    val read = source.read(buffer, 0, buffer.size)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
            }
        } finally {
            runCatching { source.close() }
        }
    }

    private fun trim(keepId: String) {
        val keep = fileFor(keepId).name
        directory.listFiles()?.forEach { if (it.name != keep) it.delete() }
    }

    // ───────────── Reproducción (hilo principal) ─────────────

    private fun createPlayer(): ExoPlayer = ExoPlayer.Builder(appContext).build().also { created ->
        created.volume = 0f
        created.repeatMode = Player.REPEAT_MODE_ONE
        created.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && !highlightApplied) {
                    highlightApplied = true
                    val duration = created.duration
                    // Arranca en la parte fuerte de la canción, no en la intro.
                    if (duration > 60_000L) created.seekTo((duration * 0.3f).toLong())
                }
            }
        })
        player = created
    }

    fun play(song: WrappedSong) {
        if (!isCached(song.songId)) return
        val active = player ?: createPlayer()
        if (currentId != song.songId) {
            currentId = song.songId
            highlightApplied = false
            active.setMediaItem(MediaItem.fromUri(Uri.fromFile(fileFor(song.songId))))
            active.prepare()
        }
        if (musicPlayer.isPlaying.value) {
            musicPlayer.togglePlayPause()
            pausedMainPlayer = true
        }
        active.playWhenReady = true
        fadeTo(1f, 1200L)
    }

    fun pause() {
        fadeTo(0f, 500L) { player?.pause() }
    }

    fun stop() {
        fadeJob?.cancel()
        runCatching { player?.release() }
        player = null
        currentId = null
        _isPlaying.value = false
        if (pausedMainPlayer) {
            pausedMainPlayer = false
            if (!musicPlayer.isPlaying.value) musicPlayer.togglePlayPause()
        }
    }

    private fun fadeTo(target: Float, durationMs: Long, then: (() -> Unit)? = null) {
        val active = player ?: return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val start = active.volume
            val steps = (durationMs / FADE_STEP_MS).toInt().coerceAtLeast(1)
            for (step in 1..steps) {
                if (player !== active) return@launch
                active.volume = start + (target - start) * step / steps
                delay(FADE_STEP_MS)
            }
            if (player === active) {
                active.volume = target
                then?.invoke()
            }
        }
    }

    private companion object {
        const val TAG = "Frikimusic"
        const val MAX_BYTES = 16L * 1024 * 1024
        const val FADE_STEP_MS = 40L
    }
}
