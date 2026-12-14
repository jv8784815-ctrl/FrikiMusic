/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.Song
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

 





@Singleton
class LastPlayedSongStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun save(song: Song) {
        preferences.edit().putString(KEY_SONG, gson.toJson(song)).apply()
    }

    fun load(): Song? = runCatching {
        preferences.getString(KEY_SONG, null)?.let { gson.fromJson(it, Song::class.java) }
    }.getOrNull()

    fun saveAccentColorArgb(colorArgb: Int) {
        preferences.edit().putInt(KEY_ACCENT_COLOR, colorArgb).apply()
    }

    fun loadAccentColorArgb(): Int? =
        if (preferences.contains(KEY_ACCENT_COLOR)) preferences.getInt(KEY_ACCENT_COLOR, 0) else null

    private companion object {
        const val PREFERENCES_NAME = "last_played_song"
        const val KEY_SONG = "song"
        const val KEY_ACCENT_COLOR = "accent_color_argb"
    }
}
