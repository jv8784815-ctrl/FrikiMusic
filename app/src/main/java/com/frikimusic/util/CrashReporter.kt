/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.util

import android.content.Context
import android.os.Build
import com.frikimusic.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object CrashReporter {
    private const val FILE_NAME = "last_crash.txt"
    private const val DEVICE_PREFS = "friki_social_device"
    private const val KEY_SOCIAL_OPEN = "social_open_marker"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val header = "FrikiMusic ${BuildConfig.VERSION_NAME} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) | " +
                    "${Build.MANUFACTURER} ${Build.MODEL} | hilo ${thread.name}\n\n"
                File(app.filesDir, FILE_NAME).writeText((header + trace).take(16_000))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = runCatching {
        File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    fun markSocialOpen(context: Context, open: Boolean) {
        runCatching {
            context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SOCIAL_OPEN, open).commit()
        }
    }

    fun recoverFromUncleanSocialExit(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_SOCIAL_OPEN, false)) {
                prefs.edit()
                    .putBoolean(KEY_SOCIAL_OPEN, false)
                    .putString("avatar_shape", "circle")
                    .putBoolean("avatar_shape_pending", true)
                    .apply()
            }
        }
    }
}
