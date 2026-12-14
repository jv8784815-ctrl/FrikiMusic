/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path

interface PipedApi {

    @GET("streams/{videoId}")
    suspend fun getStreams(@Path("videoId") videoId: String): PipedResponse

    companion object {
        const val BASE_URL = "https://pipedapi.kavin.rocks/"
    }
}

data class PipedResponse(
    @SerializedName("audioStreams") val audioStreams: List<PipedAudioStream>
)

data class PipedAudioStream(
    @SerializedName("url") val url: String,
    @SerializedName("bitrate") val bitrate: Int,
    @SerializedName("mimeType") val mimeType: String,
    @SerializedName("quality") val quality: String
)
