package com.frikimusic.data.model

data class ArtistBiography(
    val description: String,
    val imageUrl: String?,
    val articleUrl: String,
    val sourceLabel: String = "Wikipedia",
)

/** Datos de cabecera de la página del artista (YouTube Music). */
data class ArtistHeader(
    val monthlyListeners: String? = null,
    val subscribers: String? = null,
    val isVerified: Boolean = false,
)
