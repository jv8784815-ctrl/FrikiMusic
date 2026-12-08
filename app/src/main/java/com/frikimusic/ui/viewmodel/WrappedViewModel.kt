package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.WrappedData
import com.frikimusic.data.repository.WrappedRepository
import com.frikimusic.data.repository.WrappedSongPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class WrappedViewModel @Inject constructor(
    private val repository: WrappedRepository,
    val preview: WrappedSongPreview,
) : ViewModel() {

    private val _wrapped = MutableStateFlow<WrappedData?>(null)
    val wrapped: StateFlow<WrappedData?> = _wrapped.asStateFlow()

    private val _months = MutableStateFlow<List<String>>(emptyList())
    val months: StateFlow<List<String>> = _months.asStateFlow()

    private var checkedThisSession = false

    init {
        // Último día del mes: se guarda la canción más escuchada para que el Wrapped
        // del día siguiente la tenga lista al instante.
        viewModelScope.launch {
            delay(8_000)
            runCatching { preview.prefetchIfDue() }
        }
    }

    fun checkAutoTrigger() {
        if (checkedThisSession) return
        checkedThisSession = true
        viewModelScope.launch {
            val data = withContext(Dispatchers.Default) {
                val key = repository.pendingPromptKey() ?: return@withContext null
                val loaded = repository.load(key)
                repository.markPrompted(key)
                loaded
            }
            if (data != null) _wrapped.value = data
        }
    }

    fun refreshMonths() {
        viewModelScope.launch {
            _months.value = withContext(Dispatchers.Default) { repository.availableMonths() }
        }
    }

    fun open(key: String) {
        viewModelScope.launch {
            val data = withContext(Dispatchers.Default) { repository.load(key) }
            if (data != null) _wrapped.value = data
        }
    }

    fun openDemo() {
        viewModelScope.launch {
            val data = withContext(Dispatchers.Default) { repository.demo() }
            _wrapped.value = data
        }
    }

    fun dismiss() {
        _wrapped.value = null
    }
}
