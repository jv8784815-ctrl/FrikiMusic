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
