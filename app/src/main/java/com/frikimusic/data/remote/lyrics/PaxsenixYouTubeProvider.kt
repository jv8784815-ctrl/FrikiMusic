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
class PaxsenixYouTubeProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.PAXSENIX_YOUTUBE

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        val query = "$title $artist"
        val durationMs = if (durationSeconds > 0) durationSeconds * 1000L else 0L

        val search = PaxsenixSupport.api.searchYouTube(query)
        if (!search.isSuccessful) throw IllegalStateException("Paxsenix/YouTube: búsqueda falló (${search.code()})")
        val items = search.body() ?: throw IllegalStateException("Paxsenix/YouTube: respuesta vacía")

        val best = (if (durationMs > 0) {
            items.minByOrNull { abs(it.durationMs - durationMs) }
                ?.takeIf { abs(it.durationMs - durationMs) < PaxsenixSupport.DURATION_TOLERANCE_MS }
        } else items.firstOrNull()) ?: throw IllegalStateException("Paxsenix/YouTube: sin resultados")

        val trackName = best.name ?: best.title ?: ""
        val titleSim = PaxsenixSupport.calculateStringSimilarity(title, trackName)
        if (titleSim < PaxsenixSupport.MIN_TITLE_SIMILARITY) {
            throw IllegalStateException("Paxsenix/YouTube: baja confianza de coincidencia ($trackName, sim=$titleSim)")
        }

        val resp = PaxsenixSupport.api.getYouTubeLyrics(best.realId)
        if (!resp.isSuccessful) throw IllegalStateException("Paxsenix/YouTube: letras HTTP ${resp.code()}")

        val text = PaxsenixSupport.extractLyricsFromString(resp.body())
            ?: throw IllegalStateException("Paxsenix/YouTube: letras vacías")

        val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }
        LyricsResult(
            plainLyrics = if (synced == null) text else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name,
        )
    }.onFailure { Log.d(PaxsenixSupport.TAG, "Paxsenix/YouTube falló: ${it.message}") }
}
