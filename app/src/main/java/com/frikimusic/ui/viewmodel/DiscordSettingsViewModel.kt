/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.DiscordSettingsRepository
import com.frikimusic.player.DiscordPresenceManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Provider

@HiltViewModel
class DiscordSettingsViewModel @Inject constructor(
    private val settings: DiscordSettingsRepository,
    private val presenceManagerProvider: Provider<DiscordPresenceManager>,
) : ViewModel() {

    val presenceEnabled = settings.enabled
    val token = settings.token

    fun setPresenceEnabled(value: Boolean) {
        if (value && token.value.isNullOrBlank()) return
        if (value) presenceManagerProvider.get()
        settings.setEnabled(value)
    }

    fun saveToken(value: String) {
        if (value.isBlank()) return
        settings.setToken(value)
    }

     

    fun onLoginResult() {
        if (!settings.token.value.isNullOrBlank()) {
            presenceManagerProvider.get()
            settings.setEnabled(true)
        }
    }

    fun clearToken() {
        settings.clearToken()
    }
}
