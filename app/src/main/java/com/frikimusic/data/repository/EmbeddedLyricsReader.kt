/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

internal object EmbeddedLyricsReader {
    private const val MAX_TAG_BYTES = 32 * 1024 * 1024
    private const val MAX_TRAILING_TAG_BYTES = 2 * 1024 * 1024
    private const val MAX_APE_SEARCH_BYTES = 1024 * 1024
    private const val MAX_COMMENT_COUNT = 100_000
    private val LYRICS_TAG_NAMES = setOf("LYRICS", "LYRIC", "UNSYNCEDLYRICS", "UNSYNCED_LYRICS", "SYNCEDLYRICS")

    fun read(context: Context, uri: Uri): String? {
        val embedded = runCatching {
            context.contentResolver.openInputStream(uri)?.buffered()?.use { input ->
                input.mark(12)
                val signature = readExact(input, 12)?.let { String(it, StandardCharsets.ISO_8859_1) }
                    ?: return@use null
                input.reset()
                when {
                    signature.startsWith("ID3") -> readId3(input)
                    signature.startsWith("fLaC") -> readFlac(input)
                    signature.startsWith("OggS") -> readOggComments(input)
                    signature.startsWith("RIFF") && signature.substring(8, 12) == "WAVE" -> readWavId3(input)
                    signature.startsWith("FORM") && (signature.substring(8, 12) == "AIFF" || signature.substring(8, 12) == "AIFC") -> readAiffId3(input)
                    signature.substring(4, 8) == "ftyp" -> readMp4Lyrics(input)
                    else -> null
                }
            }
        }.getOrNull()?.trim()?.takeIf(String::isNotEmpty)
        if (embedded != null) return embedded
        return runCatching {
            val tail = readFileTail(context, uri) ?: return@runCatching null
            readApeLyrics(tail) ?: readLyrics3(tail)
        }.getOrNull()?.trim()?.takeIf(String::isNotEmpty)
    }

    private fun readId3(input: InputStream): String? {
        val header = readExact(input, 10) ?: return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) return null
        val version = header[3].toInt() and 0xff
        if (version !in 2..4) return null
        val tagSize = synchsafe(header, 6)
        if (tagSize !in 1..MAX_TAG_BYTES) return null
        val body = readExact(input, tagSize) ?: return null
        return parseId3Frames(body, version, header[5].toInt() and 0xff)
    }

    private fun parseId3Frames(body: ByteArray, version: Int, tagFlags: Int): String? {
        var offset = 0
        if (version >= 3 && tagFlags and 0x40 != 0 && body.size >= 4) {
            val extendedSize = if (version == 4) synchsafe(body, 0) else uint32be(body, 0).toInt()
            offset = if (version == 4) extendedSize else 4 + extendedSize
        }
        val synced = mutableListOf<String>()
        val plain = mutableListOf<String>()
        val headerSize = if (version == 2) 6 else 10
        while (offset + headerSize <= body.size) {
            if (body[offset] == 0.toByte()) break
            val idLength = if (version == 2) 3 else 4
            val frameId = String(body, offset, idLength, StandardCharsets.ISO_8859_1)
            if (frameId.any { !it.isLetterOrDigit() }) break
            val frameSize = when (version) {
                2 -> uint24be(body, offset + 3)
                4 -> synchsafe(body, offset + 4)
                else -> uint32be(body, offset + 4).toInt()
            }
            if (frameSize <= 0 || frameSize > body.size - offset - headerSize) break
            val flags = if (version == 2) 0 else body[offset + 9].toInt() and 0xff
            var dataStart = offset + headerSize
            var dataEnd = dataStart + frameSize
            offset = dataEnd

            val isSynchronized = frameId == "SYLT" || frameId == "SLT"
            val isLyrics = frameId == "USLT" || frameId == "ULT" || isSynchronized ||
                frameId == "TXXX" || frameId == "TXX" || frameId == "COMM" || frameId == "COM"
            if (!isLyrics) continue
            val formatFlags = flags
            if ((version == 3 && formatFlags and (0x80 or 0x40) != 0) ||
                (version == 4 && formatFlags and (0x08 or 0x04) != 0)
            ) continue
            if (version == 3 && formatFlags and 0x20 != 0 || version == 4 && formatFlags and 0x40 != 0) dataStart++
            if (version == 4 && formatFlags and 0x01 != 0) dataStart += 4
            if (version == 4 && formatFlags and 0x02 != 0 || tagFlags and 0x80 != 0) {
                val unstuffed = removeUnsynchronization(body, dataStart, dataEnd)
                dataStart = 0
                dataEnd = unstuffed.size
                val lyricText = parseId3Lyrics(unstuffed, frameId, isSynchronized)
                if (!lyricText.isNullOrBlank()) {
                    if (isSynchronized) synced += lyricText else plain += lyricText
                }
            } else {
                val lyricData = body.copyOfRange(dataStart.coerceAtMost(dataEnd), dataEnd)
                val lyricText = parseId3Lyrics(lyricData, frameId, isSynchronized)
                if (!lyricText.isNullOrBlank()) {
                    if (isSynchronized) synced += lyricText else plain += lyricText
                }
            }
        }
        return synced.firstOrNull() ?: plain.firstOrNull()
    }

    private fun parseId3Lyrics(data: ByteArray, frameId: String, isSynchronized: Boolean): String? = when {
        isSynchronized -> parseSynchronizedLyrics(data)
        frameId == "USLT" || frameId == "ULT" -> parseUnsynchronizedLyrics(data)
        frameId == "TXXX" || frameId == "TXX" -> parseUserTextLyrics(data)
        frameId == "COMM" || frameId == "COM" -> parseCommentLyrics(data)
        else -> null
    }

    private fun parseUserTextLyrics(data: ByteArray): String? {
        if (data.size < 3) return null
        val encoding = data[0].toInt() and 0xff
        val descriptionEnd = findTerminator(data, 1, encoding) ?: return null
        val description = decodeText(data, 1, descriptionEnd, encoding).trim().uppercase()
        if (!description.contains("LYRIC") && description !in setOf("TEXT", "UNSYNCED")) return null
        val textStart = descriptionEnd + terminatorSize(encoding)
        return decodeText(data, textStart, data.size, encoding).trim().takeIf(String::isNotEmpty)
    }

    private fun parseCommentLyrics(data: ByteArray): String? {
        if (data.size < 7) return null
        val encoding = data[0].toInt() and 0xff
        val descriptionEnd = findTerminator(data, 4, encoding) ?: return null
        val description = decodeText(data, 4, descriptionEnd, encoding).trim().uppercase()
        if (!description.contains("LYRIC")) return null
        val textStart = descriptionEnd + terminatorSize(encoding)
        return decodeText(data, textStart, data.size, encoding).trim().takeIf(String::isNotEmpty)
    }

    private fun readFileTail(context: Context, uri: Uri): ByteArray? =
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
            val fileLength = descriptor.length
            if (fileLength <= 0L) return@use null
            val bytesToRead = minOf(fileLength, MAX_TRAILING_TAG_BYTES.toLong()).toInt()
            descriptor.createInputStream().use { input ->
                if (!skipFully(input, (fileLength - bytesToRead).coerceAtLeast(0L))) return@use null
                readExact(input, bytesToRead)
            }
        }

    private fun readApeLyrics(tail: ByteArray): String? {
        val signature = "APETAGEX".toByteArray(StandardCharsets.US_ASCII)
        val searchStart = maxOf(0, tail.size - MAX_APE_SEARCH_BYTES)
        for (footer in tail.size - 32 downTo searchStart) {
            if (footer + 32 > tail.size || !tail.matchesAt(footer, signature)) continue
            val tagSize = uint32le(tail, footer + 12).toInt()
            val itemCount = uint32le(tail, footer + 16).toInt()
            if (tagSize < 32 || tagSize > tail.size || itemCount !in 0..MAX_COMMENT_COUNT) continue

            var offset = footer - tagSize + 32
            if (offset < 0) continue
            if (tail.matchesAt(offset, signature)) offset += 32
            for (item in 0 until itemCount) {
                if (offset + 8 > footer) break
                val valueSize = uint32le(tail, offset).toInt()
                offset += 8
                val keyEndLimit = minOf(footer, offset + 256)
                var keyEnd = offset
                while (keyEnd < keyEndLimit && tail[keyEnd] != 0.toByte()) keyEnd++
                if (keyEnd >= keyEndLimit) break
                val key = String(tail, offset, keyEnd - offset, StandardCharsets.US_ASCII).uppercase()
                offset = keyEnd + 1
                if (valueSize < 0 || valueSize > footer - offset) break
                if (key in LYRICS_TAG_NAMES) {
                    val value = String(tail, offset, valueSize, StandardCharsets.UTF_8)
                        .trim('\u0000', '\uFEFF', '\r', '\n', ' ')
                    if (value.isNotEmpty()) return value
                }
                offset += valueSize
            }
        }
        return null
    }

    private fun readLyrics3(tail: ByteArray): String? {
        val text = String(tail, StandardCharsets.ISO_8859_1)
        val end = text.lastIndexOf("LYRICSEND")
        if (end < 0) return null
        val begin = text.lastIndexOf("LYRICSBEGIN", end)
        if (begin < 0) return null
        var offset = begin + "LYRICSBEGIN".length
        while (offset + 6 <= end) {
            val field = text.substring(offset, offset + 3)
            val length = text.substring(offset + 3, offset + 6).toIntOrNull() ?: break
            val valueStart = offset + 6
            val valueEnd = valueStart + length
            if (valueEnd > end) break
            if (field == "LYR") {
                return text.substring(valueStart, valueEnd).trim().takeIf(String::isNotEmpty)
            }
            offset = valueEnd
        }
        return null
    }

    private fun parseUnsynchronizedLyrics(data: ByteArray): String? {
        if (data.size < 4) return null
        val encoding = data[0].toInt() and 0xff
        val descriptionEnd = findTerminator(data, 4, encoding) ?: return null
        val textStart = descriptionEnd + terminatorSize(encoding)
        return decodeText(data, textStart, data.size, encoding).trim().takeIf(String::isNotEmpty)
    }

    private fun parseSynchronizedLyrics(data: ByteArray): String? {
        if (data.size < 7) return null
        val encoding = data[0].toInt() and 0xff
        val timestampFormat = data[4].toInt() and 0xff
        val descriptionEnd = findTerminator(data, 6, encoding) ?: return null
        var offset = descriptionEnd + terminatorSize(encoding)
        val lines = mutableListOf<String>()
        while (offset < data.size) {
            val textEnd = findTerminator(data, offset, encoding) ?: break
            val text = decodeText(data, offset, textEnd, encoding).trim()
            offset = textEnd + terminatorSize(encoding)
            if (offset + 4 > data.size) break
            val rawTimestamp = uint32be(data, offset).coerceAtLeast(0L)
            offset += 4
            if (text.isNotEmpty()) {
                val timeMs = if (timestampFormat == 2) rawTimestamp * 1_000L / 75L else rawTimestamp
                val minutes = timeMs / 60_000L
                val seconds = timeMs / 1_000L % 60L
                val centiseconds = timeMs / 10L % 100L
                lines += "[%02d:%02d.%02d]%s".format(minutes, seconds, centiseconds, text)
            }
        }
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun readFlac(input: InputStream): String? {
        readExact(input, 4) ?: return null
        while (true) {
            val header = readExact(input, 4) ?: return null
            val isLast = header[0].toInt() and 0x80 != 0
            val type = header[0].toInt() and 0x7f
            val length = uint24be(header, 1)
            if (type == 4 && length in 1..MAX_TAG_BYTES) {
                return readExact(input, length)?.let(::parseVorbisComments)
            }
            if (!skipFully(input, length.toLong())) return null
            if (isLast) return null
        }
    }

    private fun readOggComments(input: InputStream): String? {
        var packetIndex = 0
        var bytesScanned = 0L
        var packet = ByteArrayOutputStream()
        while (bytesScanned <= MAX_TAG_BYTES) {
            val pageHeader = readExact(input, 27) ?: return null
            if (String(pageHeader, 0, 4, StandardCharsets.US_ASCII) != "OggS") return null
            val segmentCount = pageHeader[26].toInt() and 0xff
            val lacing = readExact(input, segmentCount) ?: return null
            bytesScanned += 27L + segmentCount
            for (segmentLengthByte in lacing) {
                val segmentLength = segmentLengthByte.toInt() and 0xff
                if (packet.size() + segmentLength > MAX_TAG_BYTES) return null
                val segment = readExact(input, segmentLength) ?: return null
                bytesScanned += segmentLength
                packet.write(segment)
                if (segmentLength < 255) {
                    val completePacket = packet.toByteArray()
                    if (packetIndex == 1) {
                        val commentData = when {
                            completePacket.startsWithBytes(3, "vorbis") -> completePacket.copyOfRange(7, completePacket.size)
                            completePacket.startsWithBytes(0, "OpusTags") -> completePacket.copyOfRange(8, completePacket.size)
                            completePacket.startsWithBytes(0, "\u007fFLAC") -> return null
                            else -> null
                        }
                        return commentData?.let(::parseVorbisComments)
                    }
                    packetIndex++
                    packet = ByteArrayOutputStream()
                }
            }
        }
        return null
    }

    private fun parseVorbisComments(data: ByteArray): String? {
        var offset = 0
        if (data.size < 8) return null
        val vendorLength = uint32le(data, offset).toInt()
        offset += 4
        if (vendorLength < 0 || vendorLength > data.size - offset) return null
        offset += vendorLength
        if (offset + 4 > data.size) return null
        val commentCount = uint32le(data, offset).toInt()
        offset += 4
        if (commentCount !in 0..MAX_COMMENT_COUNT) return null
        var synced: String? = null
        var plain: String? = null
        for (index in 0 until commentCount) {
            if (offset + 4 > data.size) break
            val length = uint32le(data, offset).toInt()
            offset += 4
            if (length < 0 || length > data.size - offset) break
            val field = String(data, offset, length, StandardCharsets.UTF_8)
            offset += length
            val separator = field.indexOf('=')
            if (separator <= 0) continue
            val key = field.substring(0, separator).trim().uppercase()
            val value = field.substring(separator + 1).trim('\u0000', '\uFEFF', '\r', '\n', ' ').takeIf(String::isNotEmpty) ?: continue
            when (key) {
                "SYNCEDLYRICS", "LYRICS_SYNCED", "SYLT" -> if (synced == null) synced = value
                "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED_LYRICS", "LYRIC" -> if (plain == null) plain = value
                else -> if (key.startsWith("LYRICS") || key.endsWith("_LYRICS")) {
                    if (plain == null) plain = value
                }
            }
        }
        return synced ?: plain
    }

    private fun readWavId3(input: InputStream): String? {
        readExact(input, 12) ?: return null
        while (true) {
            val chunk = readExact(input, 8) ?: return null
            val name = String(chunk, 0, 4, StandardCharsets.US_ASCII)
            val size = uint32le(chunk, 4)
            if (size > MAX_TAG_BYTES && name == "ID3 ") return null
            if (name == "ID3 ") return readExact(input, size.toInt())?.let(::parseId3Bytes)
            if (!skipFully(input, size + size % 2L)) return null
        }
    }

    private fun readAiffId3(input: InputStream): String? {
        readExact(input, 12) ?: return null
        while (true) {
            val chunk = readExact(input, 8) ?: return null
            val name = String(chunk, 0, 4, StandardCharsets.US_ASCII)
            val size = uint32be(chunk, 4)
            if (size > MAX_TAG_BYTES && name == "ID3 ") return null
            if (name == "ID3 ") return readExact(input, size.toInt())?.let(::parseId3Bytes)
            if (!skipFully(input, size + size % 2L)) return null
        }
    }

    private fun parseId3Bytes(bytes: ByteArray): String? =
        ByteArrayInputStream(bytes).use(::readId3)

    private fun readMp4Lyrics(input: InputStream): String? {
        while (true) {
            val atomHeader = readExact(input, 8) ?: return null
            var atomSize = uint32be(atomHeader, 0)
            val atomType = String(atomHeader, 4, 4, StandardCharsets.ISO_8859_1)
            var headerSize = 8
            if (atomSize == 1L) {
                val extendedSize = readExact(input, 8) ?: return null
                atomSize = uint64be(extendedSize, 0)
                headerSize = 16
            }
            if (atomSize < headerSize) return null
            val payloadSize = atomSize - headerSize
            if (atomType == "moov") {
                if (payloadSize > MAX_TAG_BYTES) return null
                val payload = readExact(input, payloadSize.toInt()) ?: return null
                return findMp4Lyrics(payload, 0, payload.size)
            }
            if (atomSize == 0L || !skipFully(input, payloadSize)) return null
        }
    }

    private fun findMp4Lyrics(data: ByteArray, start: Int, end: Int): String? {
        var offset = start
        while (offset + 8 <= end) {
            val atomSize = uint32be(data, offset).toInt()
            if (atomSize < 8 || atomSize > end - offset) break
            val type = String(data, offset + 4, 4, StandardCharsets.ISO_8859_1)
            val payloadStart = offset + 8
            val payloadEnd = offset + atomSize
            val lyricsAtom = type == "©lyr"
            if (lyricsAtom) {
                findMp4DataText(data, payloadStart, payloadEnd)?.let { return it }
            } else if (type == "----") {
                val name = findMp4NamedChild(data, payloadStart, payloadEnd, "name")
                if (name.equals("LYRICS", ignoreCase = true) || name.equals("UNSYNCEDLYRICS", ignoreCase = true)) {
                    findMp4DataText(data, payloadStart, payloadEnd)?.let { return it }
                }
            } else if (type == "moov" || type == "udta" || type == "ilst" || type == "meta") {
                val childStart = if (type == "meta") payloadStart + 4 else payloadStart
                findMp4Lyrics(data, childStart.coerceAtMost(payloadEnd), payloadEnd)?.let { return it }
            }
            offset += atomSize
        }
        return null
    }

    private fun findMp4DataText(data: ByteArray, start: Int, end: Int): String? {
        var offset = start
        while (offset + 8 <= end) {
            val size = uint32be(data, offset).toInt()
            if (size < 8 || size > end - offset) break
            val type = String(data, offset + 4, 4, StandardCharsets.ISO_8859_1)
            if (type == "data" && size > 16) {
                val encoding = if (uint32be(data, offset + 8).toInt() == 2) {
                    StandardCharsets.UTF_16
                } else {
                    StandardCharsets.UTF_8
                }
                return String(data, offset + 16, size - 16, encoding)
                    .trim('\u0000', ' ', '\r', '\n')
                    .takeIf(String::isNotEmpty)
            }
            offset += size
        }
        return null
    }

    private fun findMp4NamedChild(data: ByteArray, start: Int, end: Int, wanted: String): String? {
        var offset = start
        while (offset + 8 <= end) {
            val size = uint32be(data, offset).toInt()
            if (size < 8 || size > end - offset) break
            val type = String(data, offset + 4, 4, StandardCharsets.ISO_8859_1)
            if (type == wanted && size > 12) {
                return String(data, offset + 12, size - 12, StandardCharsets.UTF_8).trim('\u0000', ' ')
            }
            offset += size
        }
        return null
    }

    private fun findTerminator(data: ByteArray, start: Int, encoding: Int): Int? {
        if (encoding == 1 || encoding == 2) {
            var index = start
            while (index + 1 < data.size) {
                if (data[index] == 0.toByte() && data[index + 1] == 0.toByte()) return index
                index += 2
            }
        } else {
            for (index in start until data.size) if (data[index] == 0.toByte()) return index
        }
        return null
    }

    private fun decodeText(data: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (start >= end) return ""
        val charset = when (encoding) {
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> Charset.forName("ISO-8859-1")
        }
        return String(data, start, end - start, charset).trim('\u0000', '\uFEFF', '\r', '\n', ' ')
    }

    private fun terminatorSize(encoding: Int): Int = if (encoding == 1 || encoding == 2) 2 else 1

    private fun removeUnsynchronization(data: ByteArray, start: Int, end: Int): ByteArray {
        val output = ByteArrayOutputStream(end - start)
        var index = start
        while (index < end) {
            val value = data[index++]
            output.write(value.toInt())
            if (value == 0xff.toByte() && index < end && data[index] == 0.toByte()) index++
        }
        return output.toByteArray()
    }

    private fun readExact(input: InputStream, size: Int): ByteArray? {
        if (size < 0 || size > MAX_TAG_BYTES) return null
        val data = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(data, offset, size - offset)
            if (count < 0) return null
            offset += count
        }
        return data
    }

    private fun skipFully(input: InputStream, size: Long): Boolean {
        var remaining = size
        val scratch = ByteArray(8 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val count = input.read(scratch, 0, minOf(scratch.size.toLong(), remaining).toInt())
                if (count < 0) return false
                remaining -= count
            }
        }
        return true
    }

    private fun synchsafe(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0x7f) shl 21) or
            ((data[offset + 1].toInt() and 0x7f) shl 14) or
            ((data[offset + 2].toInt() and 0x7f) shl 7) or
            (data[offset + 3].toInt() and 0x7f)

    private fun uint24be(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xff) shl 16) or
            ((data[offset + 1].toInt() and 0xff) shl 8) or
            (data[offset + 2].toInt() and 0xff)

    private fun uint32be(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xffL) shl 24) or
            ((data[offset + 1].toLong() and 0xffL) shl 16) or
            ((data[offset + 2].toLong() and 0xffL) shl 8) or
            (data[offset + 3].toLong() and 0xffL)

    private fun uint32le(data: ByteArray, offset: Int): Long =
        (data[offset].toLong() and 0xffL) or
            ((data[offset + 1].toLong() and 0xffL) shl 8) or
            ((data[offset + 2].toLong() and 0xffL) shl 16) or
            ((data[offset + 3].toLong() and 0xffL) shl 24)

    private fun uint64be(data: ByteArray, offset: Int): Long =
        (uint32be(data, offset) shl 32) or uint32be(data, offset + 4)

    private fun ByteArray.startsWithBytes(offset: Int, text: String): Boolean {
        if (offset < 0 || size - offset < text.length) return false
        return String(this, offset, text.length, StandardCharsets.ISO_8859_1) == text
    }

    private fun ByteArray.matchesAt(offset: Int, bytes: ByteArray): Boolean {
        if (offset < 0 || size - offset < bytes.size) return false
        return bytes.indices.all { index -> this[offset + index] == bytes[index] }
    }

}
