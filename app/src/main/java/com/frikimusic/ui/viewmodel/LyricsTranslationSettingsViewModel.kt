/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.LyricsTranslationSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class LyricsTranslationSettingsViewModel @Inject constructor(
    private val settings: LyricsTranslationSettingsRepository,
) : ViewModel() {

    val enabled = settings.enabled
    val targetLanguage = settings.targetLanguage

    fun setEnabled(value: Boolean) = settings.setEnabled(value)
    fun setTargetLanguage(value: String) = settings.setTargetLanguage(value)

    companion object {
        val SUPPORTED_LANGUAGES = LyricsTranslationSettingsRepository.SUPPORTED_LANGUAGES
    }
}
