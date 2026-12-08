package com.frikimusic.player.rust

import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import com.frikimusic.player.karaoke.KaraokeMode
import com.frikimusic.player.karaoke.VocalRemoverDsp
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Salida de audio de ExoPlayer que, en lugar de AudioTrack, entrega el PCM al motor Rust:
 * allí se remuestrea con filtro sinc a la frecuencia nativa del dispositivo y sale por un flujo
 * AAudio de 32 bits float propio.
 */
@UnstableApi
class RustAudioSink : AudioSink {

    @Volatile private var handle: Long = 0L
    private var listener: AudioSink.Listener? = null
    private var inputFormat: Format? = null
    private var encoding: Int = C.ENCODING_PCM_FLOAT
    private var volume: Float = 1f
    @Volatile private var boostDb: Float = 0f
    private var attributes: AudioAttributes = AudioAttributes.DEFAULT
    private var directScratch: ByteBuffer? = null

    // Modo karaoke: el audio procesado se guarda aquí hasta que el motor lo acepta completo.
    private val karaoke = VocalRemoverDsp()
    private var karaokeScratch: ByteBuffer? = null
    private var karaokePending = false
    private var karaokePos = 0
    private var karaokeLen = 0

    private fun ensureHandle(): Long {
        var h = handle
        if (h == 0L) {
            val usage = attributes.usage.takeIf { it != C.USAGE_UNKNOWN } ?: C.USAGE_MEDIA
            h = RustAudioNative.engineCreate(usage, attributes.contentType)
            handle = h
            if (h != 0L) {
                RustAudioNative.engineSetVolume(h, volume)
                RustAudioNative.engineSetBoostDb(h, boostDb)
            }
        }
        return h
    }

    /** Refuerzo digital (dB, 0 a 12) usado por la normalización de volumen en lugar de LoudnessEnhancer. */
    fun setBoostDb(db: Float) {
        boostDb = db.coerceIn(0f, 12f)
        val h = handle
        if (h != 0L) RustAudioNative.engineSetBoostDb(h, boostDb)
    }

    /** Descripción de la salida actual (API, frecuencia, formato) para mostrar en la interfaz. */
    fun outputInfo(): String? = handle.takeIf { it != 0L }?.let { RustAudioNative.engineInfo(it) }

    override fun setListener(listener: AudioSink.Listener) {
        this.listener = listener
    }

    override fun supportsFormat(format: Format): Boolean = getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

    override fun getFormatSupport(format: Format): Int {
        if (!RustAudioNative.isAvailable) return AudioSink.SINK_FORMAT_UNSUPPORTED
        if (!MimeTypes.AUDIO_RAW.equals(format.sampleMimeType)) return AudioSink.SINK_FORMAT_UNSUPPORTED
        val okEncoding = format.pcmEncoding == C.ENCODING_PCM_16BIT || format.pcmEncoding == C.ENCODING_PCM_FLOAT
        val okChannels = format.channelCount in 1..8
        return if (okEncoding && okChannels) AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
        else AudioSink.SINK_FORMAT_UNSUPPORTED
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val h = handle
        if (h == 0L) return AudioSink.CURRENT_POSITION_NOT_SET
        return RustAudioNative.enginePositionUs(h)
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        val h = ensureHandle()
        if (h == 0L) throw AudioSink.ConfigurationException("No se pudo crear el motor de audio Rust", inputFormat)
        if (getFormatSupport(inputFormat) == AudioSink.SINK_FORMAT_UNSUPPORTED) {
            throw AudioSink.ConfigurationException("Formato PCM no soportado: $inputFormat", inputFormat)
        }
        encoding = inputFormat.pcmEncoding
        this.inputFormat = inputFormat
        KaraokeMode.reportChannels(inputFormat.channelCount)
        karaoke.configure(inputFormat.sampleRate)
        karaokePending = false
        val delay = inputFormat.encoderDelay.coerceAtLeast(0)
        val padding = inputFormat.encoderPadding.coerceAtLeast(0)
        val ok = RustAudioNative.engineConfigure(h, inputFormat.sampleRate, inputFormat.channelCount, delay, padding)
        if (!ok) {
            throw AudioSink.ConfigurationException(
                "No se pudo abrir la salida de audio: ${RustAudioNative.engineLastError(h)}",
                inputFormat,
            )
        }
    }

    override fun play() {
        val h = handle
        if (h != 0L) RustAudioNative.enginePlay(h)
    }

    override fun pause() {
        val h = handle
        if (h != 0L) RustAudioNative.enginePause(h)
    }

    override fun handleDiscontinuity() {
        val h = handle
        if (h != 0L) RustAudioNative.engineDiscontinuity(h)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val h = handle
        if (h == 0L) return true
        val remaining = buffer.remaining()
        if (remaining == 0) return true

        if (karaokePending || (inputFormat?.channelCount == 2 && !karaoke.isIdle())) {
            return handleKaraokeBuffer(h, buffer, presentationTimeUs, remaining)
        }

        val source: ByteBuffer
        val offset: Int
        if (buffer.isDirect) {
            source = buffer
            offset = buffer.position()
        } else {
            var scratch = directScratch
            if (scratch == null || scratch.capacity() < remaining) {
                scratch = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
                directScratch = scratch
            }
            scratch!!.clear()
            scratch.put(buffer.duplicate())
            source = scratch
            offset = 0
        }
        val consumed = RustAudioNative.engineWrite(h, source, offset, remaining, encoding, presentationTimeUs)
        if (consumed < 0) {
            throw AudioSink.WriteException(consumed, inputFormat ?: Format.Builder().build(), false)
        }
        if (consumed == 0) return false
        buffer.position(buffer.position() + consumed)
        return true
    }

    /** Procesa el bloque una sola vez y lo entrega al motor aunque lo acepte en varias partes. */
    private fun handleKaraokeBuffer(h: Long, buffer: ByteBuffer, presentationTimeUs: Long, remaining: Int): Boolean {
        if (!karaokePending) {
            var scratch = karaokeScratch
            if (scratch == null || scratch.capacity() < remaining) {
                scratch = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
                karaokeScratch = scratch
            }
            karaoke.process(buffer, buffer.position(), scratch!!, 0, remaining, encoding == C.ENCODING_PCM_FLOAT)
            karaokePos = 0
            karaokeLen = remaining
            karaokePending = true
        }
        val out = karaokeScratch ?: return true
        val consumed = RustAudioNative.engineWrite(h, out, karaokePos, karaokeLen - karaokePos, encoding, presentationTimeUs)
        if (consumed < 0) {
            karaokePending = false
            throw AudioSink.WriteException(consumed, inputFormat ?: Format.Builder().build(), false)
        }
        karaokePos += consumed
        if (karaokePos < karaokeLen) return false
        buffer.position(buffer.position() + karaokeLen)
        karaokePending = false
        return true
    }

    override fun playToEndOfStream() {
        val h = handle
        if (h != 0L) RustAudioNative.engineFinish(h)
    }

    override fun isEnded(): Boolean {
        val h = handle
        return h == 0L || RustAudioNative.engineIsEnded(h)
    }

    override fun hasPendingData(): Boolean {
        val h = handle
        return h != 0L && RustAudioNative.engineHasPendingData(h)
    }

    // La velocidad y el tono no se aplican en este motor: ExoPlayer ve siempre 1x.
    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {}

    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters.DEFAULT

    // "Recortar silencios" todavía no está implementado en el motor Rust.
    override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {}

    override fun getSkipSilenceEnabled(): Boolean = false

    override fun setAudioAttributes(audioAttributes: AudioAttributes) {
        attributes = audioAttributes
    }

    override fun getAudioAttributes(): AudioAttributes = attributes

    override fun setAudioSessionId(audioSessionId: Int) {}

    override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) {}

    override fun enableTunnelingV21() {}

    override fun disableTunneling() {}

    override fun setVolume(volume: Float) {
        this.volume = volume
        val h = handle
        if (h != 0L) RustAudioNative.engineSetVolume(h, volume)
    }

    override fun flush() {
        karaokePending = false
        karaoke.reset()
        val h = handle
        if (h != 0L) RustAudioNative.engineFlush(h)
    }

    override fun reset() {
        val h = handle
        if (h != 0L) RustAudioNative.engineReset(h)
        inputFormat = null
        karaokePending = false
    }

    override fun release() {
        val h = handle
        handle = 0
        if (h != 0L) RustAudioNative.engineRelease(h)
        directScratch = null
        karaokeScratch = null
        karaokePending = false
    }
}
