/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

 










interface PaxsenixApi {
    @GET("netease/search") suspend fun searchNetease(@Query("q") query: String): Response<NeteaseSearchResponse>
    @GET("netease/lyrics") suspend fun getNeteaseLyrics(@Query("id") id: Long, @Query("word") word: String = "true"): Response<JsonObject>

    @GET("musixmatch/lyrics") suspend fun getMusixmatchLyrics(@Query("q") query: String, @Query("t") title: String, @Query("a") artist: String, @Query("d") duration: String, @Query("type") type: String = "word"): Response<String>
    @GET("musixmatch/lyrics") suspend fun getMusixmatchLyricsDefault(@Query("q") query: String, @Query("t") title: String, @Query("a") artist: String, @Query("d") duration: String): Response<String>

    @GET("spotify/search") suspend fun searchSpotify(@Query("q") query: String): Response<List<PaxsenixSearchItem>>
    @GET("spotify/lyrics") suspend fun getSpotifyLyrics(@Query("id") id: String): Response<String>

    @GET("youtube/search") suspend fun searchYouTube(@Query("q") query: String): Response<List<PaxsenixSearchItem>>
    @GET("youtube/lyrics") suspend fun getYouTubeLyrics(@Query("id") id: String): Response<String>

    @GET("apple/search") suspend fun searchAppleMusic(@Query("q") query: String): Response<List<PaxsenixSearchItem>>
    @GET("apple/lyrics") suspend fun getAppleMusicLyrics(@Query("id") id: String, @Query("type") type: String = "word"): Response<String>

    companion object { const val BASE_URL = "https://lyrics.paxsenix.org/" }
}

data class NeteaseSearchResponse(val result: NeteaseResult? = null) { data class NeteaseResult(val songs: List<NeteaseSong>? = null); data class NeteaseSong(val id: Long = 0L, val name: String = "", val duration: Long = 0L) }
data class PaxsenixSearchItem(val realId: String = "", val name: String? = null, val title: String? = null, val durationMs: Long = 0L)
