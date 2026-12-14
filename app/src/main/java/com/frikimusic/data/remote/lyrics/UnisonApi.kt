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
import retrofit2.http.Query

interface UnisonApi {
    @GET("lyrics/search") suspend fun search(@Query("song") title: String, @Query("artist") artist: String, @Query("album") album: String? = null, @Query("duration") duration: Int? = null, @Query("limit") limit: Int = 5): Response<UnisonSearchResponse>
    @GET("lyrics") suspend fun getByVideoId(@Query("v") videoId: String): Response<UnisonResponse>
    @GET("lyrics/{id}") suspend fun getById(@Path("id") id: Long): Response<UnisonResponse>
    companion object { const val BASE_URL = "https://unison.boidu.dev/" }
}
data class UnisonSearchResponse(val success: Boolean = false, val data: List<UnisonSummary>? = null)
data class UnisonSummary(val id: Long = 0L, val videoId: String? = null, val title: String = "", val artist: String = "")
data class UnisonResponse(val success: Boolean = false, val data: UnisonEntry? = null)
data class UnisonEntry(val lyrics: String = "", val format: String? = null, @SerializedName("syncType") val syncType: String? = null)
