/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

 




object LyricsProviderActivation {

    fun canDeactivate(
        enabledMap: Map<LyricsProviderId, Boolean>,
        removed: Set<LyricsProviderId>,
        target: LyricsProviderId,
    ): Boolean {
        val active = LyricsProviderId.entries.filter { it !in removed && (enabledMap[it] ?: it.defaultEnabled) }
        if (target !in active) return true
        return active.size > 1
    }

     




    fun canDisable(enabledMap: Map<LyricsProviderId, Boolean>, target: LyricsProviderId): Boolean {
        val wasActive = enabledMap[target] ?: target.defaultEnabled
        if (!wasActive) return true  
        val activeCount = LyricsProviderId.entries.count { enabledMap[it] ?: it.defaultEnabled }
        return activeCount > 1
    }
}

 
object LyricsProviderOrdering {

     
    fun complete(order: List<LyricsProviderId>): List<LyricsProviderId> {
        val known = order.filter { it in LyricsProviderId.entries }.distinct()
        val missing = LyricsProviderId.entries.filterNot { it in known }
        return known + missing
    }

    fun moveUp(order: List<LyricsProviderId>, id: LyricsProviderId): List<LyricsProviderId> {
        val list = order.toMutableList()
        val index = list.indexOf(id)
        if (index > 0) {
            val previous = list[index - 1]
            list[index - 1] = id
            list[index] = previous
        }
        return list
    }

    fun moveDown(order: List<LyricsProviderId>, id: LyricsProviderId): List<LyricsProviderId> {
        val list = order.toMutableList()
        val index = list.indexOf(id)
        if (index in 0 until list.lastIndex) {
            val next = list[index + 1]
            list[index + 1] = id
            list[index] = next
        }
        return list
    }
}
