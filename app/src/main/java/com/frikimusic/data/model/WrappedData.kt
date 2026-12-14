/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class WrappedSong(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val plays: Int,
    val listenedSeconds: Int,
)

data class WrappedArtist(
    val name: String,
    val thumbnailUrl: String,
    val plays: Int,
    val listenedSeconds: Int,
)

data class WrappedGenre(
    val name: String,
    val seconds: Long,
    val percent: Int,
)

data class WrappedData(
    val monthKey: String,
    val year: Int,
    val month: Int,
    val totalSeconds: Long,
    val totalPlays: Int,
    val uniqueSongs: Int,
    val uniqueArtists: Int,
    val activeDays: Int,
    val daysInMonth: Int,
    val longestStreak: Int,
    val peakHour: Int,
    val hourSeconds: List<Long>,
    val weekdaySeconds: List<Long>,
    val topArtists: List<WrappedArtist>,
    val topSongs: List<WrappedSong>,
    val newArtists: Int,
    val previousTotalSeconds: Long?,
    val inProgress: Boolean = false,
    val artistPool: List<WrappedArtist>? = null,
    val topGenres: List<WrappedGenre>? = null,
)

data class WrappedCountry(
    val code: String,
    val artists: List<String>,
)

data class WrappedCountries(
    val rows: List<WrappedCountry>,
    val checked: Int,
    val total: Int,
    val unknown: Int,
)
