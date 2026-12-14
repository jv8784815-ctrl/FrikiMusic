/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.DonationPromptStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import kotlin.random.Random

@HiltViewModel
class DonationViewModel @Inject constructor(
    private val store: DonationPromptStore,
) : ViewModel() {

    private val _showDonationPrompt = MutableStateFlow(false)
    val showDonationPrompt = _showDonationPrompt.asStateFlow()

    private var checked = false

    fun maybeShowOnce() {
        if (checked) return
        checked = true

        val elapsedSinceLastShown = System.currentTimeMillis() - store.lastShownAtMillis()
        if (elapsedSinceLastShown < MIN_INTERVAL_MILLIS) return
        if (Random.nextFloat() > SHOW_PROBABILITY) return

        store.setLastShownAtNow()
        _showDonationPrompt.value = true
    }

    fun dismiss() {
        _showDonationPrompt.value = false
    }

    companion object {

        private const val MIN_INTERVAL_MILLIS = 3L * 24 * 60 * 60 * 1000

        private const val SHOW_PROBABILITY = 0.35f
    }
}
