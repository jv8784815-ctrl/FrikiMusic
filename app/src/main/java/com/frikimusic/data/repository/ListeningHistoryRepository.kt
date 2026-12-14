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
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ListeningHistoryRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("listening_history", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<Song>>() {}.type
    private val _recent = MutableStateFlow(load())
    val recent: StateFlow<List<Song>> = _recent.asStateFlow()

    fun record(song: Song) {
        _recent.value = (listOf(song) + _recent.value.filterNot { it.id == song.id }).take(MAX_ITEMS)
        preferences.edit().putString(KEY_RECENT, gson.toJson(_recent.value)).apply()
    }

    private fun load(): List<Song> = runCatching {
        gson.fromJson<List<Song>>(preferences.getString(KEY_RECENT, "[]"), type).orEmpty()
    }.getOrDefault(emptyList())

    private companion object {
        const val KEY_RECENT = "recent"
        const val MAX_ITEMS = 80
    }
}
