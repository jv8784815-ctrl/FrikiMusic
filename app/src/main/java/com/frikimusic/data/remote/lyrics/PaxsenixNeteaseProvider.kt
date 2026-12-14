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
import kotlin.math.abs

 
@Singleton
class PaxsenixNeteaseProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.PAXSENIX_NETEASE

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        val query = "$title $artist"
        val durationMs = if (durationSeconds > 0) durationSeconds * 1000L else 0L

        val search = PaxsenixSupport.api.searchNetease(query)
        if (!search.isSuccessful) throw IllegalStateException("Paxsenix/NetEase: búsqueda falló (${search.code()})")
        val songs = search.body()?.result?.songs ?: throw IllegalStateException("Paxsenix/NetEase: sin resultados")

        val best = (if (durationMs > 0) {
            songs.minByOrNull { abs(it.duration - durationMs) }
                ?.takeIf { abs(it.duration - durationMs) < PaxsenixSupport.DURATION_TOLERANCE_MS }
        } else songs.firstOrNull()) ?: throw IllegalStateException("Paxsenix/NetEase: sin coincidencias")

        val titleSim = PaxsenixSupport.calculateStringSimilarity(title, best.name)
        if (titleSim < PaxsenixSupport.MIN_TITLE_SIMILARITY) {
            throw IllegalStateException("Paxsenix/NetEase: baja confianza de coincidencia (${best.name}, sim=$titleSim)")
        }

        val lyricsResp = PaxsenixSupport.api.getNeteaseLyrics(best.id)
        if (!lyricsResp.isSuccessful) throw IllegalStateException("Paxsenix/NetEase: letras HTTP ${lyricsResp.code()}")

        val body = lyricsResp.body() ?: throw IllegalStateException("Paxsenix/NetEase: cuerpo vacío")
        val klyric = body.getAsJsonObject("klyric")?.get("lyric")?.asString
        val lrc = body.getAsJsonObject("lrc")?.get("lyric")?.asString
        val text = klyric?.takeIf { it.isNotBlank() }
            ?: lrc?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Paxsenix/NetEase: sin letras")

         
         
        val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }
        LyricsResult(
            plainLyrics = if (synced == null) text else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name,
        )
    }.onFailure { Log.d(PaxsenixSupport.TAG, "Paxsenix/NetEase falló: ${it.message}") }
}
