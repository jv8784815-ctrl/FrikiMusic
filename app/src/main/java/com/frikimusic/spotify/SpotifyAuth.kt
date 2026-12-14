/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.spotify

import com.frikimusic.spotify.models.SpotifyInternalToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URI
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object SpotifyAuth {
    private const val TOKEN_ENDPOINT = "https://open.spotify.com/api/token"
    private const val CLOCK_ENDPOINT = "https://open.spotify.com/api/server-time"
    private const val CONFIG_ENDPOINT = "https://gist.githubusercontent.com/sonic-liberation/22ed9c6ba463899e933427f7de1f0eef/raw/nuances.json"
    private const val CONFIG_CACHE_NANOS = 300_000_000_000L
    private const val HTTP_TIMEOUT_MS = 15_000
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    const val LOGIN_URL = "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

    private val decoder = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }
    private val configurationLock = Mutex()
    private var configurationCache: CachedConfiguration? = null

    @Serializable
    private data class ConfigurationEntry(val s: String, val v: Int)

    @Serializable
    private data class ClockReply(val serverTime: Long)

    private data class CachedConfiguration(val entry: ConfigurationEntry, val fetchedAt: Long)

    suspend fun fetchAccessToken(spDc: String, spKey: String = ""): Result<SpotifyInternalToken> = try {
        val configuration = loadConfiguration()
        val serverSeconds = loadServerClock()
        val otp = createTimeCode(configuration.s, serverSeconds)
        val requestUrl = buildString {
            append(TOKEN_ENDPOINT)
            append("?reason=transport&productType=web-player")
            append("&totp=").append(otp)
            append("&totpServer=").append(otp)
            append("&totpVer=").append(configuration.v)
        }
        val cookie = buildString {
            append("sp_dc=").append(spDc)
            if (spKey.isNotEmpty()) append("; sp_key=").append(spKey)
        }
        val response = withContext(Dispatchers.IO) {
            requestText(requestUrl, mapOf("Cookie" to cookie))
        }
        val token = decoder.decodeFromString<SpotifyInternalToken>(response)
        if (token.isAnonymous || token.accessToken.isBlank()) {
            throw Spotify.SpotifyException(401, "Received anonymous token — sp_dc cookie is invalid or expired")
        }
        Result.success(token)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Throwable) {
        Result.failure(failure)
    }

    private suspend fun loadConfiguration(): ConfigurationEntry = withContext(Dispatchers.IO) {
        configurationLock.withLock {
            val now = System.nanoTime()
            val previous = configurationCache
            if (previous != null && now - previous.fetchedAt < CONFIG_CACHE_NANOS) {
                return@withLock previous.entry
            }

            try {
                val entries = decoder.decodeFromString<List<ConfigurationEntry>>(requestText(CONFIG_ENDPOINT))
                val current = entries.asSequence()
                    .filter { candidate -> candidate.v > 0 && candidate.s.isBase32Secret() }
                    .maxByOrNull(ConfigurationEntry::v)
                    ?: error("No valid Spotify TOTP configuration was returned")
                configurationCache = CachedConfiguration(current, now)
                current
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                previous?.entry ?: throw Spotify.SpotifyException(
                    statusCode = 503,
                    message = "Spotify authentication is temporarily unavailable. Please try again.",
                    cause = failure,
                )
            }
        }
    }

    private fun String.isBase32Secret(): Boolean =
        isNotBlank() && all { symbol -> symbol == '=' || symbol.uppercaseChar() in BASE32_ALPHABET }

    private suspend fun loadServerClock(): Long = withContext(Dispatchers.IO) {
        try {
            decoder.decodeFromString<ClockReply>(requestText(CLOCK_ENDPOINT)).serverTime
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            throw Spotify.SpotifyException(
                statusCode = 503,
                message = "Spotify authentication is temporarily unavailable. Please try again.",
                cause = failure,
            )
        }
    }

    private fun createTimeCode(secret: String, serverSeconds: Long): String {
        val counter = serverSeconds / 30L
        val counterBytes = ByteArray(Long.SIZE_BYTES) { index ->
            (counter ushr ((Long.SIZE_BYTES - index - 1) * Byte.SIZE_BITS)).toByte()
        }
        val digest = Mac.getInstance("HmacSHA1").run {
            init(SecretKeySpec(decodeBase32(secret), "HmacSHA1"))
            doFinal(counterBytes)
        }
        val offset = digest.last().toInt() and 0x0f
        val number =
            ((digest[offset].toInt() and 0x7f) shl 24) or
                ((digest[offset + 1].toInt() and 0xff) shl 16) or
                ((digest[offset + 2].toInt() and 0xff) shl 8) or
                (digest[offset + 3].toInt() and 0xff)
        return (number % OTP_RANGE).toString().padStart(OTP_DIGITS, '0')
    }

    private fun decodeBase32(value: String): ByteArray {
        val result = ArrayList<Byte>((value.length * 5) / Byte.SIZE_BITS)
        var pendingBits = 0
        var bitCount = 0
        value.uppercase().forEach { symbol ->
            if (symbol == '=') return@forEach
            val digit = BASE32_ALPHABET.indexOf(symbol)
            if (digit < 0) return@forEach
            pendingBits = (pendingBits shl 5) or digit
            bitCount += 5
            if (bitCount >= Byte.SIZE_BITS) {
                bitCount -= Byte.SIZE_BITS
                result += ((pendingBits ushr bitCount) and 0xff).toByte()
            }
        }
        return result.toByteArray()
    }

    private fun requestText(address: String, headers: Map<String, String> = emptyMap()): String {
        val connection = URI.create(address).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.connectTimeout = HTTP_TIMEOUT_MS
            connection.readTimeout = HTTP_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json, text/plain, */*")
            connection.setRequestProperty("Accept-Language", "en")
            headers.forEach(connection::setRequestProperty)

            val status = connection.responseCode
            if (status !in 200..299) {
                connection.errorStream?.close()
                throw Spotify.SpotifyException(status, "Request failed with HTTP $status")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val OTP_RANGE = 1_000_000
    private const val OTP_DIGITS = 6
}
