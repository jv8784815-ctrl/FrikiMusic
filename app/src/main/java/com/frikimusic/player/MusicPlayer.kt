package com.frikimusic.player

import android.content.Context
import android.content.Intent
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.ListeningHistoryRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.PlayerAudioSettingsRepository
import com.frikimusic.data.repository.PlayerEngine
import com.frikimusic.data.repository.QualityUpgrade
import com.frikimusic.data.repository.UpgradeCandidate
import com.frikimusic.player.rust.RustAudioNative
import com.frikimusic.player.rust.RustAudioSink
import com.frikimusic.player.rust.RustRenderersFactory
import com.frikimusic.data.repository.PlayHistoryRepository
import com.frikimusic.ui.feedback.AppFeedback
import com.frikimusic.data.repository.StorageSettingsStore
import com.frikimusic.data.repository.LastPlayedSongStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.core.content.ContextCompat
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

@Suppress("DEPRECATION")
@UnstableApi
@Singleton
class MusicPlayer @Inject constructor(
    @ApplicationContext context: Context,
    private val listeningHistory: ListeningHistoryRepository,
    private val playHistory: PlayHistoryRepository,
    private val storageSettingsStore: StorageSettingsStore,
    private val queueManager: QueueManager,
    private val musicRepository: MusicRepository,
    private val playerAudioSettings: PlayerAudioSettingsRepository,
    private val loudnessGainProvider: LoudnessGainProvider,
    private val lastPlayedSongStore: LastPlayedSongStore,
) {
    private val appContext = context.applicationContext

    private val cacheLock = Any()
    private var simpleCacheInstance: SimpleCache? = null

    private fun songCacheDir(): File = File(appContext.cacheDir, "media_playback_cache")

    private fun openCache(): SimpleCache {
        val cacheDir = songCacheDir().apply { mkdirs() }
        val maxBytes = storageSettingsStore.songCacheMaxBytes()
        return SimpleCache(cacheDir, LeastRecentlyUsedCacheEvictor(maxBytes))
    }

    private fun currentCache(): SimpleCache = synchronized(cacheLock) {
        simpleCacheInstance ?: openCache().also { simpleCacheInstance = it }
    }

     
     
     
     
     
     
     
     
     
    private val songCacheKeyFactory = CacheKeyFactory { dataSpec ->
        dataSpec.uri.fragment?.takeIf { it.isNotBlank() } ?: dataSpec.uri.toString()
    }

     
     
     
    private val cacheDataSourceFactoryLazy = lazy {
        CacheDataSource.Factory()
            .setCache(currentCache())
            .setCacheKeyFactory(songCacheKeyFactory)
            .setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
    private val cacheDataSourceFactory: CacheDataSource.Factory
        get() = cacheDataSourceFactoryLazy.value

     
     
     
     
    private val routedDataSourceFactory = DataSource.Factory {
        SchemeRoutingDataSource(
            local = DefaultDataSource.Factory(appContext).createDataSource(),
            remote = cacheDataSourceFactory.createDataSource(),
        )
    }

    private val mediaSourceFactory: MediaSource.Factory by lazy {
        DefaultMediaSourceFactory(appContext).setDataSourceFactory(routedDataSourceFactory)
    }

    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val exoPlayerLazy = ResettableLazy { createMainPlayer() }
    private var mainPlayerObserversStarted = false

    private val exoPlayer: ExoPlayer
        get() {
            val player = exoPlayerLazy.value
            startMainPlayerObservers()
            return player
        }

    internal val player: ExoPlayer get() = exoPlayer

    private val crossfadePlayerLazy = ResettableLazy {
        buildExoPlayer(main = false)
            .apply {
                setSkipSilenceEnabled(playerAudioSettings.skipSilenceEnabled.value)
                setWakeMode(C.WAKE_MODE_NETWORK)
            }
            .also { attachAudioFormatListener(it, isStandby = true) }
    }
    private val crossfadePlayer: ExoPlayer get() = crossfadePlayerLazy.value
    private var crossfadeJob: Job? = null
    private var pendingFlipSong: Song? = null
    private var progressFromStandby = false
    private var incomingPrepEstimateMs = INCOMING_PREP_DEFAULT_MS

    private val mainLoudnessLazy = ResettableLazy { PlayerLoudnessBinder(exoPlayer, mainRustFactory?.sink) }
    private val mainLoudness: PlayerLoudnessBinder get() = mainLoudnessLazy.value
    private val crossfadeLoudnessLazy = ResettableLazy { PlayerLoudnessBinder(crossfadePlayer, crossfadeRustFactory?.sink) }
    private val crossfadeLoudness: PlayerLoudnessBinder get() = crossfadeLoudnessLazy.value

    private val _crossfadeActive = MutableStateFlow(false)

    val crossfadeActive: StateFlow<Boolean> = _crossfadeActive.asStateFlow()

    private val _crossfadeMixing = MutableStateFlow(false)
    val crossfadeMixing: StateFlow<Boolean> = _crossfadeMixing.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(lastPlayedSongStore.load())
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isEnded = MutableStateFlow(false)
    val isEnded: StateFlow<Boolean> = _isEnded.asStateFlow()

    private val _progress = MutableStateFlow(0L)
    val progress: StateFlow<Long> = _progress.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

     
     
     
     
     
    private val _audioFormatInfo = MutableStateFlow<String?>(null)
    val audioFormatInfo: StateFlow<String?> = _audioFormatInfo.asStateFlow()

    /** Códec y nivel de calidad (bronce a diamante) de la pista que suena. */
    private val _audioQuality = MutableStateFlow<com.frikimusic.data.audio.AudioQuality?>(null)
    val audioQuality: StateFlow<com.frikimusic.data.audio.AudioQuality?> = _audioQuality.asStateFlow()

    private val _audioTechInfo = MutableStateFlow<com.frikimusic.data.audio.AudioTechInfo?>(null)
    val audioTechInfo: StateFlow<com.frikimusic.data.audio.AudioTechInfo?> = _audioTechInfo.asStateFlow()

    private val formatSerial = MutableStateFlow(0)
    private var upgradeJob: Job? = null
    private var upgradeGeneration = 0L

    /** Mientras se hace el cambio a la fuente mejorada: el reproductor principal puede estar en pausa un instante, pero el audio no se corta. */
    @Volatile
    private var swapActive = false
    private var swapUserPaused = false
    private var holdStandbyPublish = false
    private var standbyQuality: com.frikimusic.data.audio.AudioQuality? = null
    private val standbyFormatSerial = MutableStateFlow(0)

     
     
     
    private fun resolveBitrateKbps(format: androidx.media3.common.Format, uri: Uri?): Int? {
        val none = androidx.media3.common.Format.NO_VALUE
        listOf(format.bitrate, format.averageBitrate, format.peakBitrate)
            .firstOrNull { it != none && it > 0 }
            ?.let { return it / 1000 }
        val clen = uri?.getQueryParameter("clen")?.toLongOrNull() ?: return null
        val dur = uri.getQueryParameter("dur")?.toDoubleOrNull() ?: return null
        if (clen <= 0 || dur <= 0.0) return null
        val kbps = (clen * 8 / dur / 1000).toInt()
        return kbps.takeIf { it in 16..1500 }
    }

    private fun qualityOf(format: androidx.media3.common.Format, uri: Uri?): com.frikimusic.data.audio.AudioQuality {
        val codec = com.frikimusic.data.audio.AudioQualityClassifier.codecLabel(format.sampleMimeType, null)
        var sampleRate = format.sampleRate.takeIf { it > 0 }
        var bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
            else -> null
        }
        if (codec == "FLAC") {
            format.initializationData.firstOrNull()
                ?.let { com.frikimusic.data.audio.AudioQualityClassifier.flacInfo(it) }
                ?.let { (rate, bits) -> sampleRate = rate; bitDepth = bits }
        }
        return com.frikimusic.data.audio.AudioQualityClassifier.classify(codec, resolveBitrateKbps(format, uri), sampleRate, bitDepth)
    }

    private fun techOf(format: androidx.media3.common.Format, uri: Uri?): com.frikimusic.data.audio.AudioTechInfo {
        val none = androidx.media3.common.Format.NO_VALUE
        val source = when {
            uri == null -> null
            uri.scheme == "file" || uri.scheme == "content" -> "Archivo local"
            uri.host?.contains("googlevideo", ignoreCase = true) == true -> "YouTube Music"
            else -> uri.host
        }
        return com.frikimusic.data.audio.AudioTechInfo(
            mimeType = format.sampleMimeType,
            containerMimeType = format.containerMimeType,
            codecs = format.codecs,
            channels = format.channelCount.takeIf { it != none && it > 0 },
            averageKbps = format.averageBitrate.takeIf { it != none && it > 0 }?.div(1000),
            peakKbps = format.peakBitrate.takeIf { it != none && it > 0 }?.div(1000),
            itag = uri?.getQueryParameter("itag"),
            source = source,
            sizeBytes = uri?.getQueryParameter("clen")?.toLongOrNull()?.takeIf { it > 0 },
        )
    }

    private fun describeAudioFormat(format: androidx.media3.common.Format, uri: Uri?): String {
        val mime = format.sampleMimeType.orEmpty()
        val codecName = when {
            mime.contains("opus", ignoreCase = true) -> "OPUS"
            mime.contains("vorbis", ignoreCase = true) -> "VORBIS"
            mime.contains("flac", ignoreCase = true) -> "FLAC"
            mime.contains("mp4a", ignoreCase = true) || mime.contains("aac", ignoreCase = true) -> "AAC"
            mime.contains("mpeg", ignoreCase = true) -> "MP3"
            mime.contains("raw", ignoreCase = true) || mime.contains("wav", ignoreCase = true) -> "WAV"
            mime.isNotBlank() -> mime.substringAfterLast('/').uppercase()
            else -> "?"
        }
        val parts = mutableListOf(codecName)
        resolveBitrateKbps(format, uri)?.let { parts += "$it kbps" }
        if (format.sampleRate != androidx.media3.common.Format.NO_VALUE && format.sampleRate > 0) {
            parts += "${format.sampleRate / 1000} kHz"
        }
        return parts.joinToString(" · ")
    }

    private fun attachAudioFormatListener(target: ExoPlayer, countsForUpgrade: Boolean = false, isStandby: Boolean = false) {
        // "· HQ" indica que ese códec lo decodifica el motor Rust y no el de Android.
        var description: String? = null
        var quality: com.frikimusic.data.audio.AudioQuality? = null
        var tech: com.frikimusic.data.audio.AudioTechInfo? = null
        var decoderLabel: String? = null
        var rustDecoder = false
        fun publish() {
            if (isStandby && holdStandbyPublish) return
            _audioFormatInfo.value = description?.let { if (rustDecoder) "$it · HQ" else it }
            _audioQuality.value = quality?.copy(hq = rustDecoder)
            _audioTechInfo.value = tech?.copy(decoder = decoderLabel, highQualityEngine = rustDecoder)
        }
        target.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: androidx.media3.common.Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
            ) {
                val uri = target.currentMediaItem?.localConfiguration?.uri
                description = describeAudioFormat(format, uri)
                quality = runCatching { qualityOf(format, uri) }.getOrNull()
                tech = runCatching { techOf(format, uri) }.getOrNull()
                if (isStandby) {
                    standbyQuality = quality
                    standbyFormatSerial.value = standbyFormatSerial.value + 1
                }
                publish()
                if (countsForUpgrade) formatSerial.value = formatSerial.value + 1
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                rustDecoder = decoderName.startsWith("frikiaudio")
                decoderLabel = decoderName
                publish()
            }
        })
    }

    // ── Motor de reproducción: estándar (Android) o alta calidad (Rust) ──────────────────────────
    private var mainRustFactory: RustRenderersFactory? = null
    private var crossfadeRustFactory: RustRenderersFactory? = null
    private var mainBuiltWithRust = false

    /** Avisa de que el reproductor principal se ha reconstruido (la sesión multimedia debe cambiar de player). */
    @Volatile
    var onPlayerReplaced: ((ExoPlayer) -> Unit)? = null

    private var currentStreamUrl: String? = null

    private fun useRustEngine(): Boolean =
        RustAudioNative.isAvailable && playerAudioSettings.playerEngine.value == PlayerEngine.HIGH_QUALITY

    private fun buildExoPlayer(main: Boolean): ExoPlayer {
        val rust = if (useRustEngine()) RustRenderersFactory(appContext) else null
        if (main) {
            mainRustFactory = rust
            mainBuiltWithRust = rust != null
        } else {
            crossfadeRustFactory = rust
        }
        val builder = ExoPlayer.Builder(appContext, rust ?: com.frikimusic.player.karaoke.KaraokeRenderersFactory(appContext))
        return builder.setMediaSourceFactory(mediaSourceFactory).build()
    }

    private fun observeEngineChanges() {
        playerScope.launch {
            playerAudioSettings.playerEngine.drop(1).distinctUntilChanged().collect { rebuildPlayersForEngine() }
        }
    }

    /** Cambia de reproductor en caliente conservando la canción, la posición y si estaba sonando. */
    private fun rebuildPlayersForEngine() {
        if (!exoPlayerLazy.isInitialized()) return // se creará ya con el motor nuevo
        if (useRustEngine() == mainBuiltWithRust) return

        val old = exoPlayer
        val song = _currentSong.value
        val streamUrl = currentStreamUrl
        val hadMedia = old.currentMediaItem != null
        val wasPlaying = old.playWhenReady
        val position = old.currentPosition

        cancelCrossfade()
        mainLoudnessLazy.reset()?.release()
        crossfadeLoudnessLazy.reset()?.release()
        crossfadePlayerLazy.reset()?.release()
        exoPlayerLazy.reset()

        val fresh = exoPlayer // se crea con el motor elegido y arranca los observadores
        onPlayerReplaced?.invoke(fresh)

        old.stop()
        old.release()

        if (song != null && hadMedia && streamUrl != null) {
            if (playerAudioSettings.normalizeVolumeEnabled.value) {
                loudnessGainProvider.cachedGainDb(song.videoId)?.let { mainLoudness.targetGainDb = it }
            }
            loadMedia(song, streamUrl, position)
            fresh.prepare()
            setMainVolume(1f)
            if (wasPlaying) fresh.play()
        }
        Log.d(TAG, "Reproductor reconstruido: ${if (mainBuiltWithRust) "alta calidad (Rust)" else "estándar"}")
    }

    private fun createMainPlayer(): ExoPlayer =
        buildExoPlayer(main = true)
            .apply {
                setSkipSilenceEnabled(playerAudioSettings.skipSilenceEnabled.value)
                 
                 
                setWakeMode(C.WAKE_MODE_NETWORK)
            }
            .also { target ->
                attachAudioFormatListener(target, countsForUpgrade = true)
                target.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying || _crossfadeActive.value || swapActive
                        updateProgress()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> if (!_crossfadeActive.value && !swapActive) _isLoading.value = true
                            Player.STATE_READY -> {
                                if (!_crossfadeActive.value && !swapActive) _isLoading.value = false
                                if (!progressFromStandby) {
                                    _duration.value = target.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
                                }
                                _currentSong.value?.let { retryCounts.remove(it.videoId) }
                            }
                            Player.STATE_ENDED -> {
                                _isLoading.value = false
                                _isEnded.value = true
                                _isPlaying.value = false
                            }
                            Player.STATE_IDLE -> _isLoading.value = false
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        handlePlaybackError(error)
                    }
                })
            }

    @Synchronized
    private fun startMainPlayerObservers() {
        if (mainPlayerObserversStarted) return
        mainPlayerObserversStarted = true
        collectSkipSilenceSetting()
        collectNormalizeVolumeSetting()
    }

    init {
        observePlaybackProgress()
        observeEngineChanges()
    }

     



    private fun observePlaybackProgress() {
        playerScope.launch {
            isPlaying.collectLatest { playing ->
                if (!playing) {
                    if (exoPlayerLazy.isInitialized()) updateProgress()
                    return@collectLatest
                }
                while (true) {
                    updateProgress()
                    delay(PROGRESS_UPDATE_INTERVAL_MS)
                }
            }
        }
    }

    private fun collectSkipSilenceSetting() {
        playerScope.launch {
            playerAudioSettings.skipSilenceEnabled.collect { enabled ->
                exoPlayer.setSkipSilenceEnabled(enabled)
                if (crossfadePlayerLazy.isInitialized()) crossfadePlayer.setSkipSilenceEnabled(enabled)
            }
        }
    }

    private fun collectNormalizeVolumeSetting() {
        playerScope.launch {
            playerAudioSettings.normalizeVolumeEnabled.collect { enabled ->
                if (!enabled) {
                    mainLoudness.targetGainDb = 0.0
                    if (crossfadeLoudnessLazy.isInitialized()) crossfadeLoudness.targetGainDb = 0.0
                    refreshMainSteadyVolume()
                } else {
                    _currentSong.value?.let { song ->
                        loudnessGainProvider.cachedGainDb(song.videoId)?.let { gain ->
                            mainLoudness.targetGainDb = gain
                            refreshMainSteadyVolume()
                        }
                    }
                }
            }
        }
    }

    private fun setMainVolume(base: Float) {
        exoPlayer.volume = (base * mainLoudness.attenuationFactor).coerceIn(0f, 1f)
    }

    private fun setCrossfadeVolume(base: Float) {
        crossfadePlayer.volume = (base * crossfadeLoudness.attenuationFactor).coerceIn(0f, 1f)
    }

    private fun refreshMainSteadyVolume() {
        if (!_crossfadeActive.value) setMainVolume(1f)
    }

    private fun applyLoudness(
        song: Song,
        streamUrl: String,
        binder: PlayerLoudnessBinder,
        onApplied: () -> Unit = {},
        isStillRelevant: () -> Boolean,
    ) {
        val cached = loudnessGainProvider.cachedGainDb(song.videoId)
        if (cached != null) {
            binder.targetGainDb = cached
            onApplied()
            return
        }
        binder.targetGainDb = 0.0
        if (!playerAudioSettings.normalizeVolumeEnabled.value) return
         
        if (!streamUrl.startsWith("http")) return
        if (isHlsUrl(streamUrl)) return
        playerScope.launch {
            val gain = try {
                loudnessGainProvider.resolveGainDb(song.videoId, streamUrl)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                0.0
            }
            if (isStillRelevant()) {
                binder.targetGainDb = gain
                onApplied()
            }
        }
    }

    fun setLoading(isLoading: Boolean) {
        _isLoading.value = isLoading
    }

    private fun setCurrentSong(song: Song) {
        _currentSong.value = song
        lastPlayedSongStore.save(song)
    }

     
    fun hasActiveMedia(): Boolean = exoPlayerLazy.isInitialized() && exoPlayer.currentMediaItem != null

    private val retryCounts = ConcurrentHashMap<String, Int>()
    private var errorRecoveryJob: Job? = null

    private fun retriableHttpCode(error: PlaybackException): Int? {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return cause.responseCode
            }
            cause = cause.cause
        }
        return null
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val song = _currentSong.value ?: return
        // Durante el cambio a la fuente mejorada los fallos los gestiona el propio cambio (vuelve a la fuente anterior).
        if (swapActive) return
        if (isLocalUri(exoPlayer.currentMediaItem?.localConfiguration?.uri)) {
            recoverFromLocalFailure(song, error)
            return
        }
        val httpCode = retriableHttpCode(error)
        val isRetriableHttp = httpCode == 403 || httpCode == 404 || httpCode == 410
        val isNetworkIssue = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT

        Log.w(TAG, "Error de reproducción para '${song.title}': httpCode=$httpCode errorCode=${error.errorCode}")

        if (!isRetriableHttp && !isNetworkIssue) {
            skipToNextAfterFailure(song)
            return
        }

        val attempts = retryCounts.getOrDefault(song.videoId, 0)
        if (attempts >= MAX_PLAYBACK_RETRIES) {
            Log.w(TAG, "Reintentos agotados para '${song.title}', saltando a la siguiente canción")
            retryCounts.remove(song.videoId)
            skipToNextAfterFailure(song)
            return
        }
        retryCounts[song.videoId] = attempts + 1

        val position = exoPlayer.currentPosition
        errorRecoveryJob?.cancel()
        errorRecoveryJob = playerScope.launch {
            delay(RETRY_DELAY_MS)
            if (_currentSong.value?.id != song.id) return@launch
            musicRepository.invalidateStreamCache(song.videoId)
            val freshUrl = try {
                musicRepository.getAudioStreamUrl(song)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (freshUrl == null || _currentSong.value?.id != song.id) {
                skipToNextAfterFailure(song)
                return@launch
            }
            Log.d(TAG, "Reintentando '${song.title}' con una URL nueva (intento ${attempts + 1})")
            loadMedia(song, freshUrl, position)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

     



    private fun recoverFromLocalFailure(song: Song, error: PlaybackException) {
        Log.w(TAG, "Archivo local no reproducible para '${song.title}': errorCode=${error.errorCode}")
        if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
             
            musicRepository.forgetOfflineTrack(song.videoId)
        }
        val position = exoPlayer.currentPosition
        errorRecoveryJob?.cancel()
        errorRecoveryJob = playerScope.launch {
            val streamUrl = try {
                musicRepository.getAudioStreamUrl(song, preferLocal = false)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
            if (_currentSong.value?.id != song.id) return@launch
            if (streamUrl == null || isLocalUri(Uri.parse(streamUrl))) {
                skipToNextAfterFailure(song)
                return@launch
            }
            AppFeedback.show("No se pudo abrir el archivo descargado; reproduciendo en línea")
            loadMedia(song, streamUrl, position)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    private fun skipToNextAfterFailure(failed: Song) {
        val next = queueManager.next() ?: run {
            _isLoading.value = false
            AppFeedback.error("No se pudo reproducir \"${failed.title}\"")
            return
        }
        AppFeedback.error("No se pudo reproducir \"${failed.title}\". Pasando a la siguiente")
        playerScope.launch {
            val streamUrl = try {
                musicRepository.getAudioStreamUrl(next)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (streamUrl != null) playSong(next, streamUrl) else _isLoading.value = false
        }
    }

    fun recordCurrentSessionPlay() {
        if (!exoPlayerLazy.isInitialized()) return
        val outgoing = _currentSong.value ?: return
        val rawSeconds = (exoPlayer.currentPosition / 1000L).toInt().coerceAtLeast(0)
        val listenedSeconds = if (outgoing.durationSeconds > 0) rawSeconds.coerceAtMost(outgoing.durationSeconds) else rawSeconds
        playHistory.record(outgoing, listenedSeconds)
    }

    fun playSong(song: Song, streamUrl: String) {

        cancelCrossfade()
        _isLoading.value = true
         
         
         
         
        val currentMediaId = exoPlayer.currentMediaItem?.mediaId
         
         
        val needsReload = exoPlayer.playbackState == Player.STATE_IDLE
        if (_currentSong.value?.id == song.id && currentMediaId == song.videoId && !needsReload) {
            if (exoPlayer.playbackState == Player.STATE_ENDED || _isEnded.value) {
                recordCurrentSessionPlay()
                _isEnded.value = false
                exoPlayer.seekTo(0)
            }
            if (!exoPlayer.isPlaying) exoPlayer.play()
            _isLoading.value = false
            return
        }

        recordCurrentSessionPlay()
        setCurrentSong(song)
        listeningHistory.record(song)
        _isEnded.value = false

        applyLoudness(song, streamUrl, mainLoudness, onApplied = ::refreshMainSteadyVolume) {
            _currentSong.value?.id == song.id
        }
        loadMedia(song, streamUrl)
        exoPlayer.prepare()
        setMainVolume(1f)
        exoPlayer.play()

        // En Android 12+ el sistema puede negar el arranque del servicio desde segundo plano: no debe cerrar la app.
        runCatching { ContextCompat.startForegroundService(appContext, Intent(appContext, MusicPlaybackService::class.java)) }
        scheduleEarlyPreload()
        startQualityUpgrade(song)
    }

    private var earlyPreloadJob: Job? = null

    private fun scheduleEarlyPreload() {
        earlyPreloadJob?.cancel()
         
         
         
        if (!playerAudioSettings.crossfadeEnabled.value) return
        earlyPreloadJob = playerScope.launch {
            delay(EARLY_PRELOAD_DELAY_MS)
            if (!playerAudioSettings.crossfadeEnabled.value) return@launch
            val next = queueManager.peekNext() ?: return@launch
            if (preloadedUpcomingSongId == next.id) return@launch
            val streamUrl = try {
                musicRepository.getAudioStreamUrl(next)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            } ?: return@launch
            preloadUpcoming(next, streamUrl)
        }
    }

    private var preloadedUpcomingSongId: String? = null

    fun preloadUpcoming(song: Song, streamUrl: String, force: Boolean = false) {

        if (_crossfadeActive.value || swapActive) return
        if (isHlsUrl(streamUrl)) return
        if (!force && preloadedUpcomingSongId == song.id) return
        preloadedUpcomingSongId = song.id

        crossfadePlayer.volume = 0f
        crossfadePlayer.setMediaItem(buildMediaItem(song, streamUrl))
        crossfadePlayer.prepare()
        Log.d(TAG, "Precarga adelantada iniciada para '${song.title}'${if (force) " (refuerzo a mitad de canción)" else ""}")
    }

    fun crossfadeTo(song: Song, streamUrl: String, fadeDurationMs: Long) {
        if (swapActive) cancelQualityUpgrade()
        val outgoingSong = _currentSong.value
        val outgoingItem = exoPlayer.currentMediaItem
        val canBlend = outgoingSong != null && outgoingItem != null && exoPlayer.isPlaying
        if (fadeDurationMs <= 0L || isHlsUrl(streamUrl) || outgoingSong?.isLive == true || !canBlend) {
            playSong(song, streamUrl)
            return
        }

        earlyPreloadJob?.cancel()
        earlyPreloadJob = null
        crossfadeJob?.cancel()
        _crossfadeActive.value = true

        preloadedUpcomingSongId = null

        val outgoingVolume = exoPlayer.volume.takeIf { it > 0f } ?: 1f

        crossfadeJob = playerScope.launch {
            try {
                crossfadeLoudness.targetGainDb = loudnessGainProvider.cachedGainDb(outgoingSong!!.videoId) ?: 0.0
                val handedOff = handOffOutgoing(outgoingItem!!, outgoingVolume, fadeDurationMs)
                if (!handedOff) {
                    Log.w(TAG, "No se pudo preparar la canción saliente; se cambia sin mezcla")
                    playSong(song, streamUrl)
                    return@launch
                }

                recordCurrentSessionPlay()
                progressFromStandby = true
                pendingFlipSong = song
                applyLoudness(song, streamUrl, mainLoudness, onApplied = ::refreshMainSteadyVolume) {
                    pendingFlipSong?.id == song.id || _currentSong.value?.id == song.id
                }
                exoPlayer.volume = 0f
                loadMedia(song, streamUrl)
                exoPlayer.prepare()
                val loadStartedAt = SystemClock.elapsedRealtime()
                exoPlayer.play()

                val incomingReady = withTimeoutOrNull(INCOMING_READY_TIMEOUT_MS) { exoPlayer.awaitReady() } == true
                if (!incomingReady) {
                    Log.w(TAG, "La canción entrante no estuvo lista a tiempo; se cancela la mezcla")
                    setMainVolume(1f)
                    return@launch
                }
                val measured = SystemClock.elapsedRealtime() - loadStartedAt
                incomingPrepEstimateMs = ((incomingPrepEstimateMs * 6 + measured * 4) / 10)
                    .coerceIn(INCOMING_PREP_MIN_MS, INCOMING_PREP_MAX_MS)

                val outgoingDuration = crossfadePlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                val outgoingRemaining = outgoingDuration?.let { it - crossfadePlayer.currentPosition } ?: fadeDurationMs
                val tail = outgoingRemaining - FADE_TAIL_MARGIN_MS
                val available = if (tail <= fadeDurationMs + FADE_EXTENSION_MS) tail else fadeDurationMs
                val fadeMs = if (available >= MIN_FADE_MS) available else QUICK_FADE_MS

                Log.d(TAG, "Mezcla iniciada: '${outgoingSong.title}' -> '${song.title}' (${fadeMs}ms, carga ${measured}ms)")

                _crossfadeMixing.value = true
                val steps = (fadeMs / FADE_STEP_MS).toInt().coerceAtLeast(1)
                for (step in 1..steps) {
                    val progress = step / steps.toFloat()
                    val gains = equalPowerGains(progress)
                    setMainVolume(gains.incoming)
                    setCrossfadeVolume(outgoingVolume * gains.outgoing)
                    if (progress >= HANDOFF_AT) flipPendingIncoming()
                    delay(FADE_STEP_MS)
                }
                setMainVolume(1f)
            } finally {
                crossfadePlayer.pause()
                crossfadePlayer.volume = 0f
                flipPendingIncoming()
                _crossfadeMixing.value = false
                _crossfadeActive.value = false
                if (exoPlayerLazy.isInitialized()) _isPlaying.value = exoPlayer.isPlaying
            }
        }
    }

    private fun flipPendingIncoming() {
        val pending = pendingFlipSong ?: return
        pendingFlipSong = null
        progressFromStandby = false
        setCurrentSong(pending)
        listeningHistory.record(pending)
        _isEnded.value = false
        if (exoPlayerLazy.isInitialized()) {
            exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L }?.let { _duration.value = it }
            updateProgress()
        }
        startQualityUpgrade(pending)
    }

    private suspend fun handOffOutgoing(
        item: MediaItem,
        outgoingVolume: Float,
        fadeDurationMs: Long,
        immediate: Boolean = false,
    ): Boolean {
        repeat(HANDOFF_ATTEMPTS) { attempt ->
            val position = exoPlayer.currentPosition
            val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            val earliest = position + HANDOFF_CUE_AHEAD_MS
            val ideal = duration?.let { it - fadeDurationMs - incomingPrepEstimateMs - HANDOFF_SAFETY_MS } ?: earliest
            val cue = if (attempt == 0 && !immediate) maxOf(ideal, earliest) else earliest
            crossfadePlayer.pause()
            crossfadePlayer.volume = 0f
            crossfadePlayer.setMediaItem(item, cue)
            crossfadePlayer.prepare()
            val ready = withTimeoutOrNull(HANDOFF_READY_TIMEOUT_MS) { crossfadePlayer.awaitReady() } == true
            if (!ready) return false
            if (exoPlayer.currentPosition > cue) return@repeat
            while (true) {
                val gap = cue - exoPlayer.currentPosition
                if (gap <= 0L) break
                delay(if (gap > HANDOFF_COARSE_GAP_MS) (gap - HANDOFF_COARSE_GAP_MS / 2).coerceAtMost(HANDOFF_COARSE_STEP_MS) else HANDOFF_POLL_MS)
            }
            crossfadePlayer.play()
            withTimeoutOrNull(HANDOFF_RENDER_TIMEOUT_MS) {
                while (crossfadePlayer.currentPosition < cue + HANDOFF_RENDER_MARGIN_MS) delay(HANDOFF_POLL_MS)
            }
            for (step in 1..HANDOFF_BLEND_STEPS) {
                val gains = equalPowerGains(step / HANDOFF_BLEND_STEPS.toFloat())
                setCrossfadeVolume(outgoingVolume * gains.incoming)
                exoPlayer.volume = (outgoingVolume * gains.outgoing).coerceIn(0f, 1f)
                delay(HANDOFF_BLEND_STEP_MS)
            }
            exoPlayer.volume = 0f
            return true
        }
        return false
    }

    private suspend fun ExoPlayer.awaitReady(): Boolean = suspendCancellableCoroutine { continuation ->
        if (playbackState == Player.STATE_READY) {
            continuation.resume(true)
            return@suspendCancellableCoroutine
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && continuation.isActive) {
                    removeListener(this)
                    continuation.resume(true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (continuation.isActive) {
                    removeListener(this)
                    continuation.resume(false)
                }
            }
        }
        addListener(listener)
        continuation.invokeOnCancellation { removeListener(listener) }
    }

    private data class EqualPowerGains(val outgoing: Float, val incoming: Float)

    private fun equalPowerGains(progress: Float): EqualPowerGains {
        val clampedProgress = progress.coerceIn(0f, 1f)
        val radians = clampedProgress.toDouble() * (Math.PI / 2.0)
        return EqualPowerGains(
            outgoing = cos(radians).toFloat(),
            incoming = sin(radians).toFloat(),
        )
    }

    fun cancelCrossfade() {
        if (qualitySwapActive) upgradeJob?.cancel()
        crossfadeJob?.cancel()
        crossfadeJob = null
        earlyPreloadJob?.cancel()
        earlyPreloadJob = null

        preloadedUpcomingSongId = null
        if (crossfadePlayerLazy.isInitialized()) {
            crossfadePlayer.stop()
            crossfadePlayer.clearMediaItems()
            crossfadePlayer.volume = 0f
        }
        flipPendingIncoming()
        progressFromStandby = false
        _crossfadeMixing.value = false
        if (_crossfadeActive.value) {
            _crossfadeActive.value = false
            setMainVolume(1f)
        }
    }

    private fun isLocalUri(uri: Uri?): Boolean = uri?.scheme == "content" || uri?.scheme == "file"

    private fun isHlsUrl(url: String): Boolean =
        url.contains(".m3u8", ignoreCase = true) ||
            url.contains("hls_variant", ignoreCase = true) ||
            url.contains("hls_playlist", ignoreCase = true) ||
            url.contains("manifest.googlevideo.com", ignoreCase = true) ||
            musicRepository.audioMimeTypeForStream(url) == "application/x-mpegURL"

    // Los directos (HLS) NO pasan por la caché de canciones: la lista de segmentos cambia cada
    // pocos segundos y, cacheada, se quedaría congelada. Fuente HLS directa a la red.
    private val liveDataSourceFactory by lazy {
        DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
    }

    /** Carga [song] en el reproductor principal: HLS directo para directos, normal para el resto. */
    private fun loadMedia(song: Song, streamUrl: String, startPositionMs: Long? = null) {
        currentStreamUrl = streamUrl
        val live = isHlsUrl(streamUrl)
        // Solo audio: un directo de YouTube trae vídeo; se desactiva y se limita al mínimo.
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, live)
            .apply { if (live) setMaxVideoSize(426, 240) else clearVideoSizeConstraints() }
            .build()
        val item = buildMediaItem(song, streamUrl)
        if (live) {
            val source = HlsMediaSource.Factory(liveDataSourceFactory).createMediaSource(item)
            if (startPositionMs != null) exoPlayer.setMediaSource(source, C.TIME_UNSET) else exoPlayer.setMediaSource(source)
        } else if (startPositionMs != null) {
            exoPlayer.setMediaItem(item, startPositionMs)
        } else {
            exoPlayer.setMediaItem(item)
        }
    }

    private fun cacheKeyFor(song: Song, uri: Uri): String {
        val host = uri.host.orEmpty()
        return if (host.contains("googlevideo", ignoreCase = true)) {
            song.videoId
        } else {
            "${song.videoId}~${Integer.toHexString(host.hashCode())}"
        }
    }

    private fun cancelQualityUpgrade() {
        upgradeGeneration++
        upgradeJob?.cancel()
        upgradeJob = null
    }

    private fun startQualityUpgrade(song: Song) {
        cancelQualityUpgrade()
        val lookup = QualityUpgrade.take(song.videoId) ?: return
        val fallbackUrl = currentStreamUrl ?: return
        val serialAtStart = formatSerial.value
        upgradeJob = playerScope.launch {
            runQualityUpgrade(song, lookup, fallbackUrl, serialAtStart)
        }
    }

    private suspend fun runQualityUpgrade(
        song: Song,
        lookup: Deferred<UpgradeCandidate?>,
        fallbackUrl: String,
        serialAtStart: Int,
    ) {
        val candidate = withTimeoutOrNull(QualityUpgrade.LOOKUP_TIMEOUT_MS) { lookup.await() } ?: return
        if (candidate.isManifest || candidate.url == fallbackUrl) return
        if (_currentSong.value?.id != song.id) return
        withTimeoutOrNull(QualityUpgrade.QUALITY_WAIT_MS) { formatSerial.first { it > serialAtStart } }
        val playing = _audioQuality.value
        if (!QualityUpgrade.isWorthSwapping(candidate, playing)) return
        val referenceSec = if (exoPlayer.duration > 0L) (exoPlayer.duration / 1000L).toInt() else song.durationSeconds
        if (!QualityUpgrade.durationAgrees(candidate.durationSec, referenceSec)) return
        if (!musicRepository.probeUpgradeStream(candidate.url)) return
        val ready = withTimeoutOrNull(QualityUpgrade.SWAP_WINDOW_MS) { awaitSwapWindow(song) } ?: false
        if (!ready) return
        swapToUpgrade(song, candidate, fallbackUrl, playing)
    }

    private suspend fun awaitSwapWindow(song: Song): Boolean {
        while (true) {
            if (_currentSong.value?.id != song.id) return false
            val total = exoPlayer.duration
            if (total > 0L && total - exoPlayer.currentPosition < QualityUpgrade.MIN_REMAINING_MS) return false
            if (!_crossfadeActive.value && exoPlayer.playbackState == Player.STATE_READY && exoPlayer.isPlaying) return true
            delay(300L)
        }
    }

<<<<<<< HEAD
    /** Espera (sin bloquear) a que [player] llegue a [target] ms; false si la canción cambió o se pausó. */
    private suspend fun awaitPosition(player: ExoPlayer, target: Long, song: Song, requirePlaying: Boolean): Boolean {
        while (true) {
            if (_currentSong.value?.id != song.id) return false
            if (requirePlaying && !player.isPlaying) return false
            val gap = target - player.currentPosition
            if (gap <= 0L) return true
            delay(if (gap > HANDOFF_COARSE_GAP_MS) (gap - HANDOFF_COARSE_GAP_MS / 2).coerceAtMost(HANDOFF_COARSE_STEP_MS) else HANDOFF_POLL_MS)
        }
    }

    /** Mezcla muy corta (equal-power) entre dos reproductores que suenan el mismo contenido. */
    private suspend fun blendSameTrack(fromMain: Boolean) {
        for (step in 1..SWAP_BLEND_STEPS) {
            val gains = equalPowerGains(step / SWAP_BLEND_STEPS.toFloat())
            if (fromMain) {
                setMainVolume(gains.outgoing)
                setCrossfadeVolume(gains.incoming)
            } else {
                setCrossfadeVolume(gains.outgoing)
                setMainVolume(gains.incoming)
            }
            delay(SWAP_BLEND_STEP_MS)
        }
    }

    /**
     * Cambia a la fuente de mayor calidad SIN cortes: el stream mejorado se prepara en el reproductor
     * secundario, entra con una mezcla de unos 300 ms mientras el principal sigue sonando, y después el
     * principal se recarga en silencio con la fuente nueva y recupera el protagonismo con otra mezcla.
     * Si algo falla en la fase 1 el reproductor principal ni se toca.
     */
=======
    private var qualitySwapActive = false

>>>>>>> 166ffdc (.)
    private suspend fun swapToUpgrade(
        song: Song,
        candidate: UpgradeCandidate,
        fallbackUrl: String,
        playing: com.frikimusic.data.audio.AudioQuality?,
    ) {
<<<<<<< HEAD
        val main = exoPlayer
        val standby = crossfadePlayer
        val previousDurationMs = main.duration.takeIf { it > 0L } ?: 0L
        var mainPausedByUs = false
        var mainHoldsUpgrade = false
        var standbyAudible = false
        swapUserPaused = false
        swapActive = true
        holdStandbyPublish = true
        try {
            crossfadeLoudness.targetGainDb = mainLoudness.targetGainDb
            preloadedUpcomingSongId = null
            standby.pause()
            standby.volume = 0f
=======
        // En pausa no hay audio que cortar: se recarga directamente en la posición actual.
        if (!exoPlayer.isPlaying || _crossfadeActive.value) {
            swapToUpgradeDirect(song, candidate, fallbackUrl, playing)
            return
        }
        val outgoingItem = exoPlayer.currentMediaItem ?: return
        val outgoingVolume = exoPlayer.volume.takeIf { it > 0f } ?: 1f
        val previousDurationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L

        earlyPreloadJob?.cancel()
        earlyPreloadJob = null
        preloadedUpcomingSongId = null
        qualitySwapActive = true
        _crossfadeActive.value = true
        try {
            crossfadeLoudness.targetGainDb = loudnessGainProvider.cachedGainDb(song.videoId) ?: 0.0
            // Paso 1: La canción actual sigue sonando sin cortes en el reproductor de reserva.
            if (!handOffOutgoing(outgoingItem, outgoingVolume, 0L, immediate = true)) {
                swapToUpgradeDirect(song, candidate, fallbackUrl, playing)
                return
            }
            progressFromStandby = true

            // Paso 2: El reproductor principal carga la fuente mejorada en silencio y se sincroniza.
            upgradedSongId = song.id
            upgradeFallbackUrl = fallbackUrl
            val serialBefore = formatSerial.value
            var loaded = loadSilentlyInSync(song, candidate.url)
            var keepUpgrade = loaded
            if (loaded) {
                withTimeoutOrNull(QualityUpgrade.QUALITY_WAIT_MS) { formatSerial.first { it > serialBefore } }
                val measured = _audioQuality.value
                val newDurationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
                val durationOk = QualityUpgrade.durationAgrees(
                    (newDurationMs / 1000L).toInt(),
                    (previousDurationMs / 1000L).toInt(),
                )
                val measuredCandidate = measured
                    ?.let { UpgradeCandidate(candidate.url, candidate.mimeType, null, it.bitrateKbps, it.lossless) }
                    ?: candidate
                keepUpgrade = durationOk && QualityUpgrade.isWorthSwapping(measuredCandidate, playing)
            }
            if (!keepUpgrade) {
                // La mejora no sirve: se vuelve a la fuente anterior con el mismo cambio sin cortes.
                upgradedSongId = null
                upgradeFallbackUrl = null
                QualityUpgrade.block(song.videoId)
                Log.w(TAG, "Mejora de calidad descartada para '${song.title}', se vuelve a la fuente anterior")
                loaded = loadSilentlyInSync(song, fallbackUrl)
                if (!loaded) {
                    loadMedia(song, fallbackUrl, crossfadePlayer.currentPosition)
                    exoPlayer.prepare()
                    exoPlayer.play()
                }
            } else {
                Log.d(TAG, "Mejora de calidad: '${song.title}' cambió de fuente sin cortes")
            }

            // Paso 3: Fundido corto de la fuente de reserva a la principal.
            for (step in 1..SWAP_BLEND_STEPS) {
                val gains = equalPowerGains(step / SWAP_BLEND_STEPS.toFloat())
                setMainVolume(gains.incoming)
                setCrossfadeVolume(outgoingVolume * gains.outgoing)
                delay(SWAP_BLEND_STEP_MS)
            }
        } finally {
            if (crossfadePlayerLazy.isInitialized()) {
                crossfadePlayer.pause()
                crossfadePlayer.volume = 0f
                crossfadePlayer.stop()
                crossfadePlayer.clearMediaItems()
            }
            progressFromStandby = false
            qualitySwapActive = false
            _crossfadeActive.value = false
            if (exoPlayerLazy.isInitialized()) {
                setMainVolume(1f)
                _isPlaying.value = exoPlayer.isPlaying
                updateProgress()
            }
        }
    }

    /**
     * Carga [url] en el reproductor principal con volumen 0 y lo deja sonando alineado con el de
     * reserva (diferencia de pocas decenas de ms) para poder mezclarlos sin que se note el cambio.
     */
    private suspend fun loadSilentlyInSync(song: Song, url: String): Boolean {
        setMainVolume(0f)
        loadMedia(song, url, crossfadePlayer.currentPosition + SWAP_LEAD_MS)
        exoPlayer.prepare()
        exoPlayer.play()
        if (withTimeoutOrNull(QualityUpgrade.READY_WAIT_MS) { exoPlayer.awaitReady() } != true) return false
        repeat(SWAP_SYNC_ATTEMPTS) {
            val drift = exoPlayer.currentPosition - crossfadePlayer.currentPosition
            if (kotlin.math.abs(drift) <= SWAP_SYNC_TOLERANCE_MS) return true
            exoPlayer.seekTo(crossfadePlayer.currentPosition + SWAP_SYNC_SEEK_AHEAD_MS)
            if (withTimeoutOrNull(QualityUpgrade.READY_WAIT_MS) { exoPlayer.awaitReady() } != true) return false
        }
        return kotlin.math.abs(exoPlayer.currentPosition - crossfadePlayer.currentPosition) <= SWAP_FINAL_TOLERANCE_MS
    }

    /** Cambio de fuente simple (con un pequeño corte); solo se usa en pausa o si falla la vía sin cortes. */
    private suspend fun swapToUpgradeDirect(
        song: Song,
        candidate: UpgradeCandidate,
        fallbackUrl: String,
        playing: com.frikimusic.data.audio.AudioQuality?,
    ) {
        val player = exoPlayer
        val position = player.currentPosition
        val previousDurationMs = player.duration.takeIf { it > 0L } ?: 0L
        val serialBefore = formatSerial.value
        upgradedSongId = song.id
        upgradeFallbackUrl = fallbackUrl
        Log.d(TAG, "Mejora de calidad: '${song.title}' cambia a la fuente de mayor calidad en ${position}ms")
        loadMedia(song, candidate.url, position)
        player.prepare()
        val ready = withTimeoutOrNull(QualityUpgrade.READY_WAIT_MS) {
            while (upgradedSongId == song.id && player.playbackState != Player.STATE_READY) delay(100L)
            upgradedSongId == song.id
        }
        if (ready != true) {
            if (upgradedSongId == song.id) revertUpgrade(song, position)
            return
        }
        withTimeoutOrNull(QualityUpgrade.QUALITY_WAIT_MS) { formatSerial.first { it > serialBefore } }
        val measured = _audioQuality.value
        val newDurationMs = player.duration.takeIf { it > 0L } ?: 0L
        val durationOk = QualityUpgrade.durationAgrees(
            (newDurationMs / 1000L).toInt(),
            (previousDurationMs / 1000L).toInt(),
        )
        val measuredCandidate = measured
            ?.let { UpgradeCandidate(candidate.url, candidate.mimeType, null, it.bitrateKbps, it.lossless) }
            ?: candidate
        if (!durationOk || !QualityUpgrade.isWorthSwapping(measuredCandidate, playing)) {
            revertUpgrade(song, player.currentPosition)
        }
    }
>>>>>>> 166ffdc (.)

            // Fase 1: preparar el stream mejorado en el secundario, en pausa y en un punto futuro de la pista.
            var cue = 0L
            var prepared = false
            for (lead in SWAP_LEADS_MS) {
                if (!main.isPlaying || _currentSong.value?.id != song.id) return
                cue = main.currentPosition + lead
                if (previousDurationMs > 0L && cue > previousDurationMs - QualityUpgrade.MIN_REMAINING_MS / 2) return
                val serialBefore = standbyFormatSerial.value
                standbyQuality = null
                standby.setMediaItem(buildMediaItem(song, candidate.url), cue)
                standby.prepare()
                if (withTimeoutOrNull(QualityUpgrade.READY_WAIT_MS) { standby.awaitReady() } != true) return
                withTimeoutOrNull(QualityUpgrade.QUALITY_WAIT_MS) { standbyFormatSerial.first { it > serialBefore } }
                if (main.currentPosition < cue - SWAP_MIN_HEADROOM_MS) {
                    prepared = true
                    break
                }
            }
            if (!prepared) return

            val measured = standbyQuality
            val newDurationMs = standby.duration.takeIf { it > 0L } ?: 0L
            val durationOk = previousDurationMs <= 0L || QualityUpgrade.durationAgrees(
                (newDurationMs / 1000L).toInt(),
                (previousDurationMs / 1000L).toInt(),
            )
            val measuredCandidate = measured
                ?.let { UpgradeCandidate(candidate.url, candidate.mimeType, null, it.bitrateKbps, it.lossless) }
                ?: candidate
            if (!durationOk || !QualityUpgrade.isWorthSwapping(measuredCandidate, playing)) {
                QualityUpgrade.block(song.videoId)
                return
            }

            // Fase 2: el secundario entra justo en el punto de corte mientras el principal sigue sonando.
            if (!awaitPosition(main, cue, song, requirePlaying = true)) return
            Log.d(TAG, "Mejora de calidad: '${song.title}' cambia a la fuente de mayor calidad en ${cue}ms (sin corte)")
            standby.play()
            standbyAudible = true
            withTimeoutOrNull(HANDOFF_RENDER_TIMEOUT_MS) {
                while (standby.currentPosition < cue + HANDOFF_RENDER_MARGIN_MS) delay(HANDOFF_POLL_MS)
            }
            blendSameTrack(fromMain = true)
            progressFromStandby = true
            main.pause()
            mainPausedByUs = true
            setMainVolume(0f)

            // Fase 3: el principal se recarga en silencio con la fuente nueva (o la anterior si falla).
            var mainUrl = candidate.url
            var resumeAt = 0L
            var mainReady = false
            for (attempt in 0 until 3) {
                if (attempt == 2) {
                    mainUrl = fallbackUrl
                    QualityUpgrade.block(song.videoId)
                }
                val lead = SWAP_LEADS_MS[attempt.coerceAtMost(SWAP_LEADS_MS.lastIndex)]
                resumeAt = standby.currentPosition + lead
                loadMedia(song, mainUrl, resumeAt)
                main.prepare()
                mainReady = withTimeoutOrNull(QualityUpgrade.READY_WAIT_MS) { main.awaitReady() } == true
                if (mainReady && standby.currentPosition < resumeAt - SWAP_MIN_HEADROOM_MS) break
                mainReady = false
            }
            if (!mainReady) return
            mainHoldsUpgrade = mainUrl == candidate.url

            // Fase 4: el principal vuelve a ser el que suena, con otra mezcla corta entre el mismo contenido.
            if (!awaitPosition(standby, resumeAt, song, requirePlaying = false)) return
            main.play()
            withTimeoutOrNull(HANDOFF_RENDER_TIMEOUT_MS) {
                while (main.currentPosition < resumeAt + HANDOFF_RENDER_MARGIN_MS) delay(HANDOFF_POLL_MS)
            }
            blendSameTrack(fromMain = false)
            mainPausedByUs = false
            standbyAudible = false
            _audioQuality.value = if (mainHoldsUpgrade) _audioQuality.value else playing
        } finally {
            swapActive = false
            holdStandbyPublish = false
            progressFromStandby = false
            val sameSong = _currentSong.value?.id == song.id && exoPlayerLazy.isInitialized()
            if (sameSong && mainPausedByUs) {
                // El cambio se interrumpió con el principal en pausa: se retoma donde va el secundario.
                val position = if (standbyAudible) standby.currentPosition else main.currentPosition
                if (main.currentMediaItem?.mediaId != song.videoId || main.playbackState == Player.STATE_IDLE) {
                    loadMedia(song, fallbackUrl, position)
                    main.prepare()
                } else {
                    main.seekTo(position)
                }
                if (!swapUserPaused) main.play()
            }
            if (sameSong) setMainVolume(1f)
            if (!_crossfadeActive.value && crossfadeJob?.isActive != true && crossfadePlayerLazy.isInitialized()) {
                crossfadePlayer.pause()
                crossfadePlayer.stop()
                crossfadePlayer.clearMediaItems()
                crossfadePlayer.volume = 0f
            }
            if (sameSong) {
                _isLoading.value = false
                _isPlaying.value = exoPlayer.isPlaying || _crossfadeActive.value
                updateProgress()
            }
        }
    }

    private fun buildMediaItem(song: Song, streamUrl: String): MediaItem = MediaItem.Builder()
        .setUri(
            Uri.parse(streamUrl).let { parsed ->
                if (isLocalUri(parsed) || isHlsUrl(streamUrl)) parsed else parsed.buildUpon().fragment(cacheKeyFor(song, parsed)).build()
            }
        )
        .apply {
            if (isHlsUrl(streamUrl)) {
                setMimeType(MimeTypes.APPLICATION_M3U8)
            } else {
                musicRepository.audioMimeTypeForStream(streamUrl)?.let { setMimeType(it) }
            }
        }
        .setMediaId(song.videoId)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setArtworkUri(song.thumbnailUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build()
        )
        .build()

     
    fun stop() {
        cancelCrossfade()
        cancelQualityUpgrade()
        errorRecoveryJob?.cancel()
        errorRecoveryJob = null
        recordCurrentSessionPlay()
        if (exoPlayerLazy.isInitialized()) {
            exoPlayer.pause()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        _currentSong.value = null
        _isPlaying.value = false
        _isLoading.value = false
        _progress.value = 0L
        _duration.value = 0L
    }

    fun togglePlayPause() {
        if (!exoPlayerLazy.isInitialized() || exoPlayer.currentMediaItem == null) {
            resumeRestoredSong()
            return
        }
        if (swapActive) {
            swapUserPaused = true
            cancelQualityUpgrade()
            exoPlayer.pause()
        } else if (exoPlayer.isPlaying) {
            cancelCrossfade()
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    private fun resumeRestoredSong() {
        val song = _currentSong.value ?: return
        _isLoading.value = true
        playerScope.launch {
            val streamUrl = try {
                musicRepository.getAudioStreamUrl(song)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (streamUrl != null) {
                playSong(song, streamUrl)
            } else {
                _isLoading.value = false
            }
        }
    }

    fun seekTo(position: Long) {
        val target = position.coerceAtLeast(0L)
        _progress.value = target
        if (swapActive) cancelQualityUpgrade()
        if (_crossfadeActive.value) cancelCrossfade()
        if (exoPlayerLazy.isInitialized()) exoPlayer.seekTo(target)
    }

    fun updateProgress() {
        if (!exoPlayerLazy.isInitialized()) return
        _progress.value = if (progressFromStandby && crossfadePlayerLazy.isInitialized()) {
            crossfadePlayer.currentPosition
        } else {
            exoPlayer.currentPosition
        }
    }

    fun release() {
        crossfadeJob?.cancel()
        earlyPreloadJob?.cancel()
        playerScope.cancel()
        if (mainLoudnessLazy.isInitialized()) mainLoudness.release()
        if (crossfadeLoudnessLazy.isInitialized()) crossfadeLoudness.release()
        if (exoPlayerLazy.isInitialized()) exoPlayer.release()
        if (crossfadePlayerLazy.isInitialized()) crossfadePlayer.release()
        synchronized(cacheLock) {
            runCatching { simpleCacheInstance?.release() }
            simpleCacheInstance = null
        }
    }

    fun songCacheDirectory(): File = songCacheDir()

    fun applySongCacheMaxBytes() {
        synchronized(cacheLock) {
            runCatching { simpleCacheInstance?.release() }
            simpleCacheInstance = null
        }
        if (cacheDataSourceFactoryLazy.isInitialized()) {
            cacheDataSourceFactory.setCache(currentCache())
        }
    }

    fun clearSongCache() {
        synchronized(cacheLock) {
            runCatching { simpleCacheInstance?.release() }
            simpleCacheInstance = null
            runCatching { songCacheDir().deleteRecursively() }
        }
        if (cacheDataSourceFactoryLazy.isInitialized()) {
            cacheDataSourceFactory.setCache(currentCache())
        }
    }

    private companion object {
        const val TAG = "Frikimusic"

        const val FADE_STEP_MS = 25L
        const val FADE_TAIL_MARGIN_MS = 300L
        const val FADE_EXTENSION_MS = 2_500L
        const val MIN_FADE_MS = 600L
        const val QUICK_FADE_MS = 200L

        const val HANDOFF_ATTEMPTS = 2
        const val HANDOFF_CUE_AHEAD_MS = 900L
        const val HANDOFF_SAFETY_MS = 250L
        const val HANDOFF_COARSE_GAP_MS = 120L
        const val HANDOFF_COARSE_STEP_MS = 250L
        const val HANDOFF_AT = 0.5f
        const val INCOMING_PREP_DEFAULT_MS = 1_400L
        const val INCOMING_PREP_MIN_MS = 300L
        const val INCOMING_PREP_MAX_MS = 4_000L
        const val HANDOFF_READY_TIMEOUT_MS = 3_500L
        const val HANDOFF_RENDER_TIMEOUT_MS = 500L
        const val HANDOFF_RENDER_MARGIN_MS = 20L
        const val HANDOFF_POLL_MS = 4L
        const val HANDOFF_BLEND_STEPS = 10
        const val HANDOFF_BLEND_STEP_MS = 10L
<<<<<<< HEAD
        const val SWAP_BLEND_STEPS = 15
        const val SWAP_BLEND_STEP_MS = 20L
        const val SWAP_MIN_HEADROOM_MS = 400L
        val SWAP_LEADS_MS = longArrayOf(3_000L, 5_000L, 8_000L)
=======
        const val SWAP_LEAD_MS = 1_500L
        const val SWAP_SYNC_ATTEMPTS = 3
        const val SWAP_SYNC_TOLERANCE_MS = 70L
        const val SWAP_SYNC_SEEK_AHEAD_MS = 80L
        const val SWAP_FINAL_TOLERANCE_MS = 250L
        const val SWAP_BLEND_STEPS = 12
        const val SWAP_BLEND_STEP_MS = 25L
>>>>>>> 166ffdc (.)
        const val INCOMING_READY_TIMEOUT_MS = 8_000L

        const val PROGRESS_UPDATE_INTERVAL_MS = 125L

        const val EARLY_PRELOAD_DELAY_MS = 1_000L

        const val MAX_PLAYBACK_RETRIES = 2
        const val RETRY_DELAY_MS = 600L
    }
}

private class PlayerLoudnessBinder(private val player: ExoPlayer, private val rustSink: RustAudioSink? = null) {
    private var enhancer: LoudnessEnhancer? = null
    private var boundSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    var attenuationFactor: Float = 1f
        private set

    var targetGainDb: Double = 0.0
        set(value) {
            field = value
            attenuationFactor = min(1.0, 10.0.pow(value / 20.0)).toFloat().coerceIn(0f, 1f)
            applyBoost()
        }

    init {
        // Con el motor Rust no hay AudioTrack al que colgar LoudnessEnhancer: el refuerzo se aplica dentro del motor.
        if (rustSink == null) {
            player.addAnalyticsListener(object : AnalyticsListener {
                override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                    bind(audioSessionId)
                }
            })
            bind(player.audioSessionId)
        }
    }

    private fun bind(sessionId: Int) {
        if (sessionId == boundSessionId || sessionId == C.AUDIO_SESSION_ID_UNSET) return
        boundSessionId = sessionId
        runCatching { enhancer?.release() }
        enhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        applyBoost()
    }

    private fun applyBoost() {
        if (rustSink != null) {
            rustSink.setBoostDb(targetGainDb.coerceIn(0.0, MAX_BOOST_MILLIBELS / 100.0).toFloat())
            return
        }
        val boostMillibels = (targetGainDb.coerceAtLeast(0.0) * 100).toInt().coerceIn(0, MAX_BOOST_MILLIBELS)
        runCatching {
            enhancer?.setTargetGain(boostMillibels)
            enhancer?.enabled = boostMillibels > 0
        }
    }

    fun release() {
        runCatching { enhancer?.release() }
        enhancer = null
    }

    private companion object {

        const val MAX_BOOST_MILLIBELS = 1200
    }
}

 




/** Como `lazy`, pero se puede olvidar el valor para volver a crearlo (cambio de motor de reproducción). */
private class ResettableLazy<T : Any>(private val factory: () -> T) {
    @Volatile private var instance: T? = null

    val value: T
        get() = instance ?: synchronized(this) { instance ?: factory().also { instance = it } }

    fun isInitialized(): Boolean = instance != null

    /** Olvida el valor y lo devuelve (null si aún no se había creado) para que el llamador lo libere. */
    fun reset(): T? = synchronized(this) { instance.also { instance = null } }
}

@UnstableApi
private class SchemeRoutingDataSource(
    private val local: DataSource,
    private val remote: DataSource,
) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        local.addTransferListener(transferListener)
        remote.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val target = when (dataSpec.uri.scheme) {
            "content", "file", "android.resource", "asset", "rawresource", "data" -> local
            else -> remote
        }
        active = target
        return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(active) { "read() antes de open()" }.read(buffer, offset, length)

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            active?.close()
        } finally {
            active = null
        }
    }
}
