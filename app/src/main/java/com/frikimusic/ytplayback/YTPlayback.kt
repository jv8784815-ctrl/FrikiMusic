/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback

import android.net.Uri
import android.util.Log
import com.frikimusic.data.repository.AudioQuality
import com.frikimusic.ytengine.innertube.NewPipeExtractor
import com.frikimusic.ytengine.innertube.YouTube
import com.frikimusic.ytengine.innertube.models.YouTubeClient
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_43_32
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_65_10
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.IOS
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.IPADOS
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.TVHTML5
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.VISIONOS
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.WEB_CREATOR
import com.frikimusic.ytengine.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.frikimusic.ytengine.innertube.models.response.PlayerResponse
import com.frikimusic.ytplayback.potoken.PoTokenGenerator
import com.frikimusic.ytplayback.potoken.PoTokenResult
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

object YTPlayback {
    private const val TAG = "Frikimusic"
    private const val LOG_TAG = "YTPlayback"

    private val MAIN_CLIENT: YouTubeClient = WEB_REMIX

    private val STREAM_FALLBACK_CLIENTS: List<YouTubeClient> = listOf(
        VISIONOS,
        ANDROID_VR_1_65_10,
        TVHTML5,
        ANDROID_VR_1_43_32,
        IPADOS,
        IOS,
        WEB_CREATOR,
    )

    private const val VALIDATION_CHUNK_LENGTH = 512 * 1024L

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxy(YouTube.proxy)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val poTokenGenerator = PoTokenGenerator()

    fun initialize() {
        poTokenGenerator.initialize()
    }

     
    fun releaseMemory() {
        poTokenGenerator.release()
    }

    data class Resolved(
        val streamUrl: String,
        val bitrate: Int,
        val mimeType: String,
        val client: String,
        val validated: Boolean,
    )

    suspend fun resolveAudioStream(
        videoId: String,
        quality: AudioQuality,
    ): Resolved? = withContext(Dispatchers.IO) {
        val fx = PlaybackDiagnostics.nextId("res")
        YtEngineSession.ensureVisitorData()

        val isLoggedIn = YouTube.cookie != null
        val sessionId = if (isLoggedIn) YouTube.dataSyncId else YouTube.visitorData
        PlaybackDiagnostics.i(
            fx,
            "resolve.begin",
            PlaybackDiagnostics.kv(
                "videoId" to videoId,
                "quality" to quality,
                "loggedIn" to isLoggedIn,
                "sessionId" to PlaybackDiagnostics.redact(sessionId),
            ),
        )

        val signatureTimestamp = NewPipeExtractor.getSignatureTimestamp(videoId).getOrNull()

        var poToken: PoTokenResult? = null
        if (MAIN_CLIENT.useWebPoTokens && !sessionId.isNullOrBlank()) {
            poToken = PlaybackDiagnostics.trapSuspend(fx, "potoken.get") {
                poTokenGenerator.getWebClientPoToken(videoId, sessionId)
            }
            PlaybackDiagnostics.i(fx, "potoken.result", PlaybackDiagnostics.kv("obtained" to (poToken != null)))
        }

        val mainPoToken = if (MAIN_CLIENT.useWebPoTokens) poToken?.playerRequestPoToken else null
        val mainResponse = PlaybackDiagnostics.trap(fx, "client.request.${MAIN_CLIENT.clientName}") {
            YouTube.player(videoId, null, MAIN_CLIENT, signatureTimestamp, mainPoToken).getOrNull()
        }
        PlaybackDiagnostics.i(fx, "client.response", describeResponse(MAIN_CLIENT, mainResponse))

        if (mainResponse?.playabilityStatus?.status == "OK") {
            resolveFromResponse(fx, MAIN_CLIENT, mainResponse, videoId, quality, poToken, isLast = false)
                ?.let { return@withContext it }
        }

        for ((index, client) in STREAM_FALLBACK_CLIENTS.withIndex()) {
            if (client.loginRequired && !isLoggedIn) {
                PlaybackDiagnostics.w(fx, "client.skip", PlaybackDiagnostics.kv("client" to client.clientName, "reason" to "loginRequired"))
                continue
            }

            val clientPoToken = if (client.useWebPoTokens) poToken?.playerRequestPoToken else null
            val response = PlaybackDiagnostics.trap(fx, "client.request.${client.clientName}") {
                YouTube.player(videoId, null, client, signatureTimestamp, clientPoToken).getOrNull()
            }
            PlaybackDiagnostics.i(fx, "client.response", describeResponse(client, response))

            if (response?.playabilityStatus?.status != "OK") {
                PlaybackDiagnostics.w(
                    fx,
                    "client.notOk",
                    PlaybackDiagnostics.kv("client" to client.clientName, "status" to response?.playabilityStatus?.status),
                )
                continue
            }

            val isLast = index == STREAM_FALLBACK_CLIENTS.size - 1
            resolveFromResponse(fx, client, response, videoId, quality, poToken, isLast)
                ?.let { return@withContext it }
        }

        PlaybackDiagnostics.e(fx, "resolve.exhausted", PlaybackDiagnostics.kv("videoId" to videoId))
        null
    }

    private fun resolveFromResponse(
        fx: String,
        client: YouTubeClient,
        response: PlayerResponse,
        videoId: String,
        quality: AudioQuality,
        poToken: PoTokenResult?,
        isLast: Boolean,
    ): Resolved? {
        val audioFormats = response.streamingData?.adaptiveFormats
            ?.filter { it.isAudio && it.isOriginal }
            .orEmpty()

        if (audioFormats.isEmpty()) return null

        Log.d(
            TAG,
            "InnerTube (${client.clientName}): ${audioFormats.size} formatos de audio disponibles: " +
                audioFormats.joinToString { format ->
                    "${codecLabel(format.mimeType)}@${format.bitrate}bps(avg=${format.averageBitrate})"
                }
        )

        val chosen = pickFormat(audioFormats, quality) ?: return null
        var url = resolveUrl(chosen, videoId) ?: return null

        val isPrivatelyOwned = response.videoDetails?.musicVideoType == "MUSIC_VIDEO_TYPE_PRIVATELY_OWNED_TRACK"

        if (client.useWebPoTokens && poToken?.streamingDataPoToken != null) {
            val separator = if ("?" in url) "&" else "?"
            url = "$url${separator}pot=${Uri.encode(poToken.streamingDataPoToken)}"
        }

        Log.d(
            TAG,
            "InnerTube (${client.clientName}) stream elegido: true, bitrate=${chosen.bitrate}, mime=${chosen.mimeType}"
        )

        val shouldValidate = !isLast && !isPrivatelyOwned
        val validated = if (shouldValidate) {
            validateStatus(fx, url, chosen.contentLength, client.clientName)
        } else {
            true
        }

        if (!validated) {
            PlaybackDiagnostics.w(fx, "client.rejected", PlaybackDiagnostics.kv("client" to client.clientName))
            return null
        }

        PlaybackDiagnostics.i(
            fx,
            "client.accepted",
            PlaybackDiagnostics.kv("client" to client.clientName, "validated" to shouldValidate, "itag" to chosen.itag),
        )

        return Resolved(
            streamUrl = url,
            bitrate = chosen.bitrate,
            mimeType = chosen.mimeType,
            client = client.clientName,
            validated = shouldValidate,
        )
    }

    private fun validateStatus(fx: String, url: String, contentLength: Long?, clientName: String): Boolean {
        return try {
            val range = if (contentLength != null && contentLength > 0) {
                "bytes=${contentLength - 1}-${contentLength - 1}"
            } else {
                "bytes=0-${VALIDATION_CHUNK_LENGTH - 1}"
            }
            val requestBuilder = okhttp3.Request.Builder().head().url(url).addHeader("Range", range)
            YouTube.cookie?.let { requestBuilder.addHeader("Cookie", it) }
            val response = httpClient.newCall(requestBuilder.build()).execute()
            val code = response.code
            response.close()
            val accepted = response.isSuccessful || code == 405
            PlaybackDiagnostics.d(fx, "validate", PlaybackDiagnostics.kv("client" to clientName, "code" to code, "accepted" to accepted))
            accepted
        } catch (t: java.io.IOException) {
            PlaybackDiagnostics.w(fx, "validate.ioFailure", PlaybackDiagnostics.kv("client" to clientName))
            true
        } catch (t: Throwable) {
            PlaybackDiagnostics.fail(fx, "validate.exception", t, PlaybackDiagnostics.kv("client" to clientName))
            false
        }
    }

    private fun describeResponse(client: YouTubeClient, response: PlayerResponse?): String {
        if (response == null) return PlaybackDiagnostics.kv("client" to client.clientName, "response" to "NULL")
        val adaptive = response.streamingData?.adaptiveFormats.orEmpty()
        return PlaybackDiagnostics.kv(
            "client" to client.clientName,
            "status" to response.playabilityStatus.status,
            "reason" to response.playabilityStatus.reason,
            "audioFormats" to adaptive.count { it.isAudio },
        )
    }

    private fun codecLabel(mimeType: String): String =
        Regex("codecs=\"([^\"]+)\"").find(mimeType)?.groupValues?.get(1) ?: mimeType

    private fun pickFormat(
        formats: List<PlayerResponse.StreamingData.Format>,
        quality: AudioQuality,
    ): PlayerResponse.StreamingData.Format? {
        if (formats.isEmpty()) return null

        fun codecRank(format: PlayerResponse.StreamingData.Format): Int {
            val mime = format.mimeType
            return when {
                mime.contains("opus", ignoreCase = true) -> 3
                mime.contains("mp4a", ignoreCase = true) -> 2
                else -> 1
            }
        }

        val sortedByBitrateAsc = formats.sortedWith(
            compareBy<PlayerResponse.StreamingData.Format> { it.bitrate }.thenBy(::codecRank)
        )
        return when (quality) {
            AudioQuality.AUTOMATIC, AudioQuality.MAXIMUM -> sortedByBitrateAsc.last()
            AudioQuality.LOW -> sortedByBitrateAsc.first()
            AudioQuality.MEDIUM -> sortedByBitrateAsc[indexForFraction(sortedByBitrateAsc.size, 0.4)]
            AudioQuality.HIGH -> sortedByBitrateAsc[indexForFraction(sortedByBitrateAsc.size, 0.75)]
        }
    }

    private fun indexForFraction(size: Int, fraction: Double): Int =
        (size * fraction).toInt().coerceIn(0, size - 1)

    private fun resolveUrl(format: PlayerResponse.StreamingData.Format, videoId: String): String? {
        format.url?.let { return it }
        if (!format.signatureCipher.isNullOrEmpty() || !format.cipher.isNullOrEmpty()) {
            NewPipeExtractor.getStreamUrl(format, videoId)?.let { return it }
        }
        val streamUrls = YouTube.getNewPipeStreamUrls(videoId)
        return streamUrls.find { it.first == format.itag }?.second
    }
}
