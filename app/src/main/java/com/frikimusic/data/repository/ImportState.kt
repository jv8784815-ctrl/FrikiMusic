/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

 
sealed interface ImportState {
    data object Idle : ImportState
    data object Syncing : ImportState
    data class Done(val playlists: Int, val songs: Int) : ImportState
    data class Failed(val message: String) : ImportState
}
