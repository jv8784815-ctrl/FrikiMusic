package com.frikimusic.data.model

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val thumbnailUrl: String,
    val videoId: String,
    val album: String? = null,
    val albumId: String? = null,

    val localUri: String? = null,
    val localLyricsPath: String? = null,
    /** Transmisión en directo / estación 24-7 (se reproduce por HLS, sin duración). */
    val isLive: Boolean = false,
    /** La canción tiene la etiqueta E (contenido explícito). */
    val isExplicit: Boolean = false,
) {
    val streamUrl: String
        get() = "https://music.youtube.com/watch?v=$videoId"
}

data class RelatedArtist(val name: String, val thumbnailUrl: String)

fun String.primaryArtistName(): String {
    val separators = Regex("\\s*(?:,|&|/|\\bx\\b|\\by\\b|\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*", RegexOption.IGNORE_CASE)
    val first = split(separators).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    return first.ifBlank { trim() }
}

enum class AlbumSource { YOUTUBE, SPOTIFY }

data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int?,
    val thumbnailUrl: String,
    val type: String = "Álbum",
    val source: AlbumSource = AlbumSource.YOUTUBE,
)

 




fun String.artworkAtSize(size: Int): String {
    if (isBlank()) return this
    val boundedSize = size.coerceIn(64, 1200)
    return replace(
        Regex("=w\\d+-h\\d+(-[a-z0-9-]+)?", RegexOption.IGNORE_CASE),
        "=w$boundedSize-h$boundedSize-l90-rj",
    )
}

fun String.highQualityArtwork(): String = artworkAtSize(1200)
