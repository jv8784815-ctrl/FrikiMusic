/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback

import android.util.Log
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicLong

object PlaybackDiagnostics {
    const val TAG = "Frikimusic"
    private const val SCOPE = "playback"
    private val sequence = AtomicLong()

    @JvmField
    val ENABLED = true

    fun nextId(prefix: String): String = "$prefix-${sequence.incrementAndGet()}"

    fun d(id: String, operation: String, details: String = "") = write(Log.DEBUG, id, operation, details)
    fun i(id: String, operation: String, details: String = "") = write(Log.INFO, id, operation, details)
    fun w(id: String, operation: String, details: String = "") = write(Log.WARN, id, operation, details)
    fun e(id: String, operation: String, details: String = "") = write(Log.ERROR, id, operation, details)

    fun fail(id: String, operation: String, error: Throwable, details: String = "") {
        if (!ENABLED) return
        val context = if (details.isBlank()) "causes=${chain(error)}" else "$details causes=${chain(error)}"
        write(Log.ERROR, id, operation, context)
        Log.e(TAG, line(id, "$operation.stack", ""), error)
    }

    fun kv(vararg values: Pair<String, Any?>): String =
        values.joinToString(" ") { (key, value) -> "$key=${render(value)}" }

    fun chain(error: Throwable?): String {
        if (error == null) return "-"
        val seen = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
        val parts = ArrayList<String>(CAUSE_LIMIT)
        var current: Throwable? = error
        while (current != null && parts.size < CAUSE_LIMIT && seen.add(current)) {
            parts += "${current.javaClass.simpleName}:${current.message ?: "-"}"
            current = current.cause
        }
        return parts.joinToString(" <- ")
    }

    fun redact(value: String?): String {
        if (value == null) return "absent"
        if (value.isEmpty()) return "empty"
        val fingerprint = runCatching {
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray())
                .take(FINGERPRINT_BYTES)
                .joinToString("") { byte -> "%02x".format(byte) }
        }.getOrElse { "unavailable" }
        return "length=${value.length},sha256=$fingerprint"
    }

    inline fun <T> trap(id: String, operation: String, block: () -> T): T? =
        try {
            block()
        } catch (error: Throwable) {
            fail(id, operation, error)
            null
        }

    suspend inline fun <T> trapSuspend(id: String, operation: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            fail(id, operation, error)
            null
        }

    inline fun <T> trapRethrow(id: String, operation: String, block: () -> T): T =
        try {
            block()
        } catch (error: Throwable) {
            fail(id, operation, error)
            throw error
        }

    inline fun <T> timed(id: String, operation: String, block: () -> T): T {
        val startNanos = System.nanoTime()
        return try {
            block().also {
                d(id, "$operation.done", kv("ms" to elapsedMillis(startNanos)))
            }
        } catch (error: Throwable) {
            fail(id, "$operation.threw", error, kv("ms" to elapsedMillis(startNanos)))
            throw error
        }
    }

    private fun write(priority: Int, id: String, operation: String, details: String) {
        if (ENABLED) Log.println(priority, TAG, "[$SCOPE] ${line(id, operation, details)}")
    }

    private fun line(id: String, operation: String, details: String): String =
        if (details.isBlank()) "$id $operation" else "$id $operation $details"

    private fun render(value: Any?): String = when (value) {
        null -> "-"
        is String -> when {
            value.isEmpty() -> "\"\""
            value.any { it.isWhitespace() } -> "\"${value.replace("\"", "\\\"")}\""
            else -> value
        }
        else -> value.toString()
    }

    @PublishedApi
    internal fun elapsedMillis(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000

    private const val CAUSE_LIMIT = 12
    private const val FINGERPRINT_BYTES = 4
}
