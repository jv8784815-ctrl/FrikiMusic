/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private val SpotifySectionWhitespaceRegex = Regex("\\s+")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class LyricsMotion {
    SOFT,
    GLOW,
    MINIMAL,
}

enum class PlayerSliderStyle {
    STANDARD,
    WAVY,
    THICK,
    CIRCULAR,
    SIMPLE,
}

enum class AppFont {
    SYSTEM,
    CUTIEHEART,
    SOMETIMES,
}

enum class AodStyle {
    CLASSIC,
    BACKGROUND,
    MINIMAL,
    LARGE,
    SPOTLIGHT,
}

enum class AodAutoActivation(val seconds: Int) {
    NEVER(0),
    SECONDS_15(15),
    SECONDS_30(30),
    MINUTE_1(60),
    MINUTES_2(120),
}

enum class WidgetBackgroundMode {
    BLUR,
    DOMINANT_COLOR,
    SOLID_COLOR,
}

enum class WidgetContentMode {
    TITLE_ARTIST,
    LYRICS,
}

enum class AppLook {
    PREDETERMINADA,
    TEST,
}

enum class MiniPlayerStyle {
    LIQUID_GLASS,
    COLOR_SOLIDO,
    PORTADA_EXPANDIDA,
}

@Stable
class AppearanceSettings private constructor(context: Context) {
    private val preferences = context.getSharedPreferences("appearance_settings", Context.MODE_PRIVATE)

    var appLook by mutableStateOf(
        runCatching { AppLook.valueOf(preferences.getString(KEY_APP_LOOK, AppLook.PREDETERMINADA.name)!!) }
            .getOrDefault(AppLook.PREDETERMINADA)
    )
        private set

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(preferences.getString(KEY_THEME_MODE, ThemeMode.DARK.name)!!) }
            .getOrDefault(ThemeMode.DARK)
    )
        private set

    var dynamicColor by mutableStateOf(preferences.getBoolean(KEY_DYNAMIC_COLOR, false))
        private set
    var pureBlack by mutableStateOf(preferences.getBoolean(KEY_PURE_BLACK, false))
        private set
    var useArtworkColors by mutableStateOf(preferences.getBoolean(KEY_ARTWORK_COLORS, true))
        private set
    var showHomeChips by mutableStateOf(preferences.getBoolean(KEY_HOME_CHIPS, true))
        private set

    var showSpotifyContent by mutableStateOf(preferences.getBoolean(KEY_SPOTIFY_CONTENT, true))
        private set

    var spotifyHiddenSections by mutableStateOf(preferences.getStringSet(KEY_SPOTIFY_HIDDEN_SECTIONS, emptySet())?.toSet() ?: emptySet())
        private set
    var thumbnailCornerRadius by mutableFloatStateOf(preferences.getFloat(KEY_THUMBNAIL_RADIUS, 16f))
        private set
    var lyricsMotion by mutableStateOf(
        runCatching { LyricsMotion.valueOf(preferences.getString(KEY_LYRICS_MOTION, LyricsMotion.GLOW.name)!!) }
            .getOrDefault(LyricsMotion.GLOW)
    )
        private set
    var lyricsTextSize by mutableFloatStateOf(preferences.getFloat(KEY_LYRICS_TEXT_SIZE, 26f))
        private set
    var lyricsLineSpacing by mutableFloatStateOf(preferences.getFloat(KEY_LYRICS_LINE_SPACING, 16f))
        private set
    var playerSliderStyle by mutableStateOf(
        runCatching {
            PlayerSliderStyle.valueOf(preferences.getString(KEY_PLAYER_SLIDER_STYLE, PlayerSliderStyle.STANDARD.name)!!)
        }.getOrDefault(PlayerSliderStyle.STANDARD)
    )
        private set
    var playerDesign by mutableStateOf(loadPlayerDesign())
        private set

    private fun loadPlayerDesign(): PlayerDesign {
        val stored = preferences.getString(KEY_PLAYER_DESIGN, null)
        stored?.let { runCatching { PlayerDesign.valueOf(it) }.getOrNull() }?.let { return it }
        val design = if (stored == null && preferences.all.isNotEmpty()) PlayerDesign.CLASICO else PlayerDesign.PORTADA_COMPLETA
        preferences.edit().putString(KEY_PLAYER_DESIGN, design.name).apply()
        return design
    }
    var appFont by mutableStateOf(
        runCatching { AppFont.valueOf(preferences.getString(KEY_APP_FONT, AppFont.SYSTEM.name)!!) }
            .getOrDefault(AppFont.SYSTEM)
    )
        private set

    var liquidGlassEnabled by mutableStateOf(preferences.getBoolean(KEY_LIQUID_GLASS, true))
        private set

    var startupAnimationEnabled by mutableStateOf(preferences.getBoolean(KEY_STARTUP_ANIMATION, true))
        private set

    var highPerformanceMode by mutableStateOf(preferences.getBoolean(KEY_HIGH_PERFORMANCE_MODE, false))
        private set

    var performanceRefreshRate by mutableIntStateOf(
        preferences.getInt(KEY_PERFORMANCE_REFRESH_RATE, DEFAULT_PERFORMANCE_REFRESH_RATE)
            .let { if (it in 50..240) it else DEFAULT_PERFORMANCE_REFRESH_RATE }
    )
        private set

    var aodStyle by mutableStateOf(
        runCatching { AodStyle.valueOf(preferences.getString(KEY_AOD_STYLE, AodStyle.BACKGROUND.name)!!) }
            .getOrDefault(AodStyle.BACKGROUND)
    )
        private set

    var aodAutoActivation by mutableStateOf(
        runCatching {
            AodAutoActivation.valueOf(preferences.getString(KEY_AOD_AUTO_ACTIVATION, AodAutoActivation.NEVER.name)!!)
        }.getOrDefault(AodAutoActivation.NEVER)
    )
        private set

    var widgetBackgroundMode by mutableStateOf(
        runCatching {
            WidgetBackgroundMode.valueOf(
                preferences.getString(KEY_WIDGET_BACKGROUND_MODE, WidgetBackgroundMode.BLUR.name)!!
            )
        }.getOrDefault(WidgetBackgroundMode.BLUR)
    )
        private set

    var widgetScrimOpacity by mutableFloatStateOf(preferences.getFloat(KEY_WIDGET_SCRIM_OPACITY, 45f))
        private set

    var widgetCornerRadius by mutableFloatStateOf(preferences.getFloat(KEY_WIDGET_CORNER_RADIUS, 20f))
        private set

    var widgetShowProgressBar by mutableStateOf(preferences.getBoolean(KEY_WIDGET_PROGRESS_BAR, true))
        private set

    var widgetContentMode by mutableStateOf(
        runCatching {
            WidgetContentMode.valueOf(
                preferences.getString(KEY_WIDGET_CONTENT_MODE, WidgetContentMode.TITLE_ARTIST.name)!!
            )
        }.getOrDefault(WidgetContentMode.TITLE_ARTIST)
    )
        private set

    var showCodecOnPlayer by mutableStateOf(preferences.getBoolean(KEY_SHOW_CODEC_ON_PLAYER, true))
        private set

    var miniPlayerStyle by mutableStateOf(
        runCatching {
            MiniPlayerStyle.valueOf(preferences.getString(KEY_MINI_PLAYER_STYLE, MiniPlayerStyle.LIQUID_GLASS.name)!!)
        }.getOrDefault(MiniPlayerStyle.LIQUID_GLASS)
    )
        private set

    var gestureSwipeDownToClose by mutableStateOf(preferences.getBoolean(KEY_GESTURE_SWIPE_DOWN_CLOSE, true))
        private set
    var gestureSwipeUpToLyrics by mutableStateOf(preferences.getBoolean(KEY_GESTURE_SWIPE_UP_LYRICS, true))
        private set
    var gestureSwipeLeftNext by mutableStateOf(preferences.getBoolean(KEY_GESTURE_SWIPE_LEFT_NEXT, true))
        private set
    var gestureSwipeRightPrevious by mutableStateOf(preferences.getBoolean(KEY_GESTURE_SWIPE_RIGHT_PREVIOUS, true))
        private set

    fun updateAppLook(value: AppLook) {
        appLook = value
        preferences.edit().putString(KEY_APP_LOOK, value.name).apply()
    }

    fun updateThemeMode(value: ThemeMode) {
        themeMode = value
        preferences.edit().putString(KEY_THEME_MODE, value.name).apply()
    }

    fun updateDynamicColor(value: Boolean) {
        dynamicColor = value
        preferences.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply()
    }

    fun updatePureBlack(value: Boolean) {
        pureBlack = value
        preferences.edit().putBoolean(KEY_PURE_BLACK, value).apply()
    }

    fun updateUseArtworkColors(value: Boolean) {
        useArtworkColors = value
        preferences.edit().putBoolean(KEY_ARTWORK_COLORS, value).apply()
    }

    fun updateShowHomeChips(value: Boolean) {
        showHomeChips = value
        preferences.edit().putBoolean(KEY_HOME_CHIPS, value).apply()
    }

    fun updateShowSpotifyContent(value: Boolean) {
        showSpotifyContent = value
        preferences.edit().putBoolean(KEY_SPOTIFY_CONTENT, value).apply()
    }

    fun isSpotifySectionVisible(title: String?): Boolean {
        if (!showSpotifyContent) return false
        val key = normalizeSpotifySection(title)
        return key.isBlank() || !spotifyHiddenSections.contains(key)
    }

    fun updateSpotifySectionVisibility(title: String, visible: Boolean) {
        val key = normalizeSpotifySection(title)
        if (key.isBlank()) return
        val next = spotifyHiddenSections.toMutableSet().apply {
            if (visible) remove(key) else add(key)
        }.toSet()
        spotifyHiddenSections = next
        preferences.edit().putStringSet(KEY_SPOTIFY_HIDDEN_SECTIONS, next).apply()
    }

    private fun normalizeSpotifySection(title: String?): String =
        title.orEmpty().trim().lowercase().replace(SpotifySectionWhitespaceRegex, " ")

    fun updateThumbnailCornerRadius(value: Float) {
        thumbnailCornerRadius = value.coerceIn(0f, 28f)
        preferences.edit().putFloat(KEY_THUMBNAIL_RADIUS, thumbnailCornerRadius).apply()
    }

    fun updateLyricsMotion(value: LyricsMotion) {
        lyricsMotion = value
        preferences.edit().putString(KEY_LYRICS_MOTION, value.name).apply()
    }

    fun updateLyricsTextSize(value: Float) {
        lyricsTextSize = value.coerceIn(18f, 34f)
        preferences.edit().putFloat(KEY_LYRICS_TEXT_SIZE, lyricsTextSize).apply()
    }

    fun updateLyricsLineSpacing(value: Float) {
        lyricsLineSpacing = value.coerceIn(8f, 32f)
        preferences.edit().putFloat(KEY_LYRICS_LINE_SPACING, lyricsLineSpacing).apply()
    }

    fun updatePlayerSliderStyle(value: PlayerSliderStyle) {
        playerSliderStyle = value
        preferences.edit().putString(KEY_PLAYER_SLIDER_STYLE, value.name).apply()
    }

    fun updatePlayerDesign(value: PlayerDesign) {
        playerDesign = value
        preferences.edit().putString(KEY_PLAYER_DESIGN, value.name).apply()
    }

    fun updateAppFont(value: AppFont) {
        appFont = value
        preferences.edit().putString(KEY_APP_FONT, value.name).apply()
    }

    fun updateLiquidGlassEnabled(value: Boolean) {
        liquidGlassEnabled = value
        preferences.edit().putBoolean(KEY_LIQUID_GLASS, value).apply()
    }

    fun updateStartupAnimationEnabled(value: Boolean) {
        startupAnimationEnabled = value
        preferences.edit().putBoolean(KEY_STARTUP_ANIMATION, value).apply()
    }

    fun updateHighPerformanceMode(value: Boolean) {
        highPerformanceMode = value
        preferences.edit().putBoolean(KEY_HIGH_PERFORMANCE_MODE, value).apply()
    }

    fun updatePerformanceRefreshRate(value: Int) {
        val normalized = value.takeIf { it in 50..240 } ?: DEFAULT_PERFORMANCE_REFRESH_RATE
        performanceRefreshRate = normalized
        preferences.edit().putInt(KEY_PERFORMANCE_REFRESH_RATE, normalized).apply()
    }

    fun updateAodStyle(value: AodStyle) {
        aodStyle = value
        preferences.edit().putString(KEY_AOD_STYLE, value.name).apply()
    }

    fun updateAodAutoActivation(value: AodAutoActivation) {
        aodAutoActivation = value
        preferences.edit().putString(KEY_AOD_AUTO_ACTIVATION, value.name).apply()
    }

    fun updateWidgetBackgroundMode(value: WidgetBackgroundMode) {
        widgetBackgroundMode = value
        preferences.edit().putString(KEY_WIDGET_BACKGROUND_MODE, value.name).apply()
    }

    fun updateWidgetScrimOpacity(value: Float) {
        widgetScrimOpacity = value.coerceIn(0f, 100f)
        preferences.edit().putFloat(KEY_WIDGET_SCRIM_OPACITY, widgetScrimOpacity).apply()
    }

    fun updateWidgetCornerRadius(value: Float) {
        widgetCornerRadius = value.coerceIn(0f, 32f)
        preferences.edit().putFloat(KEY_WIDGET_CORNER_RADIUS, widgetCornerRadius).apply()
    }

    fun updateWidgetShowProgressBar(value: Boolean) {
        widgetShowProgressBar = value
        preferences.edit().putBoolean(KEY_WIDGET_PROGRESS_BAR, value).apply()
    }

    fun updateWidgetContentMode(value: WidgetContentMode) {
        widgetContentMode = value
        preferences.edit().putString(KEY_WIDGET_CONTENT_MODE, value.name).apply()
    }


    fun updateShowCodecOnPlayer(value: Boolean) {
        showCodecOnPlayer = value
        preferences.edit().putBoolean(KEY_SHOW_CODEC_ON_PLAYER, value).apply()
    }

    fun updateMiniPlayerStyle(value: MiniPlayerStyle) {
        miniPlayerStyle = value
        preferences.edit().putString(KEY_MINI_PLAYER_STYLE, value.name).apply()
    }

    fun updateGestureSwipeDownToClose(value: Boolean) {
        gestureSwipeDownToClose = value
        preferences.edit().putBoolean(KEY_GESTURE_SWIPE_DOWN_CLOSE, value).apply()
    }

    fun updateGestureSwipeUpToLyrics(value: Boolean) {
        gestureSwipeUpToLyrics = value
        preferences.edit().putBoolean(KEY_GESTURE_SWIPE_UP_LYRICS, value).apply()
    }

    fun updateGestureSwipeLeftNext(value: Boolean) {
        gestureSwipeLeftNext = value
        preferences.edit().putBoolean(KEY_GESTURE_SWIPE_LEFT_NEXT, value).apply()
    }

    fun updateGestureSwipeRightPrevious(value: Boolean) {
        gestureSwipeRightPrevious = value
        preferences.edit().putBoolean(KEY_GESTURE_SWIPE_RIGHT_PREVIOUS, value).apply()
    }

    companion object {
        private const val KEY_APP_LOOK = "app_look"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_PURE_BLACK = "pure_black"
        private const val KEY_ARTWORK_COLORS = "artwork_colors"
        private const val KEY_HOME_CHIPS = "home_chips"
        private const val KEY_SPOTIFY_CONTENT = "spotify_content"
        private const val KEY_SPOTIFY_HIDDEN_SECTIONS = "spotify_hidden_sections"
        private const val KEY_THUMBNAIL_RADIUS = "thumbnail_corner_radius"
        private const val KEY_LYRICS_MOTION = "lyrics_motion"
        private const val KEY_LYRICS_TEXT_SIZE = "lyrics_text_size"
        private const val KEY_LYRICS_LINE_SPACING = "lyrics_line_spacing"
        private const val KEY_PLAYER_SLIDER_STYLE = "player_slider_style"
        private const val KEY_PLAYER_DESIGN = "player_design"
        private const val KEY_APP_FONT = "app_font"
        private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
        private const val KEY_STARTUP_ANIMATION = "startup_animation_enabled"
        private const val KEY_HIGH_PERFORMANCE_MODE = "high_performance_mode"
        private const val KEY_PERFORMANCE_REFRESH_RATE = "performance_refresh_rate"
        private const val DEFAULT_PERFORMANCE_REFRESH_RATE = 120
        private const val KEY_AOD_STYLE = "aod_style"
        private const val KEY_AOD_AUTO_ACTIVATION = "aod_auto_activation"
        private const val KEY_WIDGET_BACKGROUND_MODE = "widget_background_mode"
        private const val KEY_WIDGET_SCRIM_OPACITY = "widget_scrim_opacity"
        private const val KEY_WIDGET_CORNER_RADIUS = "widget_corner_radius"
        private const val KEY_WIDGET_PROGRESS_BAR = "widget_progress_bar"
        private const val KEY_WIDGET_CONTENT_MODE = "widget_content_mode"
        private const val KEY_SHOW_CODEC_ON_PLAYER = "show_codec_on_player"
        private const val KEY_MINI_PLAYER_STYLE = "mini_player_style"
        private const val KEY_GESTURE_SWIPE_DOWN_CLOSE = "gesture_swipe_down_close"
        private const val KEY_GESTURE_SWIPE_UP_LYRICS = "gesture_swipe_up_lyrics"
        private const val KEY_GESTURE_SWIPE_LEFT_NEXT = "gesture_swipe_left_next"
        private const val KEY_GESTURE_SWIPE_RIGHT_PREVIOUS = "gesture_swipe_right_previous"

        fun create(context: Context) = AppearanceSettings(context.applicationContext)
    }
}

val LocalAppearanceSettings = compositionLocalOf<AppearanceSettings> {
    error("AppearanceSettings no está disponible")
}

@Composable
fun rememberAppearanceSettings(): AppearanceSettings {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember { AppearanceSettings.create(context) }
}
