/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback

import android.app.Application
import android.content.Context
import com.frikimusic.ytengine.innertube.YouTube
import com.frikimusic.ytengine.innertube.models.YouTubeLocale
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object YtEngineSession {
    private const val TAG = "YtEngineSession"
    private const val PREFS_NAME = "yt_engine_session"
    private const val KEY_VISITOR_DATA = "visitor_data"

    lateinit var appContext: Context
        private set

    private val visitorMutex = Mutex()

    fun initialize(application: Application) {
        appContext = application.applicationContext

        val locale = Locale.getDefault()
        YouTube.locale =
            YouTubeLocale(
                gl = locale.country.ifBlank { "US" },
                hl = locale.language.ifBlank { "en" },
            )

         
         
    }

    suspend fun ensureVisitorData() {
        if (!YouTube.visitorData.isNullOrBlank()) return
        visitorMutex.withLock {
            if (!YouTube.visitorData.isNullOrBlank()) return
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_VISITOR_DATA, null)?.takeIf { it.isNotBlank() && it != "null" }
            if (saved != null) {
                YouTube.visitorData = saved
                Timber.tag(TAG).d("visitorData restaurado desde el almacenamiento")
                return
            }
            val fresh = YouTube.visitorData().getOrNull()
            if (!fresh.isNullOrBlank()) {
                YouTube.visitorData = fresh
                prefs.edit().putString(KEY_VISITOR_DATA, fresh).apply()
                Timber.tag(TAG).d("visitorData nuevo obtenido de YouTube")
            } else {
                Timber.tag(TAG).w("No se pudo obtener visitorData de YouTube")
            }
        }
    }

    suspend fun rotateVisitorData() {
        visitorMutex.withLock {
            YouTube.visitorData = null
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_VISITOR_DATA).apply()
        }
        ensureVisitorData()
    }
}
