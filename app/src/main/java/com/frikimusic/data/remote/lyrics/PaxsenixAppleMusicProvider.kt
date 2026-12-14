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
class PaxsenixAppleMusicProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.PAXSENIX_APPLE_MUSIC

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        val query = "$title $artist"
        val durationMs = if (durationSeconds > 0) durationSeconds * 1000L else 0L

        val search = PaxsenixSupport.api.searchAppleMusic(query)
        if (!search.isSuccessful) throw IllegalStateException("Paxsenix/Apple Music: búsqueda falló (${search.code()})")
        val items = search.body() ?: throw IllegalStateException("Paxsenix/Apple Music: respuesta vacía")

        val best = if (durationMs > 0) {
            items.minByOrNull { abs(it.durationMs - durationMs) }
                ?.takeIf { abs(it.durationMs - durationMs) < PaxsenixSupport.DURATION_TOLERANCE_MS }
        } else items.firstOrNull()
            ?: throw IllegalStateException("Paxsenix/Apple Music: sin resultados")

        val trackName = best?.name ?: best?.title ?: ""
        val titleSim = PaxsenixSupport.calculateStringSimilarity(title, trackName)
        if (best == null || titleSim < PaxsenixSupport.MIN_TITLE_SIMILARITY) {
            throw IllegalStateException("Paxsenix/Apple Music: baja confianza de coincidencia ($trackName, sim=$titleSim)")
        }

        val resp = PaxsenixSupport.api.getAppleMusicLyrics(best.realId)
        if (!resp.isSuccessful) throw IllegalStateException("Paxsenix/Apple Music: letras HTTP ${resp.code()}")

        val text = PaxsenixSupport.extractLyricsFromString(resp.body())
            ?: throw IllegalStateException("Paxsenix/Apple Music: letras vacías")

        val synced = TtmlLyricsParser.parse(text).takeIf { it.isNotEmpty() }
            ?: LrcParser.parse(text).takeIf { it.isNotEmpty() }

        LyricsResult(
            plainLyrics = if (synced == null) text else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name,
        )
    }.onFailure { Log.d(PaxsenixSupport.TAG, "Paxsenix/Apple Music falló: ${it.message}") }
}
