package com.frikimusic.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AudioQuality {

    LOW,
    MEDIUM,
    HIGH,

    MAXIMUM,

    AUTOMATIC,
}

 







/**
 * Reproductor que saca el audio.
 * - STANDARD: el de Android (ExoPlayer con MediaCodec y AudioTrack), el de siempre.
 * - HIGH_QUALITY: motor propio en Rust. Decodifica, remuestrea y envía el audio a la salida
 *   sin pasar por el reproductor de Android.
 */
enum class PlayerEngine {
    STANDARD,
    HIGH_QUALITY,
}

enum class StreamEngine {
    NEWPIPE,
    INNERTUBE,
}

@Singleton
class PlayerAudioSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("player_audio_settings", Context.MODE_PRIVATE)

    private val _crossfadeEnabled = MutableStateFlow(preferences.getBoolean(KEY_CROSSFADE_ENABLED, false))
    val crossfadeEnabled: StateFlow<Boolean> = _crossfadeEnabled.asStateFlow()

    private val _crossfadeSeconds = MutableStateFlow(
        preferences.getInt(KEY_CROSSFADE_SECONDS, DEFAULT_SECONDS).coerceIn(MIN_SECONDS, MAX_SECONDS)
    )
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    private val _audioQuality = MutableStateFlow(
        preferences.getString(KEY_AUDIO_QUALITY, null)
            ?.let { saved -> runCatching { AudioQuality.valueOf(saved) }.getOrNull() }
            ?: AudioQuality.AUTOMATIC
    )
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _streamEngine = MutableStateFlow(
        preferences.getString(KEY_STREAM_ENGINE, null)
            ?.let { saved -> runCatching { StreamEngine.valueOf(saved) }.getOrNull() }
            ?: StreamEngine.INNERTUBE
    )
    val streamEngine: StateFlow<StreamEngine> = _streamEngine.asStateFlow()

    fun setStreamEngine(value: StreamEngine) {
        _streamEngine.value = value
        preferences.edit().putString(KEY_STREAM_ENGINE, value.name).apply()
    }

    private val _playerEngine = MutableStateFlow(
        preferences.getString(KEY_PLAYER_ENGINE, null)
            ?.let { saved -> runCatching { PlayerEngine.valueOf(saved) }.getOrNull() }
            ?: PlayerEngine.STANDARD
    )
    val playerEngine: StateFlow<PlayerEngine> = _playerEngine.asStateFlow()

    fun setPlayerEngine(value: PlayerEngine) {
        _playerEngine.value = value
        preferences.edit().putString(KEY_PLAYER_ENGINE, value.name).apply()
    }

    private val _skipSilenceEnabled = MutableStateFlow(preferences.getBoolean(KEY_SKIP_SILENCE_ENABLED, false))
    val skipSilenceEnabled: StateFlow<Boolean> = _skipSilenceEnabled.asStateFlow()

    fun setSkipSilenceEnabled(value: Boolean) {
        _skipSilenceEnabled.value = value
        preferences.edit().putBoolean(KEY_SKIP_SILENCE_ENABLED, value).apply()
    }

    private val _normalizeVolumeEnabled = MutableStateFlow(preferences.getBoolean(KEY_NORMALIZE_VOLUME_ENABLED, false))
    val normalizeVolumeEnabled: StateFlow<Boolean> = _normalizeVolumeEnabled.asStateFlow()

    fun setNormalizeVolumeEnabled(value: Boolean) {
        _normalizeVolumeEnabled.value = value
        preferences.edit().putBoolean(KEY_NORMALIZE_VOLUME_ENABLED, value).apply()
    }

    fun setCrossfadeEnabled(value: Boolean) {
        _crossfadeEnabled.value = value
        preferences.edit().putBoolean(KEY_CROSSFADE_ENABLED, value).apply()
    }

    fun setCrossfadeSeconds(value: Int) {
        val coerced = value.coerceIn(MIN_SECONDS, MAX_SECONDS)
        _crossfadeSeconds.value = coerced
        preferences.edit().putInt(KEY_CROSSFADE_SECONDS, coerced).apply()
    }

    fun setAudioQuality(value: AudioQuality) {
        _audioQuality.value = value
        preferences.edit().putString(KEY_AUDIO_QUALITY, value.name).apply()
    }

    private val _autoDownloadOnLikeEnabled = MutableStateFlow(preferences.getBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, false))
    val autoDownloadOnLikeEnabled: StateFlow<Boolean> = _autoDownloadOnLikeEnabled.asStateFlow()

    fun setAutoDownloadOnLikeEnabled(value: Boolean) {
        _autoDownloadOnLikeEnabled.value = value
        preferences.edit().putBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, value).apply()
    }

    companion object {
        const val MIN_SECONDS = 1
        const val MAX_SECONDS = 12
        const val DEFAULT_SECONDS = 5
        private const val KEY_CROSSFADE_ENABLED = "crossfade_enabled"
        private const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
        private const val KEY_AUDIO_QUALITY = "audio_quality"
        private const val KEY_STREAM_ENGINE = "stream_engine"
        private const val KEY_PLAYER_ENGINE = "player_engine"
        private const val KEY_SKIP_SILENCE_ENABLED = "skip_silence_enabled"
        private const val KEY_NORMALIZE_VOLUME_ENABLED = "normalize_volume_enabled"
        private const val KEY_AUTO_DOWNLOAD_ON_LIKE = "auto_download_on_like_enabled"
    }
}
