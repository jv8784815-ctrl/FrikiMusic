/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoudnessRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(videoId: String): Double? =
        if (preferences.contains(videoId)) preferences.getFloat(videoId, 0f).toDouble() else null

    fun put(videoId: String, gainDb: Double) {
        preferences.edit().putFloat(videoId, gainDb.toFloat()).apply()
    }

    private companion object {
        const val PREFS_NAME = "loudness_gains"
    }
}
