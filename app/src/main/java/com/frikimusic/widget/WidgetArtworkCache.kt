/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.widget

import android.graphics.Bitmap

object WidgetArtworkCache {
    @Volatile
    var bitmap: Bitmap? = null

    @Volatile
    var dominantColor: Int? = null

    @Volatile
    var songId: String? = null
}
