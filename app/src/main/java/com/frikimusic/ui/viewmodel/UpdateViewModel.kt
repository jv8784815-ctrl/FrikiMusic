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
import com.frikimusic.BuildConfig
import com.frikimusic.data.repository.PlayHistoryRepository
import com.frikimusic.data.repository.UpdateInfo
import com.frikimusic.data.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateRepository: UpdateRepository,
    private val playHistoryRepository: PlayHistoryRepository,
) : ViewModel() {

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo = _updateInfo.asStateFlow()

    private var checked = false

    val lastPlayedThumbnailUrl: String?
        get() = playHistoryRepository.events.value.firstOrNull()?.thumbnailUrl

    fun checkForUpdateOnce() {
        if (checked) return
        checked = true
        viewModelScope.launch {
            _updateInfo.value = updateRepository.checkForUpdate(BuildConfig.VERSION_NAME)
        }
    }

    fun dismiss() {
        _updateInfo.value = null
    }
}
