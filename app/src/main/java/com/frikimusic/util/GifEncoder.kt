/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.util

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

object AnimatedGifWriter {

    fun write(
        output: OutputStream,
        frames: List<IntArray>,
        width: Int,
        height: Int,
        delayCentiseconds: Int
    ) {
        if (frames.isEmpty() || width <= 0 || height <= 0) return

        val palette = buildPalette(frames)
        val bitsPerPixel = colorBits(palette.size)
        val tableSize = 1 shl bitsPerPixel

        output.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(output, width)
        writeShort(output, height)
        output.write(0x80 or ((bitsPerPixel - 1) shl 4) or (bitsPerPixel - 1))
        output.write(0)
        output.write(0)
        writeColorTable(output, palette, tableSize)

        output.write(0x21)
        output.write(0xFF)
        output.write(11)
        output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        output.write(3)
        output.write(1)
        writeShort(output, 0)
        output.write(0)

        val colorCache = HashMap<Int, Int>()
        val delay = delayCentiseconds.coerceIn(2, 500)
        for (frame in frames) {
            writeFrame(output, frame, width, height, palette, bitsPerPixel, delay, colorCache)
        }

        output.write(0x3B)
    }

    private fun buildPalette(frames: List<IntArray>): IntArray {
        val totalPixels = frames.sumOf { it.size }
        val targetSampleCount = 20000
        val stride = max(1, totalPixels / targetSampleCount)
        val sample = ArrayList<Int>(min(totalPixels, targetSampleCount) + frames.size)
        for (frame in frames) {
            var i = 0
            while (i < frame.size) {
                sample.add(frame[i])
                i += stride
            }
        }
        return medianCut(sample.toIntArray(), 256)
    }

    private fun colorBits(colorCount: Int): Int {
        var bits = 2
        while ((1 shl bits) < colorCount && bits < 8) bits++
        return bits
    }

    private fun writeShort(output: OutputStream, value: Int) {
        output.write(value and 0xFF)
        output.write((value shr 8) and 0xFF)
    }

    private fun writeColorTable(output: OutputStream, palette: IntArray, tableSize: Int) {
        for (i in 0 until tableSize) {
            val color = if (i < palette.size) palette[i] else 0
            output.write((color shr 16) and 0xFF)
            output.write((color shr 8) and 0xFF)
            output.write(color and 0xFF)
        }
    }

    private fun writeFrame(
        output: OutputStream,
        pixels: IntArray,
        width: Int,
        height: Int,
        palette: IntArray,
        bitsPerPixel: Int,
        delayCentiseconds: Int,
        colorCache: HashMap<Int, Int>
    ) {
        output.write(0x21)
        output.write(0xF9)
        output.write(4)
        output.write(0x04)
        writeShort(output, delayCentiseconds)
        output.write(0)
        output.write(0)

        output.write(0x2C)
        writeShort(output, 0)
        writeShort(output, 0)
        writeShort(output, width)
        writeShort(output, height)
        output.write(0)

        val indices = IntArray(pixels.size)
        for (i in pixels.indices) {
            indices[i] = nearestColorIndex(pixels[i], palette, colorCache)
        }

        val codeSize = max(2, bitsPerPixel)
        output.write(codeSize)
        val compressed = lzwEncode(indices, codeSize)
        var offset = 0
        while (offset < compressed.size) {
            val chunkSize = min(255, compressed.size - offset)
            output.write(chunkSize)
            output.write(compressed, offset, chunkSize)
            offset += chunkSize
        }
        output.write(0)
    }

    private fun nearestColorIndex(color: Int, palette: IntArray, cache: HashMap<Int, Int>): Int {
        cache[color]?.let { return it }
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        var bestIndex = 0
        var bestDistance = Int.MAX_VALUE
        for (index in palette.indices) {
            val p = palette[index]
            val dr = r - ((p shr 16) and 0xFF)
            val dg = g - ((p shr 8) and 0xFF)
            val db = b - (p and 0xFF)
            val distance = dr * dr + dg * dg + db * db
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
                if (distance == 0) break
            }
        }
        cache[color] = bestIndex
        return bestIndex
    }

    private fun medianCut(pixels: IntArray, maxColors: Int): IntArray {
        if (pixels.isEmpty()) return intArrayOf(0)
        val boxes = ArrayList<IntArray>()
        boxes.add(pixels)
        while (boxes.size < maxColors) {
            var splitIndex = -1
            var splitRange = -1
            var splitChannelShift = 16
            for ((idx, box) in boxes.withIndex()) {
                if (box.size < 2) continue
                var minR = 255; var maxR = 0
                var minG = 255; var maxG = 0
                var minB = 255; var maxB = 0
                for (c in box) {
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    if (r < minR) minR = r
                    if (r > maxR) maxR = r
                    if (g < minG) minG = g
                    if (g > maxG) maxG = g
                    if (b < minB) minB = b
                    if (b > maxB) maxB = b
                }
                val rangeR = maxR - minR
                val rangeG = maxG - minG
                val rangeB = maxB - minB
                val range = max(rangeR, max(rangeG, rangeB))
                if (range > splitRange) {
                    splitRange = range
                    splitIndex = idx
                    splitChannelShift = when (range) {
                        rangeR -> 16
                        rangeG -> 8
                        else -> 0
                    }
                }
            }
            if (splitIndex == -1 || splitRange <= 0) break
            val box = boxes[splitIndex]
            val sorted = box.sortedBy { (it shr splitChannelShift) and 0xFF }
            val mid = sorted.size / 2
            boxes[splitIndex] = sorted.subList(0, mid).toIntArray()
            boxes.add(sorted.subList(mid, sorted.size).toIntArray())
        }
        return boxes.map { box ->
            var sumR = 0L; var sumG = 0L; var sumB = 0L
            for (c in box) {
                sumR += (c shr 16) and 0xFF
                sumG += (c shr 8) and 0xFF
                sumB += c and 0xFF
            }
            val n = box.size.coerceAtLeast(1)
            ((sumR / n).toInt() shl 16) or ((sumG / n).toInt() shl 8) or (sumB / n).toInt()
        }.toIntArray()
    }

    private fun lzwEncode(indices: IntArray, codeSize: Int): ByteArray {
        val clearCode = 1 shl codeSize
        val endCode = clearCode + 1
        val initialCodeSize = codeSize + 1

        var dictionary = HashMap<Int, Int>()
        var nextCode = endCode + 1
        var currentCodeSize = initialCodeSize

        val output = ByteArrayOutputStream()
        var bitBuffer = 0
        var bitCount = 0

        fun emit(code: Int) {
            bitBuffer = bitBuffer or (code shl bitCount)
            bitCount += currentCodeSize
            while (bitCount >= 8) {
                output.write(bitBuffer and 0xFF)
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
            }
        }

        emit(clearCode)

        if (indices.isEmpty()) {
            emit(endCode)
            if (bitCount > 0) output.write(bitBuffer and 0xFF)
            return output.toByteArray()
        }

        var prefixCode = indices[0]
        for (i in 1 until indices.size) {
            val value = indices[i]
            val key = (prefixCode shl 8) or value
            val existing = dictionary[key]
            if (existing != null) {
                prefixCode = existing
            } else {
                emit(prefixCode)
                if (nextCode < 4096) {
                    dictionary[key] = nextCode
                    nextCode++
                    if (nextCode - 1 == (1 shl currentCodeSize) && currentCodeSize < 12) {
                        currentCodeSize++
                    }
                } else {
                    emit(clearCode)
                    dictionary = HashMap()
                    nextCode = endCode + 1
                    currentCodeSize = initialCodeSize
                }
                prefixCode = value
            }
        }
        emit(prefixCode)
        emit(endCode)
        if (bitCount > 0) {
            output.write(bitBuffer and 0xFF)
        }
        return output.toByteArray()
    }
}
