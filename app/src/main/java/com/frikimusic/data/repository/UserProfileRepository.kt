/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

 



@Singleton
class UserProfileRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _userName = MutableStateFlow(preferences.getString(KEY_NAME, null))
    val userName: StateFlow<String?> = _userName.asStateFlow()

    private val _favoriteArtists = MutableStateFlow(loadFavoriteArtists())
    val favoriteArtists: StateFlow<Set<String>> = _favoriteArtists.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(preferences.getBoolean(KEY_ONBOARDING_DONE, false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    init {
        if (!preferences.contains(KEY_TUTORIAL_DONE)) {
            preferences.edit().putBoolean(KEY_TUTORIAL_DONE, _onboardingCompleted.value).apply()
        }
    }

    private val _tutorialCompleted = MutableStateFlow(preferences.getBoolean(KEY_TUTORIAL_DONE, true))
    val tutorialCompleted: StateFlow<Boolean> = _tutorialCompleted.asStateFlow()

    fun completeTutorial() {
        preferences.edit().putBoolean(KEY_TUTORIAL_DONE, true).apply()
        _tutorialCompleted.value = true
    }

    fun setUserName(name: String) {
        val trimmed = name.trim()
        preferences.edit().putString(KEY_NAME, trimmed).apply()
        _userName.value = trimmed
    }

    fun setFavoriteArtists(artists: Set<String>) {
        preferences.edit().putStringSet(KEY_ARTISTS, artists).apply()
        _favoriteArtists.value = artists
    }

    fun completeOnboarding() {
        preferences.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
        _onboardingCompleted.value = true
    }

    private fun loadFavoriteArtists(): Set<String> =
        preferences.getStringSet(KEY_ARTISTS, emptySet())?.toSet() ?: emptySet()

    private companion object {
        const val PREFS_NAME = "user_profile"
        const val KEY_NAME = "user_name"
        const val KEY_ARTISTS = "favorite_artists"
        const val KEY_ONBOARDING_DONE = "onboarding_completed"
        const val KEY_TUTORIAL_DONE = "tutorial_completed"
    }
}
