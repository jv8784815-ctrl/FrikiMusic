/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import com.frikimusic.data.model.WrappedCountries
import com.frikimusic.data.repository.ArtistCountryRepository
import kotlinx.coroutines.Job
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.frikimusic.data.model.*
import com.frikimusic.data.repository.ArtistGenreRepository
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.SongYearRepository
import com.frikimusic.data.repository.YearLedgerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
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
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@HiltViewModel
class WrappedViewModel @Inject constructor(
    private val repository: WrappedRepository,
    private val artistCountries: ArtistCountryRepository,
    val preview: WrappedSongPreview,
    private val ledger: YearLedgerRepository,
    private val genres: ArtistGenreRepository,
    private val photos: ArtistPhotoRepository,
    private val songYears: SongYearRepository,
    @ApplicationContext context: Context,
) : ViewModel() {

    private val _wrapped = MutableStateFlow<WrappedData?>(null)
    val wrapped: StateFlow<WrappedData?> = _wrapped.asStateFlow()

    private val _months = MutableStateFlow<List<String>>(emptyList())
    val months: StateFlow<List<String>> = _months.asStateFlow()

    private val _countries = MutableStateFlow<WrappedCountries?>(null)
    val countries: StateFlow<WrappedCountries?> = _countries.asStateFlow()

    private var countriesJob: Job? = null
    private var checkedThisSession = false

    private val yearPrefs = context.getSharedPreferences("wrapped_year", Context.MODE_PRIVATE)
    private val _year = MutableStateFlow<YearData?>(null)
    val year: StateFlow<YearData?> = _year.asStateFlow()

    private fun wrappedYear(): Int = LocalDate.now().let { if (it.monthValue == 1) it.year - 1 else it.year }

    private fun yearAvailable(): Boolean = LocalDate.now().monthValue == 12

    private fun viewableMonths(): List<String> {
        val allowed = setOf(repository.currentKey(), repository.previousKey())
        return repository.availableMonths().filter { it in allowed && !it.endsWith("-12") }
    }

    fun openYear(test: Boolean = false) {
        if (!test && !yearAvailable()) return
        viewModelScope.launch { loadYear(test) }
    }

    private suspend fun loadYear(test: Boolean): Boolean {
        val y = wrappedYear()
        val real = withContext(Dispatchers.Default) { buildYear(y, ledger.months(y)) }
        val data = real?.takeIf { test || it.plays >= 10 } ?: if (test) sampleYear(y) else return false
        _year.value = withContext(Dispatchers.IO) { enrich(data).copy(isTest = test) }
        return true
    }

    private suspend fun enrich(data: YearData): YearData {
        val artists = data.topArtists.map { it.copy(thumb = photos.cachedPhoto(it.title) ?: it.thumb) }
        data.topArtists.take(5).forEach { photos.ensurePhoto(it.title) }
        val found = runCatching { genres.genresFor(data.topArtists.map { it.title }) }.getOrDefault(emptyMap())
        val totals = data.topArtists.mapNotNull { a -> found[a.title]?.let { it to a.seconds } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val sum = totals.values.sum().coerceAtLeast(1L)
        val top = totals.entries.sortedByDescending { it.value }.take(4)
            .map { WrappedGenre(it.key, it.value, (it.value * 100 / sum).toInt()) }
        val years = withTimeoutOrNull(6_000) {
            runCatching { songYears.yearsFor(data.ageSongs) }.getOrDefault(emptyMap())
        } ?: emptyMap()
        val age = guessAge(data.ageSongs, years, data.year)
        return data.copy(topArtists = artists, genres = top, age = age)
    }

    private fun sampleYear(y: Int): YearData {
        val start = LocalDate.of(y, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant()
        val months = (1..12).map { m ->
            MonthLedger(m).also { ledger ->
                repeat(30 + (m * 17) % 40) { i ->
                    val n = if (i % 3 == 0) 1 else (i + m) % 9 + 1
                    val at = start.plusSeconds(((m - 1) * 30L + i % 27) * 86_400L + 72_000L)
                    ledger.add(PlayEvent("demo_$n", "Canción de ejemplo $n", "Artista $n", "", null, 200, at.toEpochMilli(), 190), ZoneId.systemDefault())
                }
            }
        }
        return buildYear(y, months)!!
    }

    fun dismissYear() {
        _year.value = null
    }

    init {
        viewModelScope.launch {
            delay(8_000)
            runCatching { preview.prefetchIfDue() }
            runCatching {
                val names = withContext(Dispatchers.Default) {
                    viewableMonths()
                        .mapNotNull { repository.load(it) }
                        .flatMap { repository.artistNames(it) }
                }
                artistCountries.prefetch(names)
            }
        }
    }

    fun checkAutoTrigger() {
        if (checkedThisSession) return
        checkedThisSession = true
        viewModelScope.launch {
            val today = LocalDate.now()
            val yearKey = "shown_${today.year}"
            if (yearAvailable() && !yearPrefs.getBoolean(yearKey, false) && loadYear(test = false)) {
                yearPrefs.edit().putBoolean(yearKey, true).apply()
                return@launch
            }
            val data = withContext(Dispatchers.Default) {
                val key = repository.pendingPromptKey() ?: return@withContext null
                val loaded = repository.load(key)
                repository.markPrompted(key)
                loaded
            }
            if (data != null) show(withContext(Dispatchers.IO) { repository.withGenres(data) })
        }
    }

    fun refreshMonths() {
        viewModelScope.launch {
            _months.value = withContext(Dispatchers.Default) { viewableMonths() }
        }
    }

    fun open(key: String) {
        viewModelScope.launch {
            val data = withContext(Dispatchers.Default) { repository.load(key) }
            if (data != null) show(withContext(Dispatchers.IO) { repository.withGenres(data) })
        }
    }

    fun openDemo() {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { repository.demoWithGenres() }
            show(data)
        }
    }

    private fun show(data: WrappedData) {
        countriesJob?.cancel()
        val names = repository.artistNames(data)
        _countries.value = WrappedCountries(emptyList(), 0, names.size, 0)
        _wrapped.value = data
        countriesJob = viewModelScope.launch {
            artistCountries.resolve(names).collect { _countries.value = it }
        }
    }

    fun dismiss() {
        countriesJob?.cancel()
        _wrapped.value = null
        _countries.value = null
    }
}
