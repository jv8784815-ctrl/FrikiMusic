/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.AudioQuality
import com.frikimusic.data.repository.PlayerAudioSettingsRepository
import com.frikimusic.data.repository.PlayerEngine
import com.frikimusic.player.rust.RustAudioNative
import com.frikimusic.data.repository.StreamEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class PlayerAudioSettingsViewModel @Inject constructor(
    private val settings: PlayerAudioSettingsRepository,
    private val queueManager: com.frikimusic.player.QueueManager,
) : ViewModel() {

    val crossfadeEnabled = settings.crossfadeEnabled
    val crossfadeSeconds = settings.crossfadeSeconds
    val audioQuality = settings.audioQuality
    val streamEngine = settings.streamEngine
    val playerEngine = settings.playerEngine

    val highQualityAvailable: Boolean = RustAudioNative.isAvailable
    val highQualityError: String? = RustAudioNative.loadError
    val skipSilenceEnabled = settings.skipSilenceEnabled
    val normalizeVolumeEnabled = settings.normalizeVolumeEnabled
    val autoDownloadOnLikeEnabled = settings.autoDownloadOnLikeEnabled
    val skipPlayedInQueue = queueManager.skipPlayed

    fun setCrossfadeEnabled(value: Boolean) = settings.setCrossfadeEnabled(value)
    fun setCrossfadeSeconds(value: Int) = settings.setCrossfadeSeconds(value)
    fun setAudioQuality(value: AudioQuality) = settings.setAudioQuality(value)
    fun setStreamEngine(value: StreamEngine) = settings.setStreamEngine(value)
    fun setPlayerEngine(value: PlayerEngine) = settings.setPlayerEngine(value)
    fun setSkipSilenceEnabled(value: Boolean) = settings.setSkipSilenceEnabled(value)
    fun setNormalizeVolumeEnabled(value: Boolean) = settings.setNormalizeVolumeEnabled(value)
    fun setAutoDownloadOnLikeEnabled(value: Boolean) = settings.setAutoDownloadOnLikeEnabled(value)
    fun setSkipPlayedInQueue(value: Boolean) = queueManager.setSkipPlayed(value)

    companion object {
        val SECONDS_RANGE = PlayerAudioSettingsRepository.MIN_SECONDS..PlayerAudioSettingsRepository.MAX_SECONDS
    }
}
