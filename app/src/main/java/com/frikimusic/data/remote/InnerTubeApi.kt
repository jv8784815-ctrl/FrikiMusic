/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import com.frikimusic.data.model.InnerTubePlayerResponse
import com.frikimusic.data.model.InnerTubeSearchResponse
import com.frikimusic.data.model.BrowseRequest
import com.frikimusic.data.model.PlayerRequest
import com.frikimusic.data.model.SearchRequest
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import com.google.gson.JsonObject

interface InnerTubeApi {

    @POST("youtubei/v1/search")
    suspend fun search(
        @Query("key") key: String,
        @Query("prettyPrint") prettyPrint: Boolean = false,
        @Body request: SearchRequest
    ): InnerTubeSearchResponse

    @POST("youtubei/v1/player")
    suspend fun getPlayer(
        @Query("key") key: String,
        @Query("prettyPrint") prettyPrint: Boolean = false,
        @Body request: PlayerRequest
    ): InnerTubePlayerResponse

    @POST("youtubei/v1/browse")
    suspend fun browse(
        @Query("key") key: String,
        @Query("prettyPrint") prettyPrint: Boolean = false,
        @Body request: BrowseRequest,
    ): JsonObject

    companion object {
        const val BASE_URL = "https://music.youtube.com/"
    }
}
