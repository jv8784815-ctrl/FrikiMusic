/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.repository.AiDjMemoryStore
import com.frikimusic.data.repository.AiDjRepository
import com.frikimusic.data.repository.GeminiApiSettingsRepository
import com.frikimusic.player.AiDjNarrator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GeminiApiSettingsViewModel @Inject constructor(
    private val settings: GeminiApiSettingsRepository,
    private val narrator: AiDjNarrator,
    private val memoryStore: AiDjMemoryStore,
    private val aiDjRepository: AiDjRepository,
) : ViewModel() {

    val apiKey = settings.apiKey
    val aiDjEnabled = settings.aiDjEnabled
    val voiceName = settings.voiceName
    val tasteNotes = memoryStore.tasteNotes
    val sessionCount = memoryStore.sessionCount

    private val _isPreviewing = MutableStateFlow<String?>(null)
    val isPreviewing: StateFlow<String?> = _isPreviewing.asStateFlow()

    private val _knownArtists = MutableStateFlow(aiDjRepository.topArtists())
    val knownArtists: StateFlow<List<String>> = _knownArtists.asStateFlow()

    private var previewJob: Job? = null

    fun saveApiKey(value: String) {
        if (value.isBlank()) return
        settings.setApiKey(value)
    }

    fun clearApiKey() {
        settings.clearApiKey()
    }

    fun setAiDjEnabled(value: Boolean) {
        settings.setAiDjEnabled(value)
    }

    fun selectVoice(name: String) {
        settings.setVoiceName(name)
        previewVoice(name)
    }

    fun previewVoice(name: String) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _isPreviewing.value = name
            try {
                narrator.speak(PREVIEW_LINE, voiceOverride = name)
            } catch (cancellation: CancellationException) {
                narrator.stop()
                throw cancellation
            } finally {
                if (_isPreviewing.value == name) _isPreviewing.value = null
            }
        }
    }

    fun refreshKnownArtists() {
        _knownArtists.value = aiDjRepository.topArtists()
    }

    fun forgetEverything() {
        memoryStore.clear()
        _knownArtists.value = aiDjRepository.topArtists()
    }

    override fun onCleared() {
        narrator.stop()
        super.onCleared()
    }

    private companion object {
        const val PREVIEW_LINE = "Así voy a sonar cuando te arme la sesión. Prepárate, que hoy sí te voy a sorprender."
    }
}
