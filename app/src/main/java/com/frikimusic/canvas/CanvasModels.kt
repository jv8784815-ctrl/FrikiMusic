/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import androidx.compose.runtime.Immutable

@Immutable
data class CanvasConfiguration(
    val enabled: Boolean = false,
    val source: CanvasSource = CanvasSource.ALL,
    val wifiOnly: Boolean = false,
    val cacheLimitMb: Int = 256,
    val lowDataMode: Boolean = false,
)

@Immutable
data class CanvasConnectivity(
    val online: Boolean = false,
    val wifi: Boolean = false,
    val metered: Boolean = true,
)

@Immutable
data class CanvasPolicy(
    val configuration: CanvasConfiguration = CanvasConfiguration(),
    val connectivity: CanvasConnectivity = CanvasConnectivity(),
    val ready: Boolean = false,
    val configurationError: Boolean = false,
) {
    val networkAllowed: Boolean
        get() = ready && configuration.enabled && connectivity.isSuitableFor(configuration)
}

private fun CanvasConnectivity.isSuitableFor(configuration: CanvasConfiguration): Boolean =
    online && (!configuration.wifiOnly || wifi) && (!configuration.lowDataMode || !metered)

@Immutable
data class CanvasVideo(
    val source: CanvasSource,
    val static: String?,
    val animated: String?,
    val videoUrl: String?,
    val animatedVertical: String?,
    val videoUrlVertical: String?,
)

enum class CanvasHealth {
    NOT_CHECKED,
    CHECKING,
    AVAILABLE,
    UNAVAILABLE,
    NOT_SELECTED,
    NOT_CONNECTED,
    DISABLED,
    OFFLINE,
    WIFI_REQUIRED,
    LOW_DATA_MODE,
}

@Immutable
data class CanvasHealthStatus(
    val betterLyrics: CanvasHealth = CanvasHealth.NOT_CHECKED,
    val appleMusic: CanvasHealth = CanvasHealth.NOT_CHECKED,
    val tidal: CanvasHealth = CanvasHealth.NOT_CHECKED,
    val spotify: CanvasHealth = CanvasHealth.NOT_CHECKED,
) {
    val checking: Boolean
        get() = listOf(betterLyrics, appleMusic, tidal, spotify).any { it == CanvasHealth.CHECKING }
}
