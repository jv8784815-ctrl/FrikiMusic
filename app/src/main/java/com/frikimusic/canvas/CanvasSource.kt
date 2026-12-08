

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
