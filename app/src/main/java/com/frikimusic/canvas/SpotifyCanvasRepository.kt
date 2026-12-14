/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.spotify.models.SpotifyInternalToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpotifyCanvasRepository @Inject constructor(
    private val spotify: SpotifyRepository,
) {
    val connected: Flow<Boolean> = spotify.authenticated
        .map { authenticated -> authenticated || spotify.hasCookieSession() }
        .distinctUntilChanged()

    private val sessionLock = Mutex()

    @Volatile
    private var sessionToken: SpotifyInternalToken? = null

    suspend fun getBySongArtist(song: String, artist: String): CanvasArtwork? {
        if (!spotify.hasCookieSession()) return null
        return withSpotifySession { token ->
            SpotifyCanvasProvider.getBySongArtist(song, artist, token.accessToken, token.clientId)
        }
    }

    suspend fun isHealthy(): Boolean = withSpotifySession { token ->
        SpotifyCanvasProvider.isHealthy(token.accessToken, token.clientId)
    }

    private suspend fun <T> withSpotifySession(action: suspend (SpotifyInternalToken) -> T): T =
        sessionLock.withLock {
            var token = findReusableToken()
            repeat(MAX_SESSION_ATTEMPTS) { attempt ->
                CanvasNetworkAccess.check(CanvasSource.SPOTIFY)
                if (token == null) token = spotify.internalToken().getOrThrow().also { sessionToken = it }
                try {
                    return@withLock action(checkNotNull(token))
                } catch (failure: SpotifyCanvasProvider.RequestException) {
                    if (failure.statusCode != HTTP_UNAUTHORIZED || attempt == MAX_SESSION_ATTEMPTS - 1) {
                        throw failure
                    }
                    sessionToken = null
                    token = null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                }
            }
            throw IOException("Spotify session could not be established")
        }

    private fun findReusableToken(): SpotifyInternalToken? =
        sessionToken?.takeIf { active ->
            active.accessTokenExpirationTimestampMs > System.currentTimeMillis() + TOKEN_EXPIRY_MARGIN_MS
        }

    private companion object {
        const val MAX_SESSION_ATTEMPTS = 2
        const val HTTP_UNAUTHORIZED = 401
        const val TOKEN_EXPIRY_MARGIN_MS = 30_000L
    }
}
