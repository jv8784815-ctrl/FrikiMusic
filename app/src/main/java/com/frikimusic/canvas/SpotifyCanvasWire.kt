/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI

internal object SpotifyCanvasWire {
    fun request(trackUris: List<String>): ByteArray {
        val output = FieldWriter()
        trackUris.forEach { uri ->
            val track = FieldWriter().apply { text(1, uri) }.finish()
            output.message(1, track)
        }
        return output.finish()
    }

    fun response(payload: ByteArray): Map<String, String> {
        val links = LinkedHashMap<String, String>()
        val outer = FieldReader(payload)
        while (outer.hasMore) {
            val field = outer.tag()
            if (field.number == 1 && field.wire == WIRE_LENGTH_DELIMITED) {
                val item = readCanvas(outer.bytes()) ?: continue
                if (item.first.matchesTrackUri() && item.second.isCanvasAsset()) links[item.first] = item.second
            } else {
                outer.skip(field.wire)
            }
        }
        return links
    }

    private fun readCanvas(payload: ByteArray): Pair<String, String>? {
        val fields = FieldReader(payload)
        var video: String? = null
        var track: String? = null
        while (fields.hasMore) {
            val field = fields.tag()
            if (field.wire == WIRE_LENGTH_DELIMITED && field.number == 2) {
                video = fields.string()
            } else if (field.wire == WIRE_LENGTH_DELIMITED && field.number == 5) {
                track = fields.string()
            } else {
                fields.skip(field.wire)
            }
        }
        return if (track != null && video != null) track to video else null
    }

    private fun String.matchesTrackUri(): Boolean =
        startsWith("spotify:track:") && length == 36 && drop(14).all { it.isLetterOrDigit() }

    private fun String.isCanvasAsset(): Boolean = try {
        val parsed = URI(this)
        parsed.scheme == "https" && parsed.host == "canvaz.scdn.co" && parsed.path.endsWith(".mp4")
    } catch (_: Exception) {
        false
    }

    private class FieldWriter {
        private val output = ByteArrayOutputStream()

        fun text(number: Int, value: String) = message(number, value.toByteArray(Charsets.UTF_8))

        fun message(number: Int, value: ByteArray) {
            writeVarint((number shl 3 or WIRE_LENGTH_DELIMITED).toLong())
            writeVarint(value.size.toLong())
            output.write(value)
        }

        fun finish(): ByteArray = output.toByteArray()

        private fun writeVarint(source: Long) {
            var value = source
            while (value and 0x7F.inv().toLong() != 0L) {
                output.write((value.toInt() and 0x7F) or 0x80)
                value = value ushr 7
            }
            output.write(value.toInt())
        }
    }

    private class FieldReader(private val source: ByteArray) {
        private var offset = 0
        val hasMore: Boolean
            get() = offset < source.size

        fun tag(): Tag {
            val raw = varint().toInt()
            if (raw == 0) throw IOException("Spotify Canvas response contains an invalid field tag")
            return Tag(raw ushr 3, raw and 7)
        }

        fun bytes(): ByteArray {
            val length = varint()
            if (length < 0 || length > source.size - offset) {
                throw IOException("Spotify Canvas response has an invalid field length")
            }
            val end = offset + length.toInt()
            return source.copyOfRange(offset, end).also { offset = end }
        }

        fun string(): String = String(bytes(), Charsets.UTF_8)

        fun skip(wire: Int) {
            when (wire) {
                WIRE_VARINT -> varint()
                WIRE_FIXED64 -> advance(8)
                WIRE_LENGTH_DELIMITED -> bytes()
                WIRE_FIXED32 -> advance(4)
                else -> throw IOException("Spotify Canvas response uses an unsupported field encoding")
            }
        }

        private fun varint(): Long {
            var value = 0L
            var shift = 0
            while (shift < 64) {
                if (offset >= source.size) throw IOException("Spotify Canvas response ended inside a value")
                val next = source[offset++].toInt() and 0xFF
                value = value or ((next and 0x7F).toLong() shl shift)
                if (next and 0x80 == 0) return value
                shift += 7
            }
            throw IOException("Spotify Canvas response contains an oversized value")
        }

        private fun advance(length: Int) {
            if (length > source.size - offset) throw IOException("Spotify Canvas response ended inside a field")
            offset += length
        }
    }

    private data class Tag(val number: Int, val wire: Int)

    private const val WIRE_VARINT = 0
    private const val WIRE_FIXED64 = 1
    private const val WIRE_LENGTH_DELIMITED = 2
    private const val WIRE_FIXED32 = 5
}
