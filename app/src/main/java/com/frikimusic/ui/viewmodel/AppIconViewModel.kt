/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.repository.AppIcon
import com.frikimusic.data.repository.AppIconRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AppIconViewModel @Inject constructor(
    private val repository: AppIconRepository,
) : ViewModel() {

    val currentIcon = repository.currentIconFlow
    val allIcons = AppIcon.entries.toList()

    fun selectIcon(icon: AppIcon) {
        repository.selectIcon(icon)
    }
}
