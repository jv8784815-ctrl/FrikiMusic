/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */



package com.frikimusic.canvas

import kotlinx.serialization.Serializable

@Serializable
enum class CanvasSource {
    BETTER_LYRICS,
    APPLE_MUSIC,
    TIDAL,
    SPOTIFY,
    ALL;

    fun accepts(provider: CanvasSource?): Boolean {
        if (provider == null || provider == ALL) return false
        return this == ALL || this == provider
    }

    companion object {
        private val byStoredName = entries.associateBy(CanvasSource::name)

        fun fromPreference(value: String?): CanvasSource = when (value) {
            "BOTH" -> ALL
            else -> byStoredName[value] ?: ALL
        }
    }
}
