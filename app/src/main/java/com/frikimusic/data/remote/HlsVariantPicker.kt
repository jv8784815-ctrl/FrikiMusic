package com.frikimusic.data.remote

import com.frikimusic.data.repository.AudioQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

object HlsVariantPicker {

    private data class Candidate(
        val url: String,
        val bandwidth: Long,
        val height: Int,
        val audioKbps: Int?,
        val audioOnly: Boolean,
    )

    // Máxima altura de vídeo que se acepta cuando solo hay variantes con imagen (el vídeo se
    // descarta igualmente al reproducir, pero los segmentos se bajan completos).
    private const val MAX_MUXED_HEIGHT = 480

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val attributeRegex = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")
    private val itagRegex = Regex("""/itag/(\d+)""")

    private val audioKbpsByItag = mapOf(
        91 to 48,
        92 to 48,
        93 to 128,
        94 to 128,
        95 to 256,
        96 to 256,
        300 to 128,
        301 to 128,
        233 to 48,
        234 to 128,
    )

    suspend fun pick(masterUrl: String, quality: AudioQuality): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(masterUrl).build()
            val body = client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            } ?: return@withContext null
            if (!body.contains("#EXT-X-STREAM-INF") && !body.contains("#EXT-X-MEDIA")) {
                return@withContext null
            }
            select(parse(masterUrl, body), quality)?.url
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            null
        }
    }

    private fun parseAttributes(raw: String): Map<String, String> =
        attributeRegex.findAll(raw).associate { match ->
            match.groupValues[1] to match.groupValues[2].trim('"')
        }

    private fun resolve(base: String, uri: String): String =
        runCatching { URI(base).resolve(uri).toString() }.getOrDefault(uri)

    private fun hasAudioCodec(codecs: String?): Boolean {
        if (codecs.isNullOrBlank()) return true
        val lower = codecs.lowercase()
        return lower.contains("mp4a") || lower.contains("opus") || lower.contains("ac-3") || lower.contains("ec-3")
    }

    private fun hasVideoCodec(codecs: String?, attributes: Map<String, String>): Boolean {
        if (attributes["RESOLUTION"] != null) return true
        val lower = codecs?.lowercase() ?: return false
        return listOf("avc1", "avc3", "vp09", "vp9", "av01", "hvc1", "hev1").any(lower::contains)
    }

    private fun candidate(url: String, attributes: Map<String, String>, audioOnly: Boolean): Candidate {
        val itag = itagRegex.find(url)?.groupValues?.get(1)?.toIntOrNull()
        val height = attributes["RESOLUTION"]?.substringAfter('x', "")?.toIntOrNull() ?: 0
        val bandwidth = attributes["AVERAGE-BANDWIDTH"]?.toLongOrNull()
            ?: attributes["BANDWIDTH"]?.toLongOrNull()
            ?: 0L
        return Candidate(url, bandwidth, height, itag?.let(audioKbpsByItag::get), audioOnly)
    }

    private fun parse(base: String, text: String): Pair<List<Candidate>, List<Candidate>> {
        val lines = text.lines().map { it.trim() }
        val muxed = mutableListOf<Candidate>()
        val audioOnly = mutableListOf<Candidate>()
        lines.forEachIndexed { index, line ->
            when {
                line.startsWith("#EXT-X-STREAM-INF:") -> {
                    val attributes = parseAttributes(line.substringAfter(':'))
                    if (!hasAudioCodec(attributes["CODECS"])) return@forEachIndexed
                    val uri = lines.drop(index + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                        ?: return@forEachIndexed
                    val onlyAudio = !hasVideoCodec(attributes["CODECS"], attributes)
                    val item = candidate(resolve(base, uri), attributes, onlyAudio)
                    if (onlyAudio) audioOnly += item else muxed += item
                }
                line.startsWith("#EXT-X-MEDIA:") -> {
                    val attributes = parseAttributes(line.substringAfter(':'))
                    if (attributes["TYPE"] != "AUDIO") return@forEachIndexed
                    val uri = attributes["URI"]?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                    audioOnly += candidate(resolve(base, uri), attributes, true)
                }
            }
        }
        return muxed to audioOnly
    }

    private fun select(parsed: Pair<List<Candidate>, List<Candidate>>, quality: AudioQuality): Candidate? {
        // Automática: se deja la lista maestra y el reproductor elige solo (adaptativo).
        if (quality == AudioQuality.AUTOMATIC) return null
        val (muxed, audioOnly) = parsed
        val pool = when {
            // Lo mejor: variantes solo de audio (ligeras).
            audioOnly.isNotEmpty() -> audioOnly
            else -> {
                // Con imagen: nunca las pesadas (720p/1080p), aunque traigan más kbps de audio:
                // en directo se atascan y la calidad máxima dejaba de sonar.
                val light = muxed.filter { it.height in 1..MAX_MUXED_HEIGHT }
                light.ifEmpty { listOfNotNull(muxed.minByOrNull { it.height }) }
            }
        }
        if (pool.isEmpty()) return null
        val useKbps = pool.all { it.audioKbps != null }
        fun key(candidate: Candidate): Long =
            if (useKbps) (candidate.audioKbps ?: 0).toLong() else candidate.bandwidth
        val tiers = pool.map(::key).distinct().sorted()
        fun tierAt(fraction: Double): Long =
            tiers[(tiers.size * fraction).toInt().coerceIn(0, tiers.size - 1)]
        val target = when (quality) {
            AudioQuality.LOW -> tiers.first()
            AudioQuality.MEDIUM -> tierAt(0.4)
            AudioQuality.HIGH -> tierAt(0.75)
            AudioQuality.MAXIMUM, AudioQuality.AUTOMATIC -> tiers.last()
        }
        return pool
            .filter { key(it) == target }
            .minWithOrNull(compareBy<Candidate>({ it.height }, { it.bandwidth }))
    }
}
