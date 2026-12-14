/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.frikimusic.util.AnimatedGifWriter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object VideoArtworkConverter {

    private const val MAX_DURATION_MS = 3000L
    private const val TARGET_FPS = 8
    private const val MAX_DIMENSION = 480

    fun convert(context: Context, sourceUri: Uri, target: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, sourceUri)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: return false

            val frameIntervalMs = 1000L / TARGET_FPS
            val clipDurationMs = durationMs.coerceAtMost(MAX_DURATION_MS)
            val frameCount = (clipDurationMs / frameIntervalMs).toInt().coerceIn(2, 60)

            var width = 0
            var height = 0
            val pixelFrames = ArrayList<IntArray>(frameCount)

            for (i in 0 until frameCount) {
                val timeUs = i * frameIntervalMs * 1000L
                val rawFrame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: continue
                val scaled = scaleDown(rawFrame, MAX_DIMENSION)
                if (scaled !== rawFrame) rawFrame.recycle()

                if (width == 0) {
                    width = scaled.width
                    height = scaled.height
                }
                if (scaled.width != width || scaled.height != height) {
                    scaled.recycle()
                    continue
                }

                val pixels = IntArray(width * height)
                scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                scaled.recycle()
                pixelFrames.add(pixels)
            }

            if (pixelFrames.size < 2 || width == 0 || height == 0) return false

            FileOutputStream(target).use { output ->
                AnimatedGifWriter.write(
                    output = output,
                    frames = pixelFrames,
                    width = width,
                    height = height,
                    delayCentiseconds = (frameIntervalMs / 10).toInt()
                )
            }
            true
        } catch (error: Exception) {
            target.delete()
            false
        } finally {
            retriever.release()
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largestSide = max(bitmap.width, bitmap.height)
        if (largestSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largestSide
        val newWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
