package com.frikimusic.player.karaoke

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Estado global del modo karaoke. Lo leen los motores de audio (Rust y estándar) en cada bloque de
 * audio y lo cambia la interfaz del reproductor. Se mantiene al cambiar de canción, pero no se
 * guarda: al abrir la app vuelve a estar apagado.
 */
object KaraokeMode {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _available = MutableStateFlow(true)

    /** false cuando la pista actual no es estéreo (en mono no hay voz central que quitar). */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    internal val isEnabled: Boolean get() = _enabled.value

    fun toggle() = _enabled.update { !it }

    fun setEnabled(value: Boolean) {
        _enabled.value = value
    }

    internal fun reportChannels(channelCount: Int) {
        _available.value = channelCount == 2
    }
}

/**
 * Cancela el canal central de la mezcla estéreo. Esto elimina con más fuerza una voz principal
 * centrada que el filtrado por banda, aunque también puede quitar instrumentos centrados y no
 * cancela las voces que tengan paneo o reverberación estéreo. Al encender o apagar el efecto se
 * hace un fundido de 0,2 s para que no suene un corte.
 */
internal class VocalRemoverDsp {
    private var sampleRate = 0
    private var mix = 0f
    private var rampStep = 1f

    fun configure(sampleRate: Int) {
        if (sampleRate <= 0 || sampleRate == this.sampleRate) return
        this.sampleRate = sampleRate
        rampStep = 1f / (0.2f * sampleRate)
        reset()
    }

    fun reset() {
        mix = if (KaraokeMode.isEnabled) 1f else 0f
    }

    /** true si no hay nada que procesar: efecto apagado y fundido terminado. */
    fun isIdle(): Boolean = !KaraokeMode.isEnabled && mix == 0f

    /**
     * Procesa [bytes] bytes de PCM estéreo (16 bits o float, little endian) desde [src] a [dst]
     * sin modificar la posición de ninguno de los dos.
     */
    fun process(src: ByteBuffer, srcOffset: Int, dst: ByteBuffer, dstOffset: Int, bytes: Int, isFloat: Boolean) {
        val input = src.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val output = dst.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val target = if (KaraokeMode.isEnabled) 1f else 0f
        val stride = if (isFloat) 8 else 4
        val frames = bytes / stride
        var inPos = srcOffset
        var outPos = dstOffset
        for (i in 0 until frames) {
            val l: Float
            val r: Float
            if (isFloat) {
                l = input.getFloat(inPos)
                r = input.getFloat(inPos + 4)
            } else {
                l = input.getShort(inPos) / 32768f
                r = input.getShort(inPos + 2) / 32768f
            }
            if (mix < target) mix = min(target, mix + rampStep) else if (mix > target) mix = max(target, mix - rampStep)
            val center = (l + r) * 0.5f
            val outL = l - mix * center
            val outR = r - mix * center
            if (isFloat) {
                output.putFloat(outPos, outL)
                output.putFloat(outPos + 4, outR)
            } else {
                output.putShort(outPos, (outL * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                output.putShort(outPos + 2, (outR * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
            inPos += stride
            outPos += stride
        }
        // Si sobran bytes (no debería pasar con estéreo), se copian sin tocar.
        for (k in frames * stride until bytes) output.put(outPos++, input.get(inPos++))
    }
}

/** Procesador para el motor estándar (DefaultAudioSink). El motor Rust usa [VocalRemoverDsp] directamente. */
@UnstableApi
class KaraokeAudioProcessor : BaseAudioProcessor() {
    private val dsp = VocalRemoverDsp()
    private var isFloat = false

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        KaraokeMode.reportChannels(inputAudioFormat.channelCount)
        if (inputAudioFormat.channelCount != 2) return AudioFormat.NOT_SET
        isFloat = when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> false
            C.ENCODING_PCM_FLOAT -> true
            else -> return AudioFormat.NOT_SET
        }
        dsp.configure(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        if (dsp.isIdle()) {
            out.put(inputBuffer)
        } else {
            dsp.process(inputBuffer, inputBuffer.position(), out, 0, size, isFloat)
            inputBuffer.position(inputBuffer.limit())
            out.position(size)
        }
        out.flip()
    }

    override fun onFlush() {
        dsp.reset()
    }
}

/** Fábrica del motor estándar con el procesador de karaoke incluido. */
@UnstableApi
class KaraokeRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .setAudioProcessors(arrayOf<AudioProcessor>(KaraokeAudioProcessor()))
        .build()
}
