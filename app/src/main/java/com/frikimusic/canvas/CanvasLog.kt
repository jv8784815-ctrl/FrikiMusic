/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import android.util.Log

internal object CanvasLog {
    private const val DEFAULT_TAG = "Canvas"

    class Tagged(private val tag: String) {
        fun d(message: String, vararg args: Any?) {
            Log.d(tag, format(message, args))
        }

        fun w(message: String, vararg args: Any?) {
            Log.w(tag, format(message, args))
        }

        fun w(error: Throwable, message: String, vararg args: Any?) {
            Log.w(tag, format(message, args), error)
        }
    }

    fun tag(tag: String): Tagged = Tagged(tag)

    fun d(message: String, vararg args: Any?) {
        Log.d(DEFAULT_TAG, format(message, args))
    }

    fun w(message: String, vararg args: Any?) {
        Log.w(DEFAULT_TAG, format(message, args))
    }

    fun w(error: Throwable, message: String, vararg args: Any?) {
        Log.w(DEFAULT_TAG, format(message, args), error)
    }

    fun e(error: Throwable, message: String, vararg args: Any?) {
        Log.e(DEFAULT_TAG, format(message, args), error)
    }

    private fun format(message: String, args: Array<out Any?>): String =
        if (args.isEmpty()) message else String.format(message, *args)
}
