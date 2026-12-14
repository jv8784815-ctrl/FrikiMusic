/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.frikimusic.MainActivity
import com.frikimusic.R
import com.frikimusic.ui.theme.WidgetBackgroundMode
import com.frikimusic.ui.theme.WidgetContentMode

val KEY_TITLE = stringPreferencesKey("title")
val KEY_ARTIST = stringPreferencesKey("artist")
val KEY_LYRIC = stringPreferencesKey("lyric")
val KEY_IS_PLAYING = booleanPreferencesKey("is_playing")
val KEY_HAS_SONG = booleanPreferencesKey("has_song")
val KEY_PROGRESS = longPreferencesKey("progress")
val KEY_DURATION = longPreferencesKey("duration")

class FrikiMusicPlayerWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            WidgetContent(context)
        }
    }

    @Composable
    private fun WidgetContent(context: Context) {
        val prefs = currentState<Preferences>()
        val title = prefs[KEY_TITLE] ?: ""
        val artist = prefs[KEY_ARTIST] ?: ""
        val lyric = prefs[KEY_LYRIC] ?: ""
        val isPlaying = prefs[KEY_IS_PLAYING] ?: false
        val hasSong = prefs[KEY_HAS_SONG] ?: false
        val progress = prefs[KEY_PROGRESS] ?: 0L
        val duration = prefs[KEY_DURATION] ?: 0L

        val appearance = context.getSharedPreferences("appearance_settings", Context.MODE_PRIVATE)
        val backgroundMode = runCatching {
            WidgetBackgroundMode.valueOf(
                appearance.getString("widget_background_mode", WidgetBackgroundMode.BLUR.name)!!
            )
        }.getOrDefault(WidgetBackgroundMode.BLUR)
        val scrimOpacity = (appearance.getFloat("widget_scrim_opacity", 45f) / 100f).coerceIn(0f, 1f)
        val cornerRadius = appearance.getFloat("widget_corner_radius", 20f)
        val showProgressBar = appearance.getBoolean("widget_progress_bar", true)
        val contentMode = runCatching {
            WidgetContentMode.valueOf(
                appearance.getString("widget_content_mode", WidgetContentMode.TITLE_ARTIST.name)!!
            )
        }.getOrDefault(WidgetContentMode.TITLE_ARTIST)

        val artworkBitmap = WidgetArtworkCache.bitmap
        val dominantArtworkColor = WidgetArtworkCache.dominantColor

        val fallbackColor = 0xFF121212.toInt()
        val backgroundColor = when (backgroundMode) {
            WidgetBackgroundMode.SOLID_COLOR -> fallbackColor
            WidgetBackgroundMode.DOMINANT_COLOR -> dominantArtworkColor ?: fallbackColor
            WidgetBackgroundMode.BLUR -> fallbackColor
        }

        val subtitle = when {
            !hasSong -> "Nada reproduciéndose"
            contentMode == WidgetContentMode.LYRICS && lyric.isNotBlank() -> lyric
            else -> artist
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(cornerRadius.coerceIn(0f, 32f).dp)
                .background(ColorProvider(Color(backgroundColor)))
                .clickable(actionStartActivity<MainActivity>())
        ) {
            if (backgroundMode == WidgetBackgroundMode.BLUR && artworkBitmap != null) {
                Image(
                    provider = ImageProvider(artworkBitmap),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(ColorProvider(Color.Black.copy(alpha = scrimOpacity)))
                ) {}
            }

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(14.dp),
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(52.dp)
                            .cornerRadius(12.dp)
                            .background(ColorProvider(Color.White.copy(alpha = 0.08f))),
                    ) {
                        if (artworkBitmap != null) {
                            Image(
                                provider = ImageProvider(artworkBitmap),
                                contentDescription = null,
                                modifier = GlanceModifier.fillMaxSize().cornerRadius(12.dp),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.width(12.dp))

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (hasSong) title else "FrikiMusic",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            ),
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = subtitle,
                            maxLines = if (contentMode == WidgetContentMode.LYRICS) 2 else 1,
                            style = TextStyle(
                                color = ColorProvider(Color.White.copy(alpha = 0.75f)),
                                fontSize = 12.sp,
                            ),
                        )
                    }

                    IconButton(R.drawable.ic_widget_previous, "Anterior", PreviousAction::class.java)
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    IconButton(
                        if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                        if (isPlaying) "Pausar" else "Reproducir",
                        PlayPauseAction::class.java,
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    IconButton(R.drawable.ic_widget_next, "Siguiente", NextAction::class.java)
                }

                if (showProgressBar && hasSong && duration > 0L) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp),
                        progress = (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
                        color = ColorProvider(Color.White),
                        backgroundColor = ColorProvider(Color.White.copy(alpha = 0.2f)),
                    )
                }
            }
        }
    }

    @Composable
    private fun IconButton(
        iconRes: Int,
        label: String,
        action: Class<out ActionCallback>,
    ) {
        Box(
            modifier = GlanceModifier
                .size(36.dp)
                .cornerRadius(18.dp)
                .background(ColorProvider(Color.White.copy(alpha = 0.12f)))
                .clickable(actionRunCallback(action)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = label,
                modifier = GlanceModifier.size(18.dp),
            )
        }
    }
}
