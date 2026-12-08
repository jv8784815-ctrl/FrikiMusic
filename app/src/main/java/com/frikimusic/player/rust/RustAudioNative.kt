package com.frikimusic.player.rust

import java.nio.ByteBuffer

/**
 * Puente JNI con la librería nativa `libfrikiaudio.so` (motor de audio de alta calidad en Rust).
 * Si la librería no está en el APK, [isAvailable] es false y la app usa el reproductor estándar.
 */
object RustAudioNative {

    /** Motivo por el que no se pudo cargar la librería nativa (null si cargó bien). */
    @JvmField
    @Volatile
    var loadError: String? = null

    @JvmField
    val isAvailable: Boolean = try {
        System.loadLibrary("frikiaudio")
        true
    } catch (t: Throwable) {
        loadError = "${t.javaClass.simpleName}: ${t.message} (ABIs del dispositivo: " +
            "${android.os.Build.SUPPORTED_ABIS.joinToString()})"
        android.util.Log.e("FrikiAudio", "No se pudo cargar libfrikiaudio.so: $loadError")
        false
    }

    @JvmStatic external fun nativeVersion(): String

    // Decodificador
    @JvmStatic external fun decoderCreate(mime: String, sampleRate: Int, channels: Int, initData: Array<ByteArray>): Long
    @JvmStatic external fun decoderDecode(handle: Long, input: ByteBuffer, size: Int): Int
    @JvmStatic external fun decoderRead(handle: Long, output: ByteBuffer, capacity: Int): Int
    @JvmStatic external fun decoderReset(handle: Long, skipFrames: Int)
    @JvmStatic external fun decoderSampleRate(handle: Long): Int
    @JvmStatic external fun decoderChannels(handle: Long): Int
    @JvmStatic external fun decoderName(handle: Long): String
    @JvmStatic external fun decoderClose(handle: Long)

    // Salida
    @JvmStatic external fun engineCreate(usage: Int, contentType: Int): Long
    @JvmStatic external fun engineConfigure(handle: Long, sampleRate: Int, channels: Int, trimStart: Int, trimEnd: Int): Boolean
    @JvmStatic external fun engineLastError(handle: Long): String
    @JvmStatic external fun engineWrite(handle: Long, buffer: ByteBuffer, offset: Int, size: Int, encoding: Int, ptsUs: Long): Int
    @JvmStatic external fun enginePlay(handle: Long)
    @JvmStatic external fun enginePause(handle: Long)
    @JvmStatic external fun engineFlush(handle: Long)
    @JvmStatic external fun engineReset(handle: Long)
    @JvmStatic external fun engineFinish(handle: Long)
    @JvmStatic external fun engineDiscontinuity(handle: Long)
    @JvmStatic external fun engineIsEnded(handle: Long): Boolean
    @JvmStatic external fun engineHasPendingData(handle: Long): Boolean
    @JvmStatic external fun enginePositionUs(handle: Long): Long
    @JvmStatic external fun engineSetVolume(handle: Long, volume: Float)
    @JvmStatic external fun engineSetBoostDb(handle: Long, db: Float)
    @JvmStatic external fun engineInfo(handle: Long): String
    @JvmStatic external fun engineRelease(handle: Long)
}
