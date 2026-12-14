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

@Singleton
class UnisonProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.UNISON

    companion object {
        const val TAG = "Frikimusic"
    }

    private val api: UnisonApi by lazy {
        Retrofit.Builder()
            .baseUrl(UnisonApi.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UnisonApi::class.java)
    }

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?
    ): Result<LyricsResult> = runCatching {

        val searchResp = api.search(title, artist, album, durationSeconds.takeIf { it > 0 })
        if (searchResp.isSuccessful) {
            val summaries = searchResp.body()?.data
            if (!summaries.isNullOrEmpty()) {
                for (summary in summaries) {
                    val vid = summary.videoId
                    val resp = if (!vid.isNullOrBlank()) {
                        api.getByVideoId(vid)
                    } else {
                        api.getById(summary.id)
                    }

                    if (resp.isSuccessful) {
                        val entry = resp.body()?.data
                        if (entry != null && entry.lyrics.isNotBlank()) {
                            return@runCatching entry.toLyricsResult()
                        }
                    }
                }
            }
        }

        if (!videoId.isNullOrBlank()) {
            val resp = api.getByVideoId(videoId)
            if (resp.isSuccessful) {
                val entry = resp.body()?.data
                if (entry != null && entry.lyrics.isNotBlank()) {
                    return@runCatching entry.toLyricsResult()
                }
            }
        }

        throw IllegalStateException("Unison: no lyrics found")
    }

    private fun UnisonEntry.toLyricsResult(): LyricsResult {
        val synced = LrcParser.parse(lyrics).takeIf { it.isNotEmpty() }
        return LyricsResult(
            plainLyrics = if (synced == null) lyrics else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name
        )
    }
}
