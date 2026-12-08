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

/** Datos de la tarjeta "Acerca del artista" del reproductor. */
data class ArtistAbout(
    val name: String,
    val imageUrl: String?,
    val biography: String?,
    val sourceLabel: String?,
)

/**
 * Carga solo lo necesario para la tarjeta (foto + biografía), sin traer canciones ni álbumes
 * como hace ArtistViewModel.
 */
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

        // La foto puede llegar más tarde (se descarga en segundo plano).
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
                        // Si aún no hay foto propia, usa la de la biografía.
                        imageUrl = current.imageUrl ?: bio.imageUrl,
                        biography = bio.description.takeIf { it.isNotBlank() },
                        sourceLabel = bio.sourceLabel,
                    )
                } else current
            }
        }
    }

    /** "Artista A, Artista B" / "A & B" / "A feat. B" -> "Artista A". */
    private fun primaryArtist(raw: String): String =
        raw.split(SEPARATOR).firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    private companion object {
        val SEPARATOR = Regex("\\s*(?:,|&|/|\\bfeat\\.?\\b|\\bft\\.?\\b|\\by\\b)\\s*", RegexOption.IGNORE_CASE)
    }
}
