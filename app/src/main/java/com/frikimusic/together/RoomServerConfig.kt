/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.together

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomServerConfig @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("room_relay", Context.MODE_PRIVATE)

    private val _serverUrl = MutableStateFlow(
        preferences.getString(KEY_SERVER_URL, null) ?: DEFAULT_SERVER_URL
    )
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    fun setServerUrl(url: String) {
        val trimmed = url.trim().ifBlank { DEFAULT_SERVER_URL }
        _serverUrl.value = trimmed
        preferences.edit().putString(KEY_SERVER_URL, trimmed).apply()
    }

    fun resetServerUrl() {
        setServerUrl(DEFAULT_SERVER_URL)
    }

    fun saveSession(sessionToken: String, roomCode: String, isHost: Boolean, username: String) {
        preferences.edit()
            .putString(KEY_SESSION_TOKEN, sessionToken)
            .putString(KEY_ROOM_CODE, roomCode)
            .putBoolean(KEY_IS_HOST, isHost)
            .putString(KEY_USERNAME, username)
            .putLong(KEY_SESSION_TIMESTAMP, System.currentTimeMillis())
            .apply()
    }

    fun loadSession(): SavedRoomSession? {
        val token = preferences.getString(KEY_SESSION_TOKEN, null) ?: return null
        val roomCode = preferences.getString(KEY_ROOM_CODE, null) ?: return null
        val savedAt = preferences.getLong(KEY_SESSION_TIMESTAMP, 0L)
        if (System.currentTimeMillis() - savedAt > SESSION_TTL_MS) {
            clearSession()
            return null
        }
        return SavedRoomSession(
            sessionToken = token,
            roomCode = roomCode,
            isHost = preferences.getBoolean(KEY_IS_HOST, false),
            username = preferences.getString(KEY_USERNAME, null) ?: "Yo",
        )
    }

    fun clearSession() {
        preferences.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_ROOM_CODE)
            .remove(KEY_IS_HOST)
            .remove(KEY_USERNAME)
            .remove(KEY_SESSION_TIMESTAMP)
            .apply()
    }

    fun lastUsername(): String? = preferences.getString(KEY_USERNAME, null)

    fun saveUsername(username: String) {
        preferences.edit().putString(KEY_USERNAME, username).apply()
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_ROOM_CODE = "room_code"
        private const val KEY_IS_HOST = "is_host"
        private const val KEY_USERNAME = "username"
        private const val KEY_SESSION_TIMESTAMP = "session_timestamp"
        private const val SESSION_TTL_MS = 6 * 60 * 60 * 1000L

        const val DEFAULT_SERVER_URL = "wss://frikimusic-room-relay.onrender.com/ws"
    }
}

data class SavedRoomSession(
    val sessionToken: String,
    val roomCode: String,
    val isHost: Boolean,
    val username: String,
)
