

package com.frikimusic.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import com.frikimusic.canvas.CanvasLog
import com.frikimusic.canvas.CanvasPlaybackRequest
import com.frikimusic.canvas.CanvasPlaybackUseCase
import com.frikimusic.canvas.CanvasVideo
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

    fun setRequest(value: CanvasPlaybackRequest?) {
        request.value = value
    }
}
