/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.util.Base64

internal object SpotifyTokenPage {
    private val json = Json { ignoreUnknownKeys = true }
    private val configTag = Regex("<script[^>]*id=\"appServerConfig\"[^>]*>([^<]+)</script>")

    data class Grant(val token: String, val lifetimeSeconds: Long)

    data class ClientConfiguration(val clientVersion: String)

    fun decode(page: String): ClientConfiguration {
        val encoded = configTag.find(page)?.groupValues?.get(1)
            ?: throw IOException("Spotify client configuration is missing")
        val decoded = runCatching { Base64.getDecoder().decode(encoded).toString(Charsets.UTF_8) }
            .getOrElse { throw IOException("Spotify client configuration is not valid Base64", it) }
        val config = json.parseToJsonElement(decoded) as? JsonObject
            ?: throw IOException("Spotify client configuration is invalid")
        val version = config.string("clientVersion")?.takeIf(String::isNotBlank)
            ?: throw IOException("Spotify client version is missing")
        return ClientConfiguration(version)
    }

    fun request(clientId: String, version: String, deviceId: String): ByteArray {
        val body = buildJsonObject {
            putJsonObject("client_data") {
                put("client_version", version)
                put("client_id", clientId)
                putJsonObject("js_sdk_data") {
                    put("device_brand", "unknown")
                    put("device_model", "unknown")
                    put("os", "android")
                    put("os_version", "14")
                    put("device_id", deviceId)
                    put("device_type", "smartphone")
                }
            }
        }
        return body.toString().toByteArray(Charsets.UTF_8)
    }

    fun grant(raw: String): Grant {
        val root = json.parseToJsonElement(raw) as? JsonObject
        val details = root?.objectAt("granted_token")
            ?: throw IOException("Spotify client token was not granted")
        val token = details.string("token")?.takeIf(String::isNotBlank)
            ?: throw IOException("Spotify client token was not granted")
        val lifetime = (details["expires_after_seconds"] as? JsonPrimitive)?.longOrNull
            ?.coerceIn(0L, 86_400L) ?: 0L
        return Grant(token, lifetime)
    }

    private fun JsonObject.objectAt(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
