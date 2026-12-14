/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.repository.DeviceLibraryRepository
import com.frikimusic.data.repository.UserProfileRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.data.repository.YouTubeSyncRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep { INTRO, WELCOME, NAME }

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val spotifyRepository: SpotifyRepository,
    private val youTubeSyncRepository: YouTubeSyncRepository,
    private val deviceLibraryRepository: DeviceLibraryRepository,
) : ViewModel() {

    val deviceFolderPath: StateFlow<String?> = deviceLibraryRepository.folderPath

    fun onDeviceFolderPicked(treeUri: Uri) {
        deviceLibraryRepository.setFolderFromTree(treeUri)
    }


    private val _step = MutableStateFlow(OnboardingStep.INTRO)
    val step: StateFlow<OnboardingStep> = _step.asStateFlow()
    val spotifyConnected: StateFlow<Boolean> = spotifyRepository.authenticated
    private val _youTubeConnected = MutableStateFlow(youTubeSyncRepository.isSignedIn())
    val youTubeConnected: StateFlow<Boolean> = _youTubeConnected.asStateFlow()

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

     
     
    private val _isFinishing = MutableStateFlow(false)
    val isFinishing: StateFlow<Boolean> = _isFinishing.asStateFlow()

    init {
        viewModelScope.launch { spotifyRepository.restoreSession() }
    }

    fun continueFromIntro() {
        _step.value = OnboardingStep.WELCOME
    }

    fun continueFromWelcome() {
        _step.value = OnboardingStep.NAME
    }

    fun onYouTubeLoginResult() {
        _youTubeConnected.value = youTubeSyncRepository.isSignedIn()
    }

    fun updateName(value: String) {
        _name.value = value
    }

    fun confirmName(onDone: () -> Unit) {
        val trimmed = _name.value.trim()
        if (trimmed.isEmpty() || _isFinishing.value) return
        _isFinishing.value = true
        userProfileRepository.setUserName(trimmed)
        userProfileRepository.completeOnboarding()
        onDone()
    }
}
