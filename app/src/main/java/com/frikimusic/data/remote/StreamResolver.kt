/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import android.util.Log
import com.frikimusic.data.model.*
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamResolver @Inject constructor(
    private val api: InnerTubeApi,
    private val pipedApi: PipedApi
) {
    companion object {
        const val TAG = "Frikimusic"
    }

    private var visitorData: String = "CgtsZG1ySnZiQWtSbyiMjuGSBg%3D%3D"

    suspend fun resolveStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        Log.d(TAG, "=== RESOLVIENDO STREAM ===")
        Log.d(TAG, "VideoId: $videoId")

        Log.d(TAG, "Intentando cliente: ANDROID_MUSIC")
        val androidMusicResponse = tryPlayer(videoId, YouTubeClient.ANDROID_MUSIC)
        if (androidMusicResponse != null && isOk(androidMusicResponse)) {
            val url = extractBestAudioUrl(androidMusicResponse)
            if (url != null) {
                Log.d(TAG, "Stream obtenido via ANDROID_MUSIC")
                return@withContext url
            }
        }

        Log.d(TAG, "Intentando cliente: TVHTML5")
        val tvhtml5Response = tryPlayerTvhtml5(videoId)
        if (tvhtml5Response != null && isOk(tvhtml5Response)) {
            val url = extractBestAudioUrl(tvhtml5Response)
            if (url != null && !url.contains("signatureCipher")) {
                Log.d(TAG, "Stream obtenido via TVHTML5 (URL limpia)")
                return@withContext url
            }

            Log.d(TAG, "TVHTML5 tiene cipher, intentando Piped fallback")
            val pipedUrl = tryPipedFallback(videoId, tvhtml5Response)
            if (pipedUrl != null) {
                Log.d(TAG, "Stream obtenido via Piped fallback")
                return@withContext pipedUrl
            }
        }

        Log.d(TAG, "Intentando cliente: WEB_REMIX")
        val webRemixResponse = tryPlayer(videoId, YouTubeClient.WEB_REMIX)
        if (webRemixResponse != null && isOk(webRemixResponse)) {
            val url = extractBestAudioUrl(webRemixResponse)
            if (url != null) {
                Log.d(TAG, "Stream obtenido via WEB_REMIX")
                return@withContext url
            }
        }

        Log.d(TAG, "Intentando cliente: IOS")
        val iosResponse = tryPlayer(videoId, YouTubeClient.IOS)
        if (iosResponse != null && isOk(iosResponse)) {
            val url = extractBestAudioUrl(iosResponse)
            if (url != null) {
                Log.d(TAG, "Stream obtenido via IOS")
                return@withContext url
            }
        }

        Log.e(TAG, "Todos los clientes fallaron para $videoId")
        null
    }

    private fun isOk(response: InnerTubePlayerResponse): Boolean {
        return response.playabilityStatus?.get("status")?.asString == "OK"
    }

    private suspend fun tryPlayer(videoId: String, client: YouTubeClient): InnerTubePlayerResponse? {
        return try {
            val baseContext = client.toContext(YouTubeLocale(), visitorData)

            val request = PlayerRequest(
                context = if (client.clientName == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                    baseContext.copy(
                        thirdParty = ClientContext.ThirdParty(
                            embedUrl = "https://www.youtube.com/watch?v=$videoId"
                        )
                    )
                } else baseContext,
                videoId = videoId
            )

            api.getPlayer(key = client.apiKey, request = request)
        } catch (e: Exception) {
            Log.e(TAG, "Error con cliente ${client.clientName}", e)
            null
        }
    }

    private suspend fun tryPlayerTvhtml5(videoId: String): InnerTubePlayerResponse? {
        return try {
            val client = YouTubeClient.TVHTML5
            val request = PlayerRequest(
                context = client.toContext(YouTubeLocale(), visitorData).copy(
                    thirdParty = ClientContext.ThirdParty(
                        embedUrl = "https://www.youtube.com/watch?v=$videoId"
                    )
                ),
                videoId = videoId
            )
            api.getPlayer(key = client.apiKey, request = request)
        } catch (e: Exception) {
            Log.e(TAG, "Error con TVHTML5", e)
            null
        }
    }

    private suspend fun tryPipedFallback(videoId: String, tvhtml5Response: InnerTubePlayerResponse): String? {
        return try {
            val pipedResponse = pipedApi.getStreams(videoId)
            val tvhtml5Streams = tvhtml5Response.streamingData ?: return null

            val adaptiveFormats = tvhtml5Streams.getAsJsonArray("adaptiveFormats")
            var bestUrl: String? = null
            var bestBitrate = 0L

            adaptiveFormats?.forEach { format ->
                val obj = format.asJsonObject
                val mimeType = obj.get("mimeType")?.asString ?: ""
                val bitrate = obj.get("bitrate")?.asLong ?: 0

                if (mimeType.startsWith("audio")) {
                    val pipedStream = pipedResponse.audioStreams.find { it.bitrate.toLong() == bitrate }
                    if (pipedStream != null && pipedStream.url.isNotBlank()) {
                        if (bitrate > bestBitrate) {
                            bestUrl = pipedStream.url
                            bestBitrate = bitrate
                        }
                    }
                }
            }

            bestUrl
        } catch (e: Exception) {
            Log.e(TAG, "Error en Piped fallback", e)
            null
        }
    }

    private fun extractBestAudioUrl(response: InnerTubePlayerResponse): String? {
        val streamingData = response.streamingData ?: return null
        return try {
            var bestUrl: String? = null
            var bestBitrate = 0L

            val adaptiveFormats = streamingData.getAsJsonArray("adaptiveFormats")
            adaptiveFormats?.forEach { format ->
                val obj = format.asJsonObject
                val mimeType = obj.get("mimeType")?.asString ?: ""
                val url = obj.get("url")?.asString
                val bitrate = obj.get("bitrate")?.asLong ?: 0

                if (mimeType.startsWith("audio") && url != null && bitrate > bestBitrate) {
                    bestUrl = url
                    bestBitrate = bitrate
                }
            }

            if (bestUrl == null) {
                val formats = streamingData.getAsJsonArray("formats")
                formats?.forEach { format ->
                    val obj = format.asJsonObject
                    val url = obj.get("url")?.asString
                    if (url != null) {
                        bestUrl = url
                    }
                }
            }

            bestUrl
        } catch (e: Exception) {
            Log.e(TAG, "Error extrayendo URL", e)
            null
        }
    }
}
