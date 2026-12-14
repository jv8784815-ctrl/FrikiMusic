/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

 



@Singleton
class WrappedPromptStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

     
    fun firstOpenAtMillis(): Long {
        val existing = preferences.getLong(KEY_FIRST_OPEN_AT, 0L)
        if (existing != 0L) return existing
        val now = System.currentTimeMillis()
        preferences.edit().putLong(KEY_FIRST_OPEN_AT, now).apply()
        return now
    }

    fun lastShownAtMillis(): Long = preferences.getLong(KEY_LAST_SHOWN_AT, 0L)

    fun setLastShownAtNow() {
        preferences.edit().putLong(KEY_LAST_SHOWN_AT, System.currentTimeMillis()).apply()
    }

    companion object {
        private const val PREFS_NAME = "wrapped_prompt"
        private const val KEY_FIRST_OPEN_AT = "first_open_at_millis"
        private const val KEY_LAST_SHOWN_AT = "last_shown_at_millis"

         
        const val INTERVAL_DAYS = 30L
    }
}
