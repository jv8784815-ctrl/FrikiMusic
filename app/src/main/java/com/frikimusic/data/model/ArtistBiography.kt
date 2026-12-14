/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class ArtistBiography(
    val description: String,
    val imageUrl: String?,
    val articleUrl: String,
    val sourceLabel: String = "Wikipedia",
)

data class ArtistHeader(
    val monthlyListeners: String? = null,
    val subscribers: String? = null,
    val isVerified: Boolean = false,
)
