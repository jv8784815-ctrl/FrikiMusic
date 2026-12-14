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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class TranslationLanguage(val code: String, val label: String)

@Singleton
class LyricsTranslationSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("lyrics_translation_settings", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(preferences.getBoolean(KEY_ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _targetLanguage = MutableStateFlow(preferences.getString(KEY_TARGET_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE)
    val targetLanguage: StateFlow<String> = _targetLanguage.asStateFlow()

    fun setEnabled(value: Boolean) {
        _enabled.value = value
        preferences.edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun setTargetLanguage(value: String) {
        _targetLanguage.value = value
        preferences.edit().putString(KEY_TARGET_LANGUAGE, value).apply()
    }

    companion object {
        const val DEFAULT_LANGUAGE = "es"
        private const val KEY_ENABLED = "translation_enabled"
        private const val KEY_TARGET_LANGUAGE = "translation_target_language"

        val SUPPORTED_LANGUAGES = listOf(
            TranslationLanguage("es", "Español"),
            TranslationLanguage("en", "Inglés"),
            TranslationLanguage("pt", "Portugués"),
            TranslationLanguage("fr", "Francés"),
            TranslationLanguage("it", "Italiano"),
            TranslationLanguage("de", "Alemán"),
            TranslationLanguage("ja", "Japonés"),
            TranslationLanguage("ko", "Coreano"),
            TranslationLanguage("zh-CN", "Chino"),
        )
    }
}
