package com.frikimusic.data.repository

import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.lyrics.LyricsProviderManager
import javax.inject.Inject
import javax.inject.Singleton

 








@Singleton
class LyricsRepository @Inject constructor(
    private val providerManager: LyricsProviderManager,
) {
    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int = 0,
        videoId: String? = null,
        album: String? = null,
    ): LyricsResult? = providerManager.getLyrics(title, artist, durationSeconds, videoId, album)
}
