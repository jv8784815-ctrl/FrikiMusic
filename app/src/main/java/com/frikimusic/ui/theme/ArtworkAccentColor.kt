/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.theme

import androidx.compose.material3.MaterialTheme

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.frikimusic.data.model.artworkAtSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtworkColorCache {
    private const val MAX_ENTRIES = 256
    private val cache = object : LinkedHashMap<String, Int>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Int>): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(key: String): Color? = cache[key]?.let(::Color)

    @Synchronized
    fun put(key: String, color: Color) {
        cache[key] = color.toArgb()
    }
}

fun Color.ensureLegibleAccent(minLightness: Float = 0.55f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this.toArgb(), hsl)
    if (hsl[2] >= minLightness) return this
    hsl[2] = minLightness
    return Color(ColorUtils.HSLToColor(hsl))
}

fun extractMostFrequentColor(bitmap: Bitmap, fallback: Color): Color {
    val w = bitmap.width
    val h = bitmap.height
    if (w == 0 || h == 0) return fallback
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    val bucketCounts = IntArray(4096)
    val bucketSumR = IntArray(4096)
    val bucketSumG = IntArray(4096)
    val bucketSumB = IntArray(4096)

    for (pixel in pixels) {
        val a = (pixel ushr 24) and 0xFF
        if (a < 80) continue
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
        bucketCounts[key]++
        bucketSumR[key] += r
        bucketSumG[key] += g
        bucketSumB[key] += b
    }

    var bestKey = -1
    var bestCount = 0
    for (key in 0 until 4096) {
        val count = bucketCounts[key]
        if (count > bestCount) {
            bestCount = count
            bestKey = key
        }
    }
    if (bestKey == -1) return fallback

    val r = bucketSumR[bestKey] / bestCount
    val g = bucketSumG[bestKey] / bestCount
    val b = bucketSumB[bestKey] / bestCount
    return Color(r, g, b).ensureLegibleAccent()
}

fun extractLegibleAccentColor(bitmap: Bitmap, fallback: Color): Color {
    val palette = Palette.from(bitmap).maximumColorCount(12).generate()
    val swatch = palette.vibrantSwatch
        ?: palette.lightVibrantSwatch
        ?: palette.mutedSwatch
        ?: palette.lightMutedSwatch
        ?: palette.dominantSwatch
    val extracted = swatch?.let { Color(it.rgb) } ?: fallback
    return extracted.ensureLegibleAccent()
}

@Composable
fun rememberArtworkAccentColor(
    thumbnailUrl: String?,
    fallback: Color = MaterialTheme.colorScheme.primary,
): State<Color> {
    val context = LocalContext.current
    val cachedColor = remember {
        val prefs = context.getSharedPreferences("last_played_song", android.content.Context.MODE_PRIVATE)
        if (prefs.contains("accent_color_argb")) Color(prefs.getInt("accent_color_argb", 0)) else null
    }
    val colorState = remember { mutableStateOf(cachedColor ?: fallback) }

    LaunchedEffect(thumbnailUrl, fallback) {
        val url = thumbnailUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            if (cachedColor == null) colorState.value = fallback
            return@LaunchedEffect
        }

        ArtworkColorCache.get(url)?.let {
            colorState.value = it
            return@LaunchedEffect
        }

        val extracted = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(url.artworkAtSize(128))
                .size(128)
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap(
                width = 96,
                height = 96,
                config = Bitmap.Config.ARGB_8888,
            ) ?: return@withContext null
            withContext(Dispatchers.Default) { extractMostFrequentColor(bitmap, fallback) }
        }
        if (extracted != null) {
            ArtworkColorCache.put(url, extracted)
            colorState.value = extracted
            context.getSharedPreferences("last_played_song", android.content.Context.MODE_PRIVATE)
                .edit().putInt("accent_color_argb", extracted.toArgb()).apply()
        }
    }

    return colorState
}
