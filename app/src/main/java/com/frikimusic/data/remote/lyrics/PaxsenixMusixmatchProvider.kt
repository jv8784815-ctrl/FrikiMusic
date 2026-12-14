/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import android.util.Log
import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.LrcParser
import javax.inject.Inject
import javax.inject.Singleton

 
@Singleton
class PaxsenixMusixmatchProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.PAXSENIX_MUSIXMATCH

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        val query = "$title $artist"
        val wordResp = PaxsenixSupport.api.getMusixmatchLyrics(query, title, artist, durationSeconds.toString())
        val text = if (wordResp.isSuccessful) PaxsenixSupport.extractLyricsFromString(wordResp.body()) else null

        val finalText = text ?: run {
            val defResp = PaxsenixSupport.api.getMusixmatchLyricsDefault(query, title, artist, durationSeconds.toString())
            if (defResp.isSuccessful) PaxsenixSupport.extractLyricsFromString(defResp.body()) else null
        } ?: throw IllegalStateException("Paxsenix/Musixmatch: sin letras")

        val synced = LrcParser.parse(finalText).takeIf { it.isNotEmpty() }
        LyricsResult(
            plainLyrics = if (synced == null) finalText else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name,
        )
    }.onFailure { Log.d(PaxsenixSupport.TAG, "Paxsenix/Musixmatch falló: ${it.message}") }
}
