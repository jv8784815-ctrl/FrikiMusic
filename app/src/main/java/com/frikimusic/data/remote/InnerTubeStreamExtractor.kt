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
