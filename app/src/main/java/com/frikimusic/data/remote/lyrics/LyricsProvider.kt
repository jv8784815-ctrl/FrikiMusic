package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult

 







interface LyricsProvider {
     
    val id: LyricsProviderId

     
    val name: String
        get() = id.displayName

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String? = null,
        album: String? = null,
    ): Result<LyricsResult>
}
