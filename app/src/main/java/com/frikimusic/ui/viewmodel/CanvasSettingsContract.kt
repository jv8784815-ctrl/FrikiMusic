/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.frikimusic.canvas.CanvasConfiguration
import com.frikimusic.canvas.CanvasHealthStatus
import com.frikimusic.canvas.CanvasSource

@Immutable
sealed interface CanvasSettingsState {
    data object Loading : CanvasSettingsState
    data class Success(val model: CanvasSettingsUiModel) : CanvasSettingsState
    data object Empty : CanvasSettingsState
    data class Error(val message: String) : CanvasSettingsState
}

@Immutable
data class CanvasCacheOption(val limitMb: Int, val formattedSize: String)

@Immutable
data class CanvasCacheOptions(val values: List<CanvasCacheOption>)

@Immutable
data class CanvasSettingsUiModel(
    val configuration: CanvasConfiguration,
    val health: CanvasHealthStatus,
    val canRefreshHealth: Boolean,
    val cacheSize: String,
    val cacheLimit: String,
    val cacheProgress: Float,
    val cacheOptions: CanvasCacheOptions,
    val dialog: CanvasSettingsDialog?,
    val busy: Boolean,
)

enum class CanvasSettingsDialog { CACHE_LIMIT, CLEAR_CACHE }

sealed interface CanvasSettingsAction {
    data class SetEnabled(val enabled: Boolean) : CanvasSettingsAction
    data class SelectSource(val source: CanvasSource) : CanvasSettingsAction
    data class SetWifiOnly(val wifiOnly: Boolean) : CanvasSettingsAction
    data class SetCacheLimit(val limitMb: Int) : CanvasSettingsAction
    data object ShowCacheLimit : CanvasSettingsAction
    data object ShowClearCache : CanvasSettingsAction
    data object DismissDialog : CanvasSettingsAction
    data object ClearCache : CanvasSettingsAction
    data object RefreshHealth : CanvasSettingsAction
    data object Retry : CanvasSettingsAction
}
