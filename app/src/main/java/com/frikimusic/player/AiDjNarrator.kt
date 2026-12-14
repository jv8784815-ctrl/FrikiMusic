/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Base64
import android.util.Log
import com.frikimusic.data.repository.GeminiApiSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AiVoiceOption(val name: String, val label: String, val description: String)

@Singleton
class AiDjNarrator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: GeminiApiSettingsRepository,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val readyDeferred = CompletableDeferred<Boolean>()

    private val engine: TextToSpeech = TextToSpeech(context) { status ->
        if (status == TextToSpeech.SUCCESS) {
            engine.language = Locale("es", "US")
            pickFallbackVoice()?.let { runCatching { engine.voice = it } }
            engine.setPitch(0.94f)
            engine.setSpeechRate(1.04f)
        }
        readyDeferred.complete(status == TextToSpeech.SUCCESS)
    }

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var workingModel: String? = null

    suspend fun speak(text: String, voiceOverride: String? = null) {
        if (text.isBlank()) return
        val apiKey = settings.apiKey.value
        if (!apiKey.isNullOrBlank()) {
            val voice = voiceOverride ?: settings.voiceName.value
            val audio = withTimeoutOrNull(GEMINI_TTS_TIMEOUT_MS) {
                try {
                    requestGeminiSpeech(text, voice, apiKey)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Log.w(TAG, "Gemini TTS falló", error)
                    null
                }
            }
            if (audio != null) {
                playPcm(audio.first, audio.second)
                return
            }
        }
        speakWithDeviceVoice(text)
    }

    fun stop() {
        runCatching { activeTrack?.stop() }
        engine.stop()
    }

    private suspend fun requestGeminiSpeech(text: String, voice: String, apiKey: String): Pair<ByteArray, Int>? =
        withContext(Dispatchers.IO) {
            val candidates = listOfNotNull(workingModel) + TTS_MODELS.filter { it != workingModel }
            for (model in candidates) {
                val body = buildSpeechBody(text, voice).toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("$ENDPOINT_BASE/$model:generateContent")
                    .addHeader("x-goog-api-key", apiKey)
                    .post(body)
                    .build()
                val result = client.newCall(request).awaitResponse().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Log.w(TAG, "TTS $model respondió ${response.code}")
                        null
                    } else {
                        extractAudio(responseBody)
                    }
                }
                if (result != null) {
                    workingModel = model
                    return@withContext result
                }
            }
            null
        }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response)
            }
        })
    }

    private fun buildSpeechBody(text: String, voice: String): String {
        val directed = "Lee esto como un locutor de radio cálido y con carisma, en español latinoamericano, " +
            "con ritmo natural, pausas cortas y una sonrisa en la voz: $text"
        return buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", JsonPrimitive(directed)) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("responseModalities", buildJsonArray { add(JsonPrimitive("AUDIO")) })
                put("speechConfig", buildJsonObject {
                    put("voiceConfig", buildJsonObject {
                        put("prebuiltVoiceConfig", buildJsonObject {
                            put("voiceName", JsonPrimitive(voice))
                        })
                    })
                })
            })
        }.toString()
    }

    private fun extractAudio(body: String): Pair<ByteArray, Int>? {
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val part = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
            ?: return null
        val inline = (part["inlineData"] ?: part["inline_data"])?.jsonObject ?: return null
        val data = inline["data"]?.jsonPrimitive?.content ?: return null
        val mime = (inline["mimeType"] ?: inline["mime_type"])?.jsonPrimitive?.content.orEmpty()
        val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: DEFAULT_SAMPLE_RATE
        val pcm = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull() ?: return null
        if (pcm.size < MIN_PCM_BYTES) return null
        return pcm to rate
    }

    private suspend fun playPcm(pcm: ByteArray, sampleRate: Int) = withContext(Dispatchers.IO) {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        activeTrack = track
        try {
            track.write(pcm, 0, pcm.size)
            val totalFrames = pcm.size / 2
            val expectedMs = totalFrames * 1000L / sampleRate
            val startedAt = System.currentTimeMillis()
            track.play()
            while (isActive &&
                track.playbackHeadPosition < totalFrames - TAIL_FRAMES &&
                System.currentTimeMillis() - startedAt < expectedMs + 2_000L
            ) {
                delay(40)
            }
        } finally {
            runCatching { track.stop() }
            track.release()
            if (activeTrack === track) activeTrack = null
        }
    }

    private suspend fun speakWithDeviceVoice(text: String) {
        val ready = runCatching { readyDeferred.await() }.getOrDefault(false)
        if (!ready) return
        suspendCancellableCoroutine<Unit> { continuation ->
            val utteranceId = UUID.randomUUID().toString()
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    if (continuation.isActive) continuation.resumeWith(Result.success(Unit))
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (continuation.isActive) continuation.resumeWith(Result.success(Unit))
                }
            })
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result == TextToSpeech.ERROR && continuation.isActive) {
                continuation.resumeWith(Result.success(Unit))
            }
            continuation.invokeOnCancellation { engine.stop() }
        }
    }

    private fun pickFallbackVoice(): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "es" && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
        if (voices.isEmpty()) return null
        val default = runCatching { engine.defaultVoice }.getOrNull()
        val preferredRegions = listOf("US", "MX", "CO", "AR", "ES")
        return voices
            .filter { it.name != default?.name }
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenBy { voice -> preferredRegions.indexOf(voice.locale.country).let { if (it < 0) 99 else it } }
                    .thenBy { it.isNetworkConnectionRequired }
            )
            .firstOrNull()
            ?: voices.firstOrNull()
    }

    companion object {
        private const val TAG = "AiDjNarrator"
        private const val ENDPOINT_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val GEMINI_TTS_TIMEOUT_MS = 20_000L
        private const val DEFAULT_SAMPLE_RATE = 24_000
        private const val MIN_PCM_BYTES = 2_000
        private const val TAIL_FRAMES = 240
        private val TTS_MODELS = listOf("gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts")

        val VOICES = listOf(
            AiVoiceOption("Puck", "Puck", "Animado y juguetón, de locutor de radio"),
            AiVoiceOption("Fenrir", "Fenrir", "Enérgico y entusiasta"),
            AiVoiceOption("Charon", "Charon", "Grave, tranquilo y carismático"),
            AiVoiceOption("Kore", "Kore", "Firme y segura"),
            AiVoiceOption("Aoede", "Aoede", "Ligera y fresca"),
            AiVoiceOption("Leda", "Leda", "Joven y cercana"),
            AiVoiceOption("Zephyr", "Zephyr", "Brillante y alegre"),
            AiVoiceOption("Orus", "Orus", "Seguro y directo"),
            AiVoiceOption("Algenib", "Algenib", "Rasposa, con mucho carácter"),
            AiVoiceOption("Sadaltager", "Sadaltager", "Conversacional y amable"),
        )
    }
}
