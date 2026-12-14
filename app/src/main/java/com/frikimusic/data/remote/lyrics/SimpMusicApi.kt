/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface SimpMusicApi {
    @GET("{videoId}")
    suspend fun getLyricsByVideoId(@Path("videoId") videoId: String): Response<SimpMusicApiResponse>

    companion object {
        const val BASE_URL = "https://api-lyrics.simpmusic.org/v1/"
    }
}

data class SimpMusicApiResponse(
    val success: Boolean = false,
    val data: List<SimpMusicLyricsData>? = null
)

data class SimpMusicLyricsData(
    @SerializedName("syncedLyrics") val syncedLyrics: String? = null,
    @SerializedName("plainLyrics") val plainLyrics: String? = null,
    @SerializedName("duration") val duration: Double? = null
)
