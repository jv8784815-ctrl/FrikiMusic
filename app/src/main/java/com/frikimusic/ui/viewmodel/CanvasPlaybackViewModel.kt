/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */



package com.frikimusic.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.frikimusic.canvas.CanvasLog
import com.frikimusic.canvas.CanvasPlaybackRequest
import com.frikimusic.canvas.CanvasPlaybackUseCase
import com.frikimusic.canvas.CanvasVideo
import com.frikimusic.player.QueueManager
import java.util.Locale
import javax.inject.Inject

@Immutable
sealed interface CanvasPlaybackState {
    data object Loading : CanvasPlaybackState
    data class Success(val request: CanvasPlaybackRequest, val video: CanvasVideo) : CanvasPlaybackState
    data object Empty : CanvasPlaybackState
    data class Error(val message: String) : CanvasPlaybackState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CanvasPlaybackViewModel @Inject constructor(
    private val useCase: CanvasPlaybackUseCase,
    private val queueManager: QueueManager,
) : ViewModel() {
    private val request = MutableStateFlow<CanvasPlaybackRequest?>(null)
    val state: StateFlow<CanvasPlaybackState> = combine(
        request,
        useCase.policy,
        useCase.revision,
        useCase.spotifyConnected,
    ) { currentRequest, policy, _, _ -> currentRequest to policy }
        .flatMapLatest { (currentRequest, policy) ->
            flow {
                if (currentRequest == null || !policy.ready || !policy.configuration.enabled) {
                    emit(CanvasPlaybackState.Empty)
                    return@flow
                }

                emit(CanvasPlaybackState.Loading)
                val result = try {
                    useCase.load(currentRequest, policy)?.let { video ->
                        CanvasPlaybackState.Success(currentRequest, video)
                    } ?: CanvasPlaybackState.Empty
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    CanvasLog.w(failure, "Canvas artwork resolution failed")
                    CanvasPlaybackState.Error("No se pudo obtener el Canvas")
                }
                emit(result)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CanvasPlaybackState.Empty)

    private val storefront = Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"

    private val nextRequest: Flow<CanvasPlaybackRequest?> = combine(
        queueManager.queue,
        queueManager.currentIndex,
        queueManager.repeatMode,
        queueManager.skipPlayed,
    ) { _, _, _, _ -> queueManager.peekNext() }
        .map { song ->
            song?.let { CanvasPlaybackRequest(it.id, it.title, it.artist, storefront, requireVertical = false) }
        }
        .distinctUntilChanged()

    val nextVideo: StateFlow<CanvasVideo?> = combine(
        nextRequest,
        useCase.policy,
        useCase.revision,
        useCase.spotifyConnected,
    ) { next, policy, _, _ -> next to policy }
        .flatMapLatest { (next, policy) ->
            flow {
                if (next == null || !policy.ready || !policy.configuration.enabled) {
                    emit(null)
                    return@flow
                }
                emit(
                    try {
                        useCase.load(next, policy)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        CanvasLog.w(failure, "Canvas preload failed")
                        null
                    },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setRequest(value: CanvasPlaybackRequest?) {
        request.value = value
    }
}
