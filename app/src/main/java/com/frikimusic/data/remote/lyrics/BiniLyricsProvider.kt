/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BiniLyricsProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.BINI_LYRICS

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        require(title.isNotBlank() && artist.isNotBlank()) { "Faltan título o artista" }
        val hit = ExtraLyricsSupport.identifyBini(title, artist, album, durationSeconds)
        val url = hit?.lyricsUrl ?: error("BiniLyrics no encontró la grabación")
        ExtraLyricsSupport.ttmlResult(url, name) ?: error("BiniLyrics no devolvió letras")
    }
}
