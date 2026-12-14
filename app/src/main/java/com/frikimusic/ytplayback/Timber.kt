/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback

import android.util.Log
import com.frikimusic.BuildConfig

object Timber {
    private const val LOG_TAG = "Frikimusic"

    fun tag(tag: String): Tree = Tree(tag)

    class Tree internal constructor(private val tag: String) {
        fun v(message: String) {
            if (BuildConfig.DEBUG) Log.v(LOG_TAG, "[$tag] $message")
        }

        fun d(message: String) {
            Log.d(LOG_TAG, "[$tag] $message")
        }

        fun d(t: Throwable, message: String) {
            Log.d(LOG_TAG, "[$tag] $message", t)
        }

        fun i(message: String) {
            Log.i(LOG_TAG, "[$tag] $message")
        }

        fun w(message: String) {
            Log.w(LOG_TAG, "[$tag] $message")
        }

        fun w(t: Throwable, message: String) {
            Log.w(LOG_TAG, "[$tag] $message", t)
        }

        fun e(message: String) {
            Log.e(LOG_TAG, "[$tag] $message")
        }

        fun e(t: Throwable, message: String) {
            Log.e(LOG_TAG, "[$tag] $message", t)
        }
    }
}
