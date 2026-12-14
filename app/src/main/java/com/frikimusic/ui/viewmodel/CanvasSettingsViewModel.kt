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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.frikimusic.canvas.CanvasSettingsUseCases
import com.frikimusic.canvas.CanvasLog
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CanvasSettingsViewModel @Inject constructor(
    private val useCases: CanvasSettingsUseCases,
) : ViewModel() {
    private data class Controls(
        val dialog: CanvasSettingsDialog? = null,
        val busy: Boolean = false,
        val error: String? = null,
    )

    private val controls = MutableStateFlow(Controls())
    private val refresh = MutableStateFlow(0L)
    private var actionJob: Job? = null
    private val options = CanvasCacheOptions(CanvasSettingsUseCases.CACHE_LIMITS.map { limit ->
        CanvasCacheOption(limit, formatFileSize(limit.coerceAtLeast(0) * 1024L * 1024L))
    })
    private val health = useCases.policy
        .map { it.copy(configuration = it.configuration.copy(cacheLimitMb = 0)) }
        .distinctUntilChanged()
        .combine(useCases.spotifyConnected) { policy, connected -> policy to connected }
        .transformLatest { (policy, connected) ->
            emit(useCases.pendingHealth(policy, connected))
            emit(useCases.checkHealth(policy, connected))
        }
    private val cacheBytes = flow {
        while (currentCoroutineContext().isActive) {
            emit(useCases.cacheBytes())
            delay(2_000)
        }
    }

    val state = refresh.flatMapLatest {
        combine(useCases.policy, health, cacheBytes, controls) { policy, health, bytes, controls ->
            when {
                controls.error != null -> CanvasSettingsState.Error(controls.error)
                policy.configurationError -> CanvasSettingsState.Error(CANVAS_LOAD_FAILED)
                !policy.ready -> CanvasSettingsState.Loading
                else -> {
                    val limit = policy.configuration.cacheLimitMb * 1024L * 1024L
                    CanvasSettingsState.Success(
                        CanvasSettingsUiModel(
                            configuration = policy.configuration,
                            health = health,
                            canRefreshHealth = policy.networkAllowed && !health.checking,
                            cacheSize = formatFileSize(bytes),
                            cacheLimit = formatFileSize(limit.coerceAtLeast(0)),
                            cacheProgress = if (limit > 0) (bytes.toDouble() / limit).toFloat().coerceIn(0f, 1f) else 0f,
                            cacheOptions = options,
                            dialog = controls.dialog,
                            busy = controls.busy,
                        ),
                    )
                }
            }
        }.catch { error ->
            if (error is CancellationException) throw error
            CanvasLog.e(error, "Failed to observe canvas settings")
            emit(CanvasSettingsState.Error(CANVAS_LOAD_FAILED))
    }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CanvasSettingsState.Loading)

    fun onAction(action: CanvasSettingsAction) {
        when (action) {
            CanvasSettingsAction.DismissDialog -> controls.update { it.copy(dialog = null) }
            CanvasSettingsAction.ShowCacheLimit -> controls.update { it.copy(dialog = CanvasSettingsDialog.CACHE_LIMIT) }
            CanvasSettingsAction.ShowClearCache -> controls.update { it.copy(dialog = CanvasSettingsDialog.CLEAR_CACHE) }
            CanvasSettingsAction.RefreshHealth -> {
                if ((state.value as? CanvasSettingsState.Success)?.model?.canRefreshHealth == true) refresh.update { it + 1 }
            }
            CanvasSettingsAction.Retry -> {
                controls.update { it.copy(error = null) }
                refresh.update { it + 1 }
            }
            else -> update(action)
        }
    }

    private fun update(action: CanvasSettingsAction) {
        if (actionJob?.isActive == true) return
        controls.update { it.copy(busy = true, dialog = null, error = null) }
        actionJob = viewModelScope.launch {
            try {
                when (action) {
                    is CanvasSettingsAction.SetEnabled -> useCases.setEnabled(action.enabled)
                    is CanvasSettingsAction.SelectSource -> useCases.setSource(action.source)
                    is CanvasSettingsAction.SetWifiOnly -> useCases.setWifiOnly(action.wifiOnly)
                    is CanvasSettingsAction.SetCacheLimit -> useCases.setCacheLimit(action.limitMb)
                    CanvasSettingsAction.ClearCache -> useCases.clearCache()
                    else -> Unit
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                CanvasLog.e(error, "Canvas settings action failed")
                controls.update { it.copy(error = CANVAS_UPDATE_FAILED) }
            } finally {
                controls.update { it.copy(busy = false) }
            }
        }
    }
}

private const val CANVAS_LOAD_FAILED = "No se pudo cargar la configuración de Canvas"
private const val CANVAS_UPDATE_FAILED = "No se pudo actualizar la configuración de Canvas"

private fun formatFileSize(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L).toDouble()
    return when {
        value >= 1024.0 * 1024.0 * 1024.0 -> String.format(java.util.Locale.getDefault(), "%.1f GB", value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024.0 * 1024.0 -> String.format(java.util.Locale.getDefault(), "%.1f MB", value / (1024.0 * 1024.0))
        value >= 1024.0 -> String.format(java.util.Locale.getDefault(), "%.0f KB", value / 1024.0)
        else -> "0 MB"
    }
}
