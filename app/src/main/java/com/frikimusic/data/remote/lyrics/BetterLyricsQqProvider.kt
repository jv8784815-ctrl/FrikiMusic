package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BetterLyricsQqProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.BETTER_LYRICS_QQ

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        require(title.isNotBlank() && artist.isNotBlank()) { "Faltan título o artista" }
        val url = ExtraLyricsSupport.url(
            ENDPOINT,
            "s" to title,
            "a" to artist,
            "d" to durationSeconds.takeIf { it > 0 },
            "al" to album,
        )
        val body = ExtraLyricsSupport.get(url) ?: error("QQ Music no respondió")
        ExtraLyricsSupport.resultFromBody(body, name) ?: error("QQ Music no devolvió letras")
    }

    private companion object {
        const val ENDPOINT = "https://lyrics-api.boidu.dev/qq/getLyrics"
    }
}
