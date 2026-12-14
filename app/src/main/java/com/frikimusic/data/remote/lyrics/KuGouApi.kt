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
import retrofit2.http.Query

interface KuGouApi {
    @GET("https://mobileservice.kugou.com/api/v3/search/song") suspend fun searchSongs(@Query("version") version: Int = 9108, @Query("plat") plat: Int = 0, @Query("pagesize") pagesize: Int = 8, @Query("showtype") showtype: Int = 0, @Query("keyword") keyword: String): Response<KuGouSearchSongResponse>
    @GET("https://lyrics.kugou.com/search") suspend fun searchLyricsByKeyword(@Query("ver") ver: Int = 1, @Query("man") man: String = "yes", @Query("client") client: String = "pc", @Query("duration") duration: Long? = null, @Query("keyword") keyword: String): Response<KuGouSearchLyricsResponse>
    @GET("https://lyrics.kugou.com/search") suspend fun searchLyricsByHash(@Query("ver") ver: Int = 1, @Query("man") man: String = "yes", @Query("client") client: String = "pc", @Query("hash") hash: String): Response<KuGouSearchLyricsResponse>
    @GET("https://lyrics.kugou.com/download") suspend fun downloadLyrics(@Query("fmt") fmt: String = "lrc", @Query("charset") charset: String = "utf8", @Query("client") client: String = "pc", @Query("ver") ver: Int = 1, @Query("id") id: Long, @Query("accesskey") accessKey: String): Response<KuGouDownloadResponse>
}
data class KuGouSearchSongResponse(val data: KuGouSongData? = null)
data class KuGouSongData(val info: List<KuGouSongInfo> = emptyList())
data class KuGouSongInfo(val hash: String = "", @SerializedName("duration") val duration: Int = 0, val songname: String? = null)
data class KuGouSearchLyricsResponse(val candidates: List<KuGouCandidate> = emptyList())
data class KuGouCandidate(val id: Long = 0L, @SerializedName("accesskey") val accessKey: String = "", val duration: Int = 0)
data class KuGouDownloadResponse(val content: String = "")
