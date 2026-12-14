/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface SpotifyApi {
    @GET("v1/me")
    suspend fun getCurrentUser(): SpotifyUser

    @GET("v1/me/playlists")
    suspend fun getCurrentUserPlaylists(
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): SpotifyPaging<SpotifyPlaylist>

    @FormUrlEncoded
    @POST("api/token")
    suspend fun exchangeCode(
        @Field("grant_type") grantType: String = "authorization_code",
        @Field("code") code: String,
        @Field("redirect_uri") redirectUri: String,
        @Field("client_id") clientId: String,
        @Field("code_verifier") codeVerifier: String,
    ): SpotifyTokenResponse

    @FormUrlEncoded
    @POST("api/token")
    suspend fun refreshToken(
        @Field("grant_type") grantType: String = "refresh_token",
        @Field("refresh_token") refreshToken: String,
        @Field("client_id") clientId: String,
    ): SpotifyTokenResponse
}

data class SpotifyTokenResponse(
    val access_token: String,
    val token_type: String,
    val expires_in: Long,
    val refresh_token: String? = null,
    val scope: String? = null,
)

data class SpotifyUser(
    val id: String,
    val display_name: String? = null,
    val email: String? = null,
    val images: List<SpotifyImage> = emptyList(),
)

data class SpotifyPaging<T>(
    val href: String? = null,
    val items: List<T> = emptyList(),
    val limit: Int = 50,
    val next: String? = null,
    val offset: Int = 0,
    val total: Int = 0,
)

data class SpotifyPlaylist(
    val id: String,
    val name: String,
    val images: List<SpotifyImage> = emptyList(),
    val tracks: SpotifyPlaylistTracks? = null,
)

data class SpotifyPlaylistTracks(
    val href: String? = null,
    val total: Int = 0,
)

data class SpotifyImage(
    val url: String,
    val height: Int? = null,
    val width: Int? = null,
)
