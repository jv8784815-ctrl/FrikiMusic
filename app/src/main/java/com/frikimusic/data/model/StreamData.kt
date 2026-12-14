/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class StreamData(
    val videoId: String,
    val title: String,
    val author: String,
    val lengthSeconds: Int,
    val thumbnails: List<Thumbnail>,
    val streamingData: StreamingData?
) {
    data class Thumbnail(
        val url: String,
        val width: Int,
        val height: Int
    )

    data class StreamingData(
        val adaptiveFormats: List<AdaptiveFormat>?,
        val formats: List<Format>?
    ) {
        data class AdaptiveFormat(
            val itag: Int,
            val url: String?,
            val mimeType: String,
            val bitrate: Long,
            val audioQuality: String?,
            val signatureCipher: String?
        )

        data class Format(
            val itag: Int,
            val url: String?,
            val mimeType: String,
            val bitrate: Long
        )
    }
}
