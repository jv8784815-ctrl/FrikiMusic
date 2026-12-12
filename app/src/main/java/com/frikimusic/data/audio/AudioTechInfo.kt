package com.frikimusic.data.audio

data class AudioTechInfo(
    val mimeType: String? = null,
    val containerMimeType: String? = null,
    val codecs: String? = null,
    val channels: Int? = null,
    val averageKbps: Int? = null,
    val peakKbps: Int? = null,
    val itag: String? = null,
    val source: String? = null,
    val sizeBytes: Long? = null,
    val decoder: String? = null,
    val highQualityEngine: Boolean = false,
    /** Dispositivo de salida: "USB DAC · nombre · hasta 192 kHz", Bluetooth, auriculares o altavoz. */
    val output: String? = null,
) {
    val channelLabel: String?
        get() = when (channels) {
            null -> null
            1 -> "Mono"
            2 -> "Estéreo"
            6 -> "5.1 envolvente"
            8 -> "7.1 envolvente"
            else -> "$channels canales"
        }
}
