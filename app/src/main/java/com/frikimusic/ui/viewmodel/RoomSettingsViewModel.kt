/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.together.RoomManager
import com.frikimusic.together.RoomServerConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class RoomSettingsViewModel @Inject constructor(
    private val roomManager: RoomManager,
    private val serverConfig: RoomServerConfig,
) : ViewModel() {

    val state = roomManager.state
    val serverUrl = serverConfig.serverUrl

    val savedUsername: String
        get() = serverConfig.lastUsername().orEmpty()

    init {
        roomManager.tryResumeSavedSession()
    }

    fun createRoom(username: String) = roomManager.createRoom(username)

    fun joinRoom(roomCode: String, username: String) = roomManager.joinRoom(roomCode, username)

    fun leaveRoom() = roomManager.leaveRoom()

    fun approveJoin(userId: String) = roomManager.approveJoin(userId)

    fun rejectJoin(userId: String) = roomManager.rejectJoin(userId)

    fun kickUser(userId: String) = roomManager.kickUser(userId)

    fun setAllowParticipantControl(allow: Boolean) = roomManager.setAllowParticipantControl(allow)

    fun sendChat(message: String) = roomManager.sendChat(message)

    fun setServerUrl(url: String) = serverConfig.setServerUrl(url)

    fun resetServerUrl() = serverConfig.resetServerUrl()

    fun clearError() = roomManager.clearError()
}
