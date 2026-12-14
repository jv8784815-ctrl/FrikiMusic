/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiDjMemoryStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("ai_dj_memory", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<String>>() {}.type

    private val _tasteNotes = MutableStateFlow(preferences.getString(KEY_TASTE_NOTES, null))
    val tasteNotes: StateFlow<String?> = _tasteNotes.asStateFlow()

    private val _sessionCount = MutableStateFlow(preferences.getInt(KEY_SESSION_COUNT, 0))
    val sessionCount: StateFlow<Int> = _sessionCount.asStateFlow()

    fun recentIntros(): List<String> = readList(KEY_INTROS)

    fun recentSeedIds(): List<String> = readList(KEY_SEEDS)

    fun recentAngles(): List<String> = readList(KEY_ANGLES)

    fun lastSessionMillis(): Long = preferences.getLong(KEY_LAST_SESSION, 0L)

    fun recordIntro(text: String) {
        writeList(KEY_INTROS, (listOf(text) + recentIntros()).take(MAX_INTROS))
    }

    fun recordSeed(songId: String) {
        writeList(KEY_SEEDS, (listOf(songId) + recentSeedIds().filterNot { it == songId }).take(MAX_SEEDS))
    }

    fun recordAngle(angleId: String) {
        writeList(KEY_ANGLES, (listOf(angleId) + recentAngles()).take(MAX_ANGLES))
    }

    fun saveTasteNotes(notes: String) {
        val cleaned = notes.trim().take(MAX_NOTES_LENGTH)
        if (cleaned.isBlank()) return
        _tasteNotes.value = cleaned
        preferences.edit().putString(KEY_TASTE_NOTES, cleaned).apply()
    }

    fun recordSession() {
        val count = _sessionCount.value + 1
        _sessionCount.value = count
        preferences.edit()
            .putInt(KEY_SESSION_COUNT, count)
            .putLong(KEY_LAST_SESSION, System.currentTimeMillis())
            .apply()
    }

    fun clear() {
        _tasteNotes.value = null
        _sessionCount.value = 0
        preferences.edit().clear().apply()
    }

    private fun readList(key: String): List<String> = runCatching {
        gson.fromJson<List<String>>(preferences.getString(key, "[]"), listType).orEmpty()
    }.getOrDefault(emptyList())

    private fun writeList(key: String, values: List<String>) {
        preferences.edit().putString(key, gson.toJson(values)).apply()
    }

    private companion object {
        const val KEY_INTROS = "recent_intros"
        const val KEY_SEEDS = "recent_seeds"
        const val KEY_ANGLES = "recent_angles"
        const val KEY_TASTE_NOTES = "taste_notes"
        const val KEY_SESSION_COUNT = "session_count"
        const val KEY_LAST_SESSION = "last_session"
        const val MAX_INTROS = 14
        const val MAX_SEEDS = 40
        const val MAX_ANGLES = 4
        const val MAX_NOTES_LENGTH = 400
    }
}
