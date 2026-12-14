/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AppEntryViewModel @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
) : ViewModel() {
    val onboardingCompleted: StateFlow<Boolean> = userProfileRepository.onboardingCompleted
    val userName: StateFlow<String?> = userProfileRepository.userName
    val tutorialCompleted: StateFlow<Boolean> = userProfileRepository.tutorialCompleted

    fun completeTutorial() {
        userProfileRepository.completeTutorial()
    }
}
