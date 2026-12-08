package com.frikimusic.player.rust

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.SimpleDecoderOutputBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
class RustDecoderException(message: String) : DecoderException(message)

/**
 * Decodifica en Rust los paquetes comprimidos que entrega ExoPlayer y devuelve PCM float de 32 bits.
 * El identificador nativo se crea antes (en el renderizador) para no dejar el hilo del decodificador
 * colgado si el formato no está soportado.
 */
@UnstableApi
class RustAudioDecoder(
    private var handle: Long,
    format: Format,
) : SimpleDecoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, RustDecoderException>(
    inputBuffers(),
    outputBuffers(),
) {
    private val isOpus = MimeTypes.AUDIO_OPUS.equals(format.sampleMimeType, ignoreCase = true)
    private val preSkipFrames: Int
    private val seekPreRollFrames: Int
    private val decoderName: String = RustAudioNative.decoderName(handle)

    val sampleRate: Int get() = RustAudioNative.decoderSampleRate(handle).takeIf { it > 0 } ?: 48_000
    val channelCount: Int get() = RustAudioNative.decoderChannels(handle).takeIf { it > 0 } ?: 2

    init {
        val init = format.initializationData
        if (isOpus) {
            if (init.size == 3 && init[1].size == 8 && init[2].size == 8) {
                preSkipFrames = nanosToFrames(init[1])
                seekPreRollFrames = nanosToFrames(init[2])
            } else {
                val head = init.firstOrNull()
                preSkipFrames = if (head != null && head.size >= 12) {
                    ((head[11].toInt() and 0xFF) shl 8) or (head[10].toInt() and 0xFF)
                } else 0
                seekPreRollFrames = DEFAULT_SEEK_PRE_ROLL_FRAMES
            }
            RustAudioNative.decoderReset(handle, preSkipFrames)
        } else {
            preSkipFrames = 0
            seekPreRollFrames = 0
        }
        setInitialInputBufferSize(
            if (format.maxInputSize != Format.NO_VALUE) format.maxInputSize else DEFAULT_INPUT_BUFFER_SIZE
        )
    }

    override fun getName(): String = decoderName

    override fun createInputBuffer(): DecoderInputBuffer =
        DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT)

    override fun createOutputBuffer(): SimpleDecoderOutputBuffer =
        SimpleDecoderOutputBuffer(this::releaseOutputBuffer)

    override fun createUnexpectedDecodeException(error: Throwable): RustDecoderException =
        RustDecoderException("Error inesperado en el decodificador Rust: $error")

    override fun decode(
        inputBuffer: DecoderInputBuffer,
        outputBuffer: SimpleDecoderOutputBuffer,
        reset: Boolean,
    ): RustDecoderException? {
        if (reset) {
            // Con un salto a 0 se descarta el pre-skip de la cabecera; con cualquier otro, el pre-roll.
            val skip = if (!isOpus) 0 else if (inputBuffer.timeUs == 0L) preSkipFrames else seekPreRollFrames
            RustAudioNative.decoderReset(handle, skip)
        }
        val data = inputBuffer.data ?: return RustDecoderException("Paquete sin datos")
        val bytes = RustAudioNative.decoderDecode(handle, data, data.limit())
        if (bytes < 0) return RustDecoderException("Fallo al decodificar (código $bytes)")
        if (bytes == 0) {
            outputBuffer.init(inputBuffer.timeUs, 0)
            outputBuffer.shouldBeSkipped = true
            return null
        }
        val out = outputBuffer.init(inputBuffer.timeUs, bytes)
        val written = RustAudioNative.decoderRead(handle, out, bytes)
        if (written < 0) return RustDecoderException("Fallo al leer la salida del decodificador (código $written)")
        out.position(0)
        out.limit(written)
        return null
    }

    override fun release() {
        super.release()
        val h = handle
        handle = 0
        if (h != 0L) RustAudioNative.decoderClose(h)
    }

    private fun nanosToFrames(bytes: ByteArray): Int {
        val nanos = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).long
        return ((nanos * 48_000L) / C.NANOS_PER_SECOND).toInt()
    }

    private companion object {
        // SimpleDecoder rellena estos arreglos él mismo con createInputBuffer()/createOutputBuffer().
        @Suppress("UNCHECKED_CAST")
        fun inputBuffers(): Array<DecoderInputBuffer> =
            arrayOfNulls<DecoderInputBuffer>(NUM_BUFFERS) as Array<DecoderInputBuffer>

        @Suppress("UNCHECKED_CAST")
        fun outputBuffers(): Array<SimpleDecoderOutputBuffer> =
            arrayOfNulls<SimpleDecoderOutputBuffer>(NUM_BUFFERS) as Array<SimpleDecoderOutputBuffer>

        const val NUM_BUFFERS = 16
        const val DEFAULT_INPUT_BUFFER_SIZE = 960 * 6
        const val DEFAULT_SEEK_PRE_ROLL_FRAMES = 3840
    }
}
