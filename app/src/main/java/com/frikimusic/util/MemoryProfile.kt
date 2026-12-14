/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.util

import android.app.ActivityManager
import android.content.Context

 






object MemoryProfile {

    enum class Tier { LOW, MID, HIGH }

    @Volatile
    var tier: Tier = Tier.MID
        private set

    @Volatile
    private var memoryClassMb: Int = 192

    @Volatile
    private var initialized = false

    val isLow: Boolean get() = tier == Tier.LOW

     
    fun init(context: Context) {
        if (initialized) return
        val manager = context.applicationContext
            .getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val info = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
        val totalMb = info.totalMem / BYTES_PER_MB
        memoryClassMb = manager.memoryClass
        tier = when {
            manager.isLowRamDevice || totalMb <= LOW_TOTAL_MB || memoryClassMb <= LOW_HEAP_MB -> Tier.LOW
            totalMb <= MID_TOTAL_MB -> Tier.MID
            else -> Tier.HIGH
        }
        initialized = true
    }

     



    fun imageMemoryCacheBytes(): Long =
        (memoryClassMb * BYTES_PER_MB / 10).coerceIn(6L * BYTES_PER_MB, 16L * BYTES_PER_MB)

    private const val BYTES_PER_MB = 1024L * 1024L
    private const val LOW_TOTAL_MB = 3_072L
    private const val MID_TOTAL_MB = 6_144L
    private const val LOW_HEAP_MB = 128
}
