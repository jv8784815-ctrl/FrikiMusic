/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import com.frikimusic.data.repository.AudioQuality
import com.frikimusic.ytplayback.YTPlayback
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InnerTubeStreamExtractor @Inject constructor() {

    suspend fun getAudioStreamUrl(videoId: String, quality: AudioQuality = AudioQuality.AUTOMATIC): String? =
        YTPlayback.resolveAudioStream(videoId, quality)?.streamUrl
}
