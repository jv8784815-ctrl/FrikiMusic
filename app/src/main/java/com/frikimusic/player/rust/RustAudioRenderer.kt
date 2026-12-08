package com.frikimusic.player.rust

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.decoder.CryptoConfig
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DecoderAudioRenderer

/**
 * Renderizador de audio que decodifica en Rust (Opus, AAC-LC, MP3 y FLAC).
 * Cualquier otro formato lo rechaza y lo decodifica el renderizador estándar de Android.
 */
@UnstableApi
class RustAudioRenderer(
    eventHandler: Handler?,
    eventListener: AudioRendererEventListener?,
    audioSink: AudioSink,
) : DecoderAudioRenderer<RustAudioDecoder>(eventHandler, eventListener, audioSink) {

    override fun getName(): String = "FrikiRustAudioRenderer"

    override fun supportsFormatInternal(format: Format): Int {
        if (!RustAudioNative.isAvailable) return C.FORMAT_UNSUPPORTED_TYPE
        if (format.cryptoType != C.CRYPTO_TYPE_NONE) return C.FORMAT_UNSUPPORTED_TYPE
        val mime = format.sampleMimeType ?: return C.FORMAT_UNSUPPORTED_TYPE
        val channels = format.channelCount
        if (channels != Format.NO_VALUE && channels > 2) return C.FORMAT_UNSUPPORTED_SUBTYPE
        val supported = when {
            MimeTypes.AUDIO_OPUS.equals(mime, ignoreCase = true) -> format.initializationData.isNotEmpty()
            MimeTypes.AUDIO_AAC.equals(mime, ignoreCase = true) ->
                format.initializationData.firstOrNull()?.let(::isAacLc) == true
            MimeTypes.AUDIO_MPEG.equals(mime, ignoreCase = true) -> true
            MimeTypes.AUDIO_FLAC.equals(mime, ignoreCase = true) ->
                (format.initializationData.firstOrNull()?.size ?: 0) >= 34
            else -> false
        }
        if (!supported) return C.FORMAT_UNSUPPORTED_TYPE
        val rate = if (format.sampleRate > 0) format.sampleRate else 48_000
        val ch = if (channels > 0) channels else 2
        return if (sinkSupportsFormat(Util.getPcmFormat(C.ENCODING_PCM_FLOAT, ch, rate))) {
            C.FORMAT_HANDLED
        } else {
            C.FORMAT_UNSUPPORTED_SUBTYPE
        }
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?): RustAudioDecoder {
        val handle = RustAudioNative.decoderCreate(
            format.sampleMimeType.orEmpty(),
            format.sampleRate.coerceAtLeast(0),
            format.channelCount.coerceAtLeast(0),
            format.initializationData.toTypedArray(),
        )
        if (handle == 0L) throw RustDecoderException("El motor Rust no soporta ${format.sampleMimeType}")
        return RustAudioDecoder(handle, format)
    }

    override fun getOutputFormat(decoder: RustAudioDecoder): Format =
        Util.getPcmFormat(C.ENCODING_PCM_FLOAT, decoder.channelCount, decoder.sampleRate)

    /** AudioSpecificConfig con tipo de objeto 2 (AAC-LC). HE-AAC y similares los decodifica Android. */
    private fun isAacLc(asc: ByteArray): Boolean {
        if (asc.isEmpty()) return false
        val objectType = (asc[0].toInt() and 0xFF) shr 3
        return objectType == 2
    }
}
