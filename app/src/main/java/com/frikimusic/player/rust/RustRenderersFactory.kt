package com.frikimusic.player.rust

import android.content.Context
import android.os.Handler
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Fábrica de renderizadores del modo "Alta calidad": el audio sale por [RustAudioSink] y los formatos
 * que el motor Rust sabe decodificar pasan por [RustAudioRenderer] antes que por MediaCodec.
 */
@UnstableApi
class RustRenderersFactory(context: Context) : DefaultRenderersFactory(context) {

    /** Salida creada para el reproductor que usa esta fábrica (null hasta que se construye). */
    @Volatile
    var sink: RustAudioSink? = null
        private set

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = RustAudioSink().also { sink = it }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        out.add(RustAudioRenderer(eventHandler, eventListener, audioSink))
        super.buildAudioRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            audioSink, eventHandler, eventListener, out,
        )
    }
}
