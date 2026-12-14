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
import com.frikimusic.data.remote.lyrics.LyricsProviderId
import com.frikimusic.data.repository.LyricsProviderSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

 




@HiltViewModel
class LyricsProviderSettingsViewModel @Inject constructor(
    private val settings: LyricsProviderSettingsRepository,
) : ViewModel() {

    val enabledById = settings.enabledById
    val priorityOrder = settings.priorityOrder
    val removedIds = settings.removedIds

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setEnabled(id: LyricsProviderId, enabled: Boolean) {
        viewModelScope.launch {
            val applied = settings.setEnabled(id, enabled)
            if (!applied) {
                _messages.emit("Debe quedar al menos un proveedor de letras activo.")
            }
        }
    }

    fun remove(id: LyricsProviderId) {
        viewModelScope.launch {
            if (!settings.remove(id)) {
                _messages.emit("Debe quedar al menos un proveedor de letras activo.")
            }
        }
    }

    fun restore(id: LyricsProviderId) = settings.restore(id)

    fun moveUp(id: LyricsProviderId) = settings.moveUp(id)
    fun moveDown(id: LyricsProviderId) = settings.moveDown(id)
}
