/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.remote.lyrics.LyricsProviderActivation
import com.frikimusic.data.remote.lyrics.LyricsProviderId
import com.frikimusic.data.remote.lyrics.LyricsProviderOrdering
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

 










@Singleton
class LyricsProviderSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("lyrics_provider_settings", Context.MODE_PRIVATE)

    private val _enabledById: MutableStateFlow<Map<LyricsProviderId, Boolean>> = MutableStateFlow(loadEnabledMap())
    val enabledById: StateFlow<Map<LyricsProviderId, Boolean>> = _enabledById.asStateFlow()

    private val _priorityOrder: MutableStateFlow<List<LyricsProviderId>> = MutableStateFlow(loadPriorityOrder())
    val priorityOrder: StateFlow<List<LyricsProviderId>> = _priorityOrder.asStateFlow()

    private val _removedIds: MutableStateFlow<Set<LyricsProviderId>> = MutableStateFlow(loadRemoved())
    val removedIds: StateFlow<Set<LyricsProviderId>> = _removedIds.asStateFlow()

    private val _enabledOrdered = MutableStateFlow(
        computeEnabledOrdered(_priorityOrder.value, _enabledById.value, _removedIds.value),
    )
    val enabledProvidersOrdered: StateFlow<List<LyricsProviderId>> = _enabledOrdered.asStateFlow()

    fun isEnabled(id: LyricsProviderId): Boolean = _enabledById.value[id] ?: id.defaultEnabled

    fun setEnabled(id: LyricsProviderId, enabled: Boolean): Boolean {
        val current = _enabledById.value
        if (!enabled && !LyricsProviderActivation.canDeactivate(current, _removedIds.value, id)) {
            return false
        }
        val updated = current.toMutableMap().apply { put(id, enabled) }
        _enabledById.value = updated
        preferences.edit().putBoolean(id.preferenceKey, enabled).apply()
        refreshEnabledOrdered()
        return true
    }

    fun remove(id: LyricsProviderId): Boolean {
        val removed = _removedIds.value
        if (id in removed) return true
        if (!LyricsProviderActivation.canDeactivate(_enabledById.value, removed, id)) return false
        _removedIds.value = removed + id
        persistRemoved()
        refreshEnabledOrdered()
        return true
    }

    fun restore(id: LyricsProviderId) {
        val removed = _removedIds.value
        if (id !in removed) return
        _removedIds.value = removed - id
        persistRemoved()
        setEnabled(id, true)
        refreshEnabledOrdered()
    }

    fun setPriorityOrder(order: List<LyricsProviderId>) {
        val complete = LyricsProviderOrdering.complete(order)
        _priorityOrder.value = complete
        preferences.edit().putString(KEY_ORDER, complete.joinToString(",") { it.name }).apply()
        refreshEnabledOrdered()
    }

    fun moveUp(id: LyricsProviderId) = swapWithVisibleNeighbor(id, -1)

    fun moveDown(id: LyricsProviderId) = swapWithVisibleNeighbor(id, 1)

    private fun swapWithVisibleNeighbor(id: LyricsProviderId, offset: Int) {
        val order = _priorityOrder.value
        val visible = order.filter { it !in _removedIds.value }
        val index = visible.indexOf(id)
        if (index < 0) return
        val neighbor = visible.getOrNull(index + offset) ?: return
        val updated = order.toMutableList()
        val a = updated.indexOf(id)
        val b = updated.indexOf(neighbor)
        updated[a] = neighbor
        updated[b] = id
        setPriorityOrder(updated)
    }

    private fun persistRemoved() {
        preferences.edit().putString(KEY_REMOVED, _removedIds.value.joinToString(",") { it.name }).apply()
    }

    private fun refreshEnabledOrdered() {
        _enabledOrdered.value = computeEnabledOrdered(_priorityOrder.value, _enabledById.value, _removedIds.value)
    }

    private fun computeEnabledOrdered(
        order: List<LyricsProviderId>,
        enabledMap: Map<LyricsProviderId, Boolean>,
        removed: Set<LyricsProviderId>,
    ): List<LyricsProviderId> = order.filter { it !in removed && (enabledMap[it] ?: it.defaultEnabled) }

    private fun loadEnabledMap(): Map<LyricsProviderId, Boolean> =
        LyricsProviderId.entries.associateWith { preferences.getBoolean(it.preferenceKey, it.defaultEnabled) }

    private fun loadRemoved(): Set<LyricsProviderId> {
        val saved = preferences.getString(KEY_REMOVED, null)?.split(",")
            ?.mapNotNull { name -> runCatching { LyricsProviderId.valueOf(name) }.getOrNull() }
            ?.toSet()
            .orEmpty()
        val enabled = loadEnabledMap()
        val stillActive = LyricsProviderId.entries.any { it !in saved && (enabled[it] ?: it.defaultEnabled) }
        return if (stillActive) saved else emptySet()
    }

    private fun loadPriorityOrder(): List<LyricsProviderId> {
        val saved = preferences.getString(KEY_ORDER, null)?.split(",")
            ?.mapNotNull { name -> runCatching { LyricsProviderId.valueOf(name) }.getOrNull() }
            ?.distinct()
            ?: emptyList()
        return saved + LyricsProviderId.DEFAULT_PRIORITY.filterNot { it in saved }
    }

    companion object {
        private const val KEY_ORDER = "LyricsProviderOrder"
        private const val KEY_REMOVED = "LyricsProviderRemoved"
    }
}
