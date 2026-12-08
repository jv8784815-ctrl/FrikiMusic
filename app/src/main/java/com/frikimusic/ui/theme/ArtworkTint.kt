package com.frikimusic.ui.theme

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
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val DeepBackdropFallback = Color(0xFF16151B)

fun extractRichTint(bitmap: Bitmap, fallback: Color): Color {
    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val swatch = palette.vibrantSwatch
        ?: palette.darkVibrantSwatch
        ?: palette.dominantSwatch
        ?: palette.mutedSwatch
    val base = swatch?.rgb ?: return fallback
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(base, hsl)
    hsl[1] = if (hsl[1] < 0.08f) hsl[1] else hsl[1].coerceIn(0.45f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.28f, 0.42f)
    return Color(ColorUtils.HSLToColor(hsl))
}

fun extractDeepTint(bitmap: Bitmap, fallback: Color): Color {
    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val swatch = palette.darkMutedSwatch
        ?: palette.mutedSwatch
        ?: palette.darkVibrantSwatch
        ?: palette.dominantSwatch
    val base = swatch?.rgb ?: return fallback
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(base, hsl)
    hsl[1] = if (hsl[1] < 0.08f) hsl[1] else hsl[1].coerceIn(0.18f, 0.5f)
    hsl[2] = 0.13f
    return Color(ColorUtils.HSLToColor(hsl))
}

@Composable
fun rememberArtworkTint(
    imageUrl: String?,
    fallback: Color = DeepBackdropFallback,
    userAgent: String? = null,
    rich: Boolean = false,
): State<Color> {
    val context = LocalContext.current
    val cachePrefix = if (rich) "rich:" else "tint:"
    val state = remember(imageUrl) {
        mutableStateOf(imageUrl?.let { ArtworkColorCache.get(cachePrefix + it) } ?: fallback)
    }
    LaunchedEffect(imageUrl, fallback) {
        val url = imageUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            state.value = fallback
            return@LaunchedEffect
        }
        ArtworkColorCache.get(cachePrefix + url)?.let {
            state.value = it
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(128)
                .allowHardware(false)
                .apply {
                    if (userAgent != null) {
                        httpHeaders(NetworkHeaders.Builder().apply { this["User-Agent"] = userAgent }.build())
                    }
                }
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap(
                width = 96,
                height = 96,
                config = Bitmap.Config.ARGB_8888,
            ) ?: return@withContext null
            withContext(Dispatchers.Default) {
                if (rich) extractRichTint(bitmap, fallback) else extractDeepTint(bitmap, fallback)
            }
        }
        if (extracted != null) {
            ArtworkColorCache.put(cachePrefix + url, extracted)
            state.value = extracted
        }
    }
    return state
}
