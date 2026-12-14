/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.spotify

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay

internal class SpotifyRestGateway(
    private val http: HttpClient,
    private val accessToken: () -> String?,
    private val record: (level: String, message: String) -> Unit,
) {
    suspend fun request(
        endpoint: String,
        failFastOn429: Boolean,
        configure: HttpRequestBuilder.() -> Unit,
    ): HttpResponse {
        val token = accessToken() ?: throw Spotify.SpotifyException(401, "Not authenticated").also {
            record("E", "REST request $endpoint has no access token")
        }
        val attemptLimit = if (failFastOn429) 1 else 3
        for (attempt in 0 until attemptLimit) {
            record("D", "REST GET $endpoint, attempt ${attempt + 1} of $attemptLimit")
            val response = http.get(endpoint) {
                header("Authorization", "Bearer $token")
                configure()
            }
            record("D", "REST GET $endpoint returned ${response.status.value}")

            when (response.status) {
                HttpStatusCode.Unauthorized -> throw Spotify.SpotifyException(401, "Token expired or invalid")
                HttpStatusCode.TooManyRequests -> {
                    val waitSeconds = response.headers["Retry-After"]?.toLongOrNull() ?: 2L * (attempt + 1)
                    if (failFastOn429 || waitSeconds > MAX_RETRY_WAIT_SECONDS || attempt == attemptLimit - 1) {
                        record("W", "REST $endpoint was rate limited; retryAfter=${waitSeconds}s")
                        throw Spotify.SpotifyException(429, "Rate limited", retryAfterSec = waitSeconds)
                    }
                    record("W", "REST $endpoint waiting ${waitSeconds}s before retry")
                    delay(waitSeconds * 1_000)
                    continue
                }
            }

            if (response.status.value !in 200..299) {
                val details = response.bodyAsText()
                record("E", "REST $endpoint failed (${response.status.value}): ${details.take(200)}")
                throw Spotify.SpotifyException(
                    response.status.value,
                    "Spotify API error ${response.status.value}: $details",
                )
            }
            return response
        }
        throw Spotify.SpotifyException(429, "Rate limited after $attemptLimit attempts")
    }

    private companion object {
        const val MAX_RETRY_WAIT_SECONDS = 3L
    }
}
