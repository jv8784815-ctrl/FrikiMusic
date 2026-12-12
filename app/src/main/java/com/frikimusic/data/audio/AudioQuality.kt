package com.frikimusic.data.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.DataInputStream
import java.util.Locale
import kotlin.math.abs

/** Niveles de calidad que se muestran con las insignias: bronce, plata, oro y diamante (el máximo). */
enum class QualityTier(val label: String) {
    BRONZE("Bronce"),
    SILVER("Plata"),
    GOLD("Oro"),
    DIAMOND("Diamante"),
}

data class AudioQuality(
    /** Códec en mayúsculas: FLAC, OPUS, MP3, AAC, WAV, ALAC, VORBIS… */
    val codec: String,
    val tier: QualityTier,
    val lossless: Boolean,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    /** El códec lo decodifica el motor de alta calidad (Rust). */
    val hq: Boolean = false,
) {
    /** Ejemplo: "FLAC · 24 bit · 1411 kbps · 96 kHz" o "OPUS · 160 kbps · 48 kHz". */
    val detail: String
        get() = buildList {
            add(codec)
            if (lossless) bitDepth?.let { add("$it bit") }
            bitrateKbps?.let { add("$it kbps") }
            sampleRateHz?.let { add(formatKhz(it)) }
            if (hq) add("HQ")
        }.joinToString(" · ")

    /** Versión corta para espacios reducidos: "OPUS · 160 kbps". */
    val compactDetail: String
        get() = if (lossless) {
            buildList {
                add(codec)
                bitDepth?.let { add("$it bit") }
                sampleRateHz?.let { add(formatKhz(it)) }
                if (size == 1) bitrateKbps?.let { add("$it kbps") }
            }.joinToString(" · ")
        } else {
            bitrateKbps?.let { "$codec · $it kbps" } ?: codec
        }

    private fun formatKhz(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.getDefault(), "%.1f kHz", hz / 1000f)
}

/**
 * Reglas de las insignias:
 *  - Diamante: sin pérdida de alta resolución (24 bits o más de 48 kHz).
 *  - Oro: sin pérdida calidad CD (FLAC, ALAC o WAV de 16 bits).
 *  - Plata: con pérdida y buena tasa de bits (Opus desde 128 kbps, AAC y Vorbis desde 160, MP3 y otros desde 192).
 *  - Bronce: con pérdida y tasa baja.
 */
object AudioQualityClassifier {

    private val LOSSLESS = setOf("FLAC", "ALAC", "WAV", "AIFF")

    fun codecLabel(mime: String?, extension: String?): String {
        val m = mime.orEmpty().lowercase(Locale.ROOT)
        return when {
            "opus" in m -> "OPUS"
            "vorbis" in m -> "VORBIS"
            "flac" in m -> "FLAC"
            "alac" in m -> "ALAC"
            "mp4a" in m || "aac" in m -> "AAC"
            "mpeg" in m || "mp3" in m -> "MP3"
            "raw" in m || "wav" in m || "pcm" in m -> "WAV"
            "ac3" in m || "ac-3" in m -> "AC3"
            "amr" in m -> "AMR"
            m.isNotBlank() && m != "audio/ogg" && m != "audio/mp4" && m != "audio/x-matroska" ->
                m.substringAfterLast('/').uppercase(Locale.ROOT)
            !extension.isNullOrBlank() -> extension.uppercase(Locale.ROOT)
            else -> "AUDIO"
        }
    }

    fun classify(codec: String, bitrateKbps: Int?, sampleRateHz: Int?, bitDepth: Int?): AudioQuality {
        val lossless = codec in LOSSLESS
        val tier = if (lossless) {
            val hiRes = (bitDepth ?: 0) >= 24 || (sampleRateHz ?: 0) > 48_000
            if (hiRes) QualityTier.DIAMOND else QualityTier.GOLD
        } else {
            val threshold = when (codec) {
                "OPUS" -> 128
                "AAC", "VORBIS" -> 160
                else -> 192
            }
            // Sin tasa de bits conocida no se castiga la pista: se queda en plata.
            if (bitrateKbps == null || bitrateKbps >= threshold) QualityTier.SILVER else QualityTier.BRONZE
        }
        return AudioQuality(
            codec = codec,
            tier = tier,
            lossless = lossless,
            bitrateKbps = bitrateKbps?.takeIf { it > 0 },
            sampleRateHz = sampleRateHz?.takeIf { it > 0 },
            bitDepth = bitDepth?.takeIf { lossless },
        )
    }

    /**
     * Lee frecuencia y bits por muestra del bloque STREAMINFO de un FLAC. Acepta el bloque suelto
     * (34 bytes) o con la cabecera "fLaC" delante.
     */
    fun flacInfo(data: ByteArray): Pair<Int, Int>? {
        val offset = when {
            data.size >= 42 && data[0] == 'f'.code.toByte() && data[1] == 'L'.code.toByte() -> 8
            data.size >= 34 -> 0
            else -> return null
        }
        if (data.size < offset + 14) return null
        fun b(i: Int) = data[offset + i].toInt() and 0xFF
        val sampleRate = (b(10) shl 12) or (b(11) shl 4) or (b(12) ushr 4)
        val bits = (((b(12) and 1) shl 4) or (b(13) ushr 4)) + 1
        if (sampleRate <= 0 || bits !in 4..32) return null
        return sampleRate to bits
    }
}

/** Analiza un archivo de audio del dispositivo para saber su códec y calidad. */
object AudioQualityProbe {

    fun probe(context: Context, uri: Uri, displayName: String, sizeBytes: Long, durationMs: Long?): AudioQuality? {
        val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME)
            val codec = AudioQualityClassifier.codecLabel(mime, extension)
            var sampleRate = format.intOrNull(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.intOrNull(MediaFormat.KEY_CHANNEL_COUNT) ?: 2
            var bitDepth: Int? = null
            var bitrateKbps = format.intOrNull(MediaFormat.KEY_BIT_RATE)?.div(1000)
            val estimatedKbps = if (sizeBytes > 0 && (durationMs ?: 0L) > 0) (sizeBytes * 8 / durationMs!!).toInt() else null

            if (bitrateKbps == null || bitrateKbps <= 0) bitrateKbps = estimatedKbps

            when (codec) {
                "FLAC" -> readFlacHeader(context, uri)?.let { (rate, bits) ->
                    sampleRate = rate
                    bitDepth = bits
                }
                "WAV" -> {
                    bitDepth = when (format.intOrNull(MediaFormat.KEY_PCM_ENCODING)) {
                        AudioFormat.ENCODING_PCM_16BIT -> 16
                        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
                        else -> null
                    } ?: estimateBitDepth(estimatedKbps, sampleRate, channels)
                }
            }
            AudioQualityClassifier.classify(codec, bitrateKbps, sampleRate, bitDepth)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun MediaFormat.intOrNull(key: String): Int? =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrNull() else null

    private fun estimateBitDepth(kbps: Int?, sampleRate: Int?, channels: Int): Int? {
        if (kbps == null || sampleRate == null || sampleRate <= 0) return null
        val bits = kbps * 1000.0 / (sampleRate * channels.coerceAtLeast(1))
        return listOf(8, 16, 24, 32).minByOrNull { abs(it - bits) }
    }

    private fun readFlacHeader(context: Context, uri: Uri): Pair<Int, Int>? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            val input = DataInputStream(raw.buffered())
            val head = ByteArray(10)
            input.readFully(head)
            // Algunos FLAC llevan una etiqueta ID3 delante del bloque "fLaC".
            if (head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()) {
                val size = ((head[6].toInt() and 0x7F) shl 21) or ((head[7].toInt() and 0x7F) shl 14) or
                    ((head[8].toInt() and 0x7F) shl 7) or (head[9].toInt() and 0x7F)
                input.skipBytes(size)
                input.readFully(head)
            }
            if (!(head[0] == 'f'.code.toByte() && head[1] == 'L'.code.toByte())) return@use null
            val rest = ByteArray(32)
            input.readFully(rest)
            AudioQualityClassifier.flacInfo(head + rest)
        }
    }.getOrNull()
}
