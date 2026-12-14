/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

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
