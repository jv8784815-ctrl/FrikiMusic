/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.spotify

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal class SpotifyGraphQlEngine(
    private val http: HttpClient,
    private val token: () -> String?,
    private val record: (level: String, message: String) -> Unit,
    private val refreshHashes: (operationName: String) -> Unit,
    private val decoder: Json,
) {
    suspend fun query(operationName: String, variables: JsonObject = buildJsonObject {}): JsonObject {
        val bearer = token() ?: throw Spotify.SpotifyException(401, "Not authenticated").also {
            record("E", "GraphQL $operationName has no access token")
        }
        val preferredHash = SpotifyHashProvider.getHash(operationName)
        val fallbackHash = SpotifyHashProvider.getPreviousHash(operationName)?.takeUnless { it == preferredHash }
        val hashes = listOfNotNull(preferredHash, fallbackHash)

        hashes.forEachIndexed { index, hash ->
            val reply = sendWithBackoff(operationName, bearer, requestBody(operationName, hash, variables))
            if (!reply.needsHashRefresh) return checkNotNull(reply.payload)
            if (index < hashes.lastIndex) {
                record("W", "GraphQL $operationName rejected the current hash; trying its fallback")
                return@forEachIndexed
            }
            record("E", "GraphQL $operationName rejected every saved hash")
            refreshHashes(operationName)
            throw Spotify.SpotifyException(412, "Persisted query hash expired for $operationName")
        }
        throw Spotify.SpotifyException(412, "No stored hash is available for $operationName")
    }

    private fun requestBody(operationName: String, hash: String, variables: JsonObject): JsonObject =
        buildJsonObject {
            put("variables", variables)
            put("operationName", operationName)
            putJsonObject("extensions") {
                putJsonObject("persistedQuery") {
                    put("version", 1)
                    put("sha256Hash", hash)
                }
            }
        }

    private suspend fun sendWithBackoff(
        operationName: String,
        bearer: String,
        body: JsonObject,
    ): Reply {
        val attempts = 3
        for (attempt in 0 until attempts) {
            record("D", "GraphQL request $operationName, attempt ${attempt + 1} of $attempts")
            val response = http.post(ENDPOINT) {
                header("Authorization", "Bearer $bearer")
                setBody(
                    TextContent(
                        body.toString(),
                        ContentType.Application.Json.withParameter("charset", "UTF-8"),
                    ),
                )
            }
            record("D", "GraphQL $operationName returned ${response.status.value}")

            when (response.status) {
                HttpStatusCode.Unauthorized -> throw Spotify.SpotifyException(401, "Token expired or invalid")
                HttpStatusCode.TooManyRequests -> {
                    val seconds = response.headers["Retry-After"]?.toLongOrNull() ?: 2L * (attempt + 1)
                    if (attempt == attempts - 1) {
                        throw Spotify.SpotifyException(429, "Rate limited", retryAfterSec = seconds)
                    }
                    record("W", "GraphQL $operationName rate limited; waiting ${seconds}s")
                    delay(seconds * 1_000)
                    continue
                }
                HttpStatusCode.PreconditionFailed -> return Reply(null, true)
            }

            if (response.status.value !in 200..299) {
                val text = response.bodyAsText()
                record("E", "GraphQL $operationName failed (${response.status.value}): ${text.take(200)}")
                throw Spotify.SpotifyException(response.status.value, "GraphQL error ${response.status.value}: $text")
            }

            val parsed = decoder.parseToJsonElement(response.bodyAsText()).jsonObject
            val errors = parsed.array("errors")
            if (!errors.isNullOrEmpty()) {
                val details = errors.firstOrNull()?.let { element ->
                    runCatching { element.jsonObject.string("message") }.getOrNull()
                }.orEmpty().ifBlank { "Unknown GraphQL error" }
                if (details.contains("PersistedQueryNotFound", ignoreCase = true)) return Reply(null, true)
                record("E", "GraphQL $operationName reported: $details")
                throw Spotify.SpotifyException(400, "GraphQL: $details")
            }
            return Reply(parsed, false)
        }
        throw Spotify.SpotifyException(429, "Rate limited after $attempts attempts")
    }

    private data class Reply(val payload: JsonObject?, val needsHashRefresh: Boolean)

    private fun JsonObject.array(key: String): JsonArray? =
        runCatching { this[key]?.let { it as? JsonArray } }.getOrNull()

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()

    private companion object {
        const val ENDPOINT = "https://api-partner.spotify.com/pathfinder/v2/query"
    }
}
