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
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.WikipediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ArtistAbout(
    val name: String,
    val imageUrl: String?,
    val biography: String?,
    val sourceLabel: String?,
)

@HiltViewModel
class ArtistAboutViewModel @Inject constructor(
    private val wikipediaRepository: WikipediaRepository,
    private val artistPhotoRepository: ArtistPhotoRepository,
) : ViewModel() {

    private val _about = MutableStateFlow<ArtistAbout?>(null)
    val about: StateFlow<ArtistAbout?> = _about.asStateFlow()

    private var loadedFor = ""
    private var loadJob: Job? = null
    private var photoJob: Job? = null

    fun load(songArtist: String) {
        val name = primaryArtist(songArtist)
        if (name.isBlank() || name == loadedFor) return
        loadedFor = name
        loadJob?.cancel()
        photoJob?.cancel()

        _about.value = ArtistAbout(
            name = name,
            imageUrl = artistPhotoRepository.cachedPhoto(name),
            biography = null,
            sourceLabel = null,
        )

        photoJob = viewModelScope.launch {
            artistPhotoRepository.ensurePhoto(name)
            val key = name.trim().lowercase()
            artistPhotoRepository.photos.collect { photos ->
                photos[key]?.let { photo ->
                    _about.update { current ->
                        if (current != null && current.name == name) current.copy(imageUrl = photo) else current
                    }
                }
            }
        }

        loadJob = viewModelScope.launch {
            val bio = try {
                wikipediaRepository.artistBiography(name)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (bio == null) return@launch
            _about.update { current ->
                if (current != null && current.name == name) {
                    current.copy(
                        imageUrl = current.imageUrl ?: bio.imageUrl,
                        biography = bio.description.takeIf { it.isNotBlank() },
                        sourceLabel = bio.sourceLabel,
                    )
                } else current
            }
        }
    }

    private fun primaryArtist(raw: String): String =
        raw.split(SEPARATOR).firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    private companion object {
        val SEPARATOR = Regex("\\s*(?:,|&|/|\\bfeat\\.?\\b|\\bft\\.?\\b|\\by\\b)\\s*", RegexOption.IGNORE_CASE)
    }
}
