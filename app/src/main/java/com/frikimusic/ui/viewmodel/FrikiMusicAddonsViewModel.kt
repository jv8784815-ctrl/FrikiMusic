package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.repository.FrikiMusicAddon
import com.frikimusic.data.repository.FrikiMusicCatalogAddon
import com.frikimusic.data.repository.FrikiMusicAddonRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

@HiltViewModel
class FrikiMusicAddonsViewModel @Inject constructor(
    private val repository: FrikiMusicAddonRepository,
) : ViewModel() {
    val addons: StateFlow<List<FrikiMusicAddon>> = repository.addons

    private val _catalog = MutableStateFlow<List<FrikiMusicCatalogAddon>>(emptyList())
    val catalog: StateFlow<List<FrikiMusicCatalogAddon>> = _catalog.asStateFlow()

    private val _isLoadingCatalog = MutableStateFlow(false)
    val isLoadingCatalog: StateFlow<Boolean> = _isLoadingCatalog.asStateFlow()

    private val _isAdding = MutableStateFlow(false)
    val isAdding: StateFlow<Boolean> = _isAdding.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            _catalog.value = repository.cachedCatalog()
            loadCatalog()
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch { loadCatalog() }
    }

    private suspend fun loadCatalog() {
        if (_isLoadingCatalog.value) return
        _isLoadingCatalog.value = true
        try {
            repository.fetchCatalog()
                .onSuccess { _catalog.value = it }
                .onFailure {
                    _message.value = if (_catalog.value.isEmpty()) {
                        "Catálogo: ${it.message ?: "no disponible"}"
                    } else {
                        "Sin conexión con el catálogo. Se muestra la última copia guardada."
                    }
                }
        } finally {
            _isLoadingCatalog.value = false
        }
    }

    fun installCatalogAddon(addon: FrikiMusicCatalogAddon) {
        if (!addon.installable) {
            _message.value = "Los addons de tipo «${addon.category}» todavía no están disponibles."
            return
        }
        addAddon(addon.baseUrl, addon.id)
    }

    fun addAddon(url: String, expectedId: String? = null) {
        if (_isAdding.value) return
        viewModelScope.launch {
            _isAdding.value = true
            _message.value = null
            try {
                val result = repository.addAddon(url, expectedId)
                _message.value = result.message
            } finally {
                _isAdding.value = false
            }
        }
    }

    fun setEnabled(id: String, enabled: Boolean) = repository.setEnabled(id, enabled)
    fun setQuality(id: String, quality: String) = repository.setQuality(id, quality)
    fun remove(id: String) = repository.remove(id)
    fun clearMessage() { _message.value = null }
}
