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
import com.frikimusic.data.repository.FrikiMusicAddon
import com.frikimusic.data.repository.FrikiMusicAddonRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

@HiltViewModel
class FrikiMusicAddonsViewModel @Inject constructor(
    private val repository: FrikiMusicAddonRepository,
) : ViewModel() {
    val addons: StateFlow<List<FrikiMusicAddon>> = repository.addons

    private val _isAdding = MutableStateFlow(false)
    val isAdding: StateFlow<Boolean> = _isAdding.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun addAddon(url: String) {
        if (_isAdding.value) return
        viewModelScope.launch {
            _isAdding.value = true
            _message.value = null
            try {
                val result = repository.addAddon(url)
                _message.value = result.message
            } finally {
                _isAdding.value = false
            }
        }
    }

    fun setEnabled(id: String, enabled: Boolean) = repository.setEnabled(id, enabled)
    fun setQuality(id: String, quality: String) = repository.setQuality(id, quality)
    fun remove(id: String) = repository.remove(id)
    fun clearMessage() { _message.value = null }
}
