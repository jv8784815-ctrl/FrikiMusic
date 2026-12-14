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
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class SimpMusicProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.SIMPMUSIC

    companion object {
        const val TAG = "Frikimusic"
    }

    private val api: SimpMusicApi by lazy {
        Retrofit.Builder()
            .baseUrl(SimpMusicApi.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SimpMusicApi::class.java)
    }

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?
    ): Result<LyricsResult> {
        return runCatching {
            if (videoId.isNullOrBlank()) throw IllegalStateException("SimpMusic requires videoId")

            val response = api.getLyricsByVideoId(videoId)
            if (!response.isSuccessful) throw IllegalStateException("SimpMusic HTTP ${response.code()}")

            val body = response.body() ?: throw IllegalStateException("SimpMusic empty body")
            if (!body.success) throw IllegalStateException("SimpMusic success=false")

            val tracks = body.data ?: throw IllegalStateException("SimpMusic no data")

            val best = if (durationSeconds > 0 && tracks.size > 1) {
                tracks.minByOrNull { abs((it.duration ?: 0.0) - durationSeconds) }
            } else {
                tracks.firstOrNull()
            } ?: throw IllegalStateException("SimpMusic no tracks")

            val text = best.syncedLyrics?.takeIf { it.isNotBlank() }
                ?: best.plainLyrics?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("SimpMusic no lyrics")

            val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }

            LyricsResult(
                plainLyrics = if (synced == null) text else null,
                syncedLyrics = synced,
                instrumental = false,
                source = name
            )
        }
    }
}
