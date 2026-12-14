/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.frikimusic.data.model.Song
import com.frikimusic.ui.viewmodel.ArtistStat
import com.frikimusic.ui.viewmodel.ListeningSummary
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SongStat

private val ShareBlack = Color(0xFF050506)
private val ShareInk = TestPlayerInk

private fun shareHeadline(option: OptionStats): String = when (option) {
    OptionStats.WEEKS -> "Tu semana"
    OptionStats.MONTHS -> "Tu mes"
    OptionStats.YEARS -> "Tu año"
    OptionStats.CONTINUOUS -> "Tu resumen"
}

@Composable
private fun ShareFrame(
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .width(320.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ShareBlack)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.width * 1.2f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height),
                        radius = size.width * 0.9f,
                    ),
                )
            },
    ) {
        content()
    }
}

@Composable
private fun ShareHeader(right: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "FRIKIMUSIC",
            style = TestType.labelLarge.copy(fontSize = 10.sp, letterSpacing = 0.34.em),
            color = ShareInk.copy(alpha = 0.9f),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = right.uppercase(),
            style = TestType.label,
            color = ShareInk.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(14.dp))
    TestHairline(ink = ShareInk, alpha = 0.18f)
}

@Composable
private fun ShareFooter(accent: Color) {
    TestHairline(ink = ShareInk, alpha = 0.14f)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(text = "frikimusic.org", style = TestType.mono.copy(fontSize = 10.sp), color = ShareInk.copy(alpha = 0.6f))
        Spacer(Modifier.weight(1f))
        Text(text = "Escucha con calma.", style = TestType.aside.copy(fontSize = 13.sp), color = ShareInk.copy(alpha = 0.5f))
    }
}

@Composable
private fun ShareFigure(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = TestDisplay,
                fontWeight = FontWeight.W400,
                fontSize = 26.sp,
                lineHeight = 28.sp,
            ),
            color = ShareInk,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = TestType.label.copy(fontSize = 6.5.sp, letterSpacing = 0.12.em),
            color = ShareInk.copy(alpha = 0.55f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ShareRule() {
    Box(
        Modifier
            .fillMaxHeight()
            .width(0.75.dp)
            .padding(vertical = 12.dp)
            .background(ShareInk.copy(alpha = 0.16f)),
    )
}

@Composable
internal fun TestPeriodShareCard(
    option: OptionStats,
    periodLabel: String,
    summary: ListeningSummary,
    topArtist: ArtistStat?,
    topSong: SongStat?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val totalMinutes = summary.totalTimeListenedSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    ShareFrame(accent = accentColor, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            ShareHeader(right = option.label)
            Spacer(Modifier.height(26.dp))
            Text(
                text = shareHeadline(option),
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W300,
                    fontSize = 40.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-0.02).em,
                ),
                color = ShareInk,
            )
            Text(
                text = "en sonido",
                style = TextStyle(
                    fontFamily = TestSerifItalic,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.W400,
                    fontSize = 28.sp,
                    lineHeight = 30.sp,
                ),
                color = lerp(ShareInk, accentColor, 0.5f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = periodLabel.uppercase(),
                style = TestType.label,
                color = ShareInk.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (hours > 0L) hours.toString() else minutes.toString(),
                    style = TextStyle(
                        fontFamily = TestDisplay,
                        fontWeight = FontWeight.W300,
                        fontSize = 104.sp,
                        lineHeight = 96.sp,
                        letterSpacing = (-0.03).em,
                    ),
                    color = ShareInk,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text(
                        text = if (hours > 0L) "horas" else "minutos",
                        style = TestType.aside.copy(fontSize = 22.sp, lineHeight = 26.sp),
                        color = accentColor,
                    )
                    if (hours > 0L) {
                        Text(text = "%02d MIN".format(minutes), style = TestType.mono, color = ShareInk.copy(alpha = 0.6f))
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            TestHairline(ink = ShareInk, alpha = 0.16f)
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                ShareFigure(summary.totalPlayCount.toString(), "REPRODUCCIONES", Modifier.weight(1f))
                ShareRule()
                ShareFigure(summary.uniqueSongsCount.toString(), "CANCIONES", Modifier.weight(1f))
                ShareRule()
                ShareFigure(summary.uniqueArtistsCount.toString(), "ARTISTAS", Modifier.weight(1f))
            }
            TestHairline(ink = ShareInk, alpha = 0.16f)

            if (topSong != null || topArtist != null) {
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (topSong != null) {
                        Column(Modifier.weight(1f)) {
                            Text(text = "CANCIÓN Nº 1", style = TestType.label.copy(fontSize = 7.5.sp), color = accentColor)
                            Spacer(Modifier.height(8.dp))
                            TestMatted(modifier = Modifier.fillMaxWidth(), gap = 5.dp, keyline = ShareInk.copy(alpha = 0.26f)) {
                                TestCover(
                                    url = topSong.thumbnailUrl,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                    corner = 2.dp,
                                    pixels = 400,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = topSong.title,
                                style = TestType.cardTitle.copy(fontSize = 16.sp, lineHeight = 18.sp),
                                color = ShareInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (topArtist != null) {
                        Column(Modifier.weight(1f)) {
                            Text(text = "ARTISTA Nº 1", style = TestType.label.copy(fontSize = 7.5.sp), color = accentColor)
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.padding(5.75.dp)) {
                                TestCover(
                                    url = topArtist.thumbnailUrl,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                    corner = 2.dp,
                                    pixels = 400,
                                    grayscale = true,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = topArtist.name,
                                style = TestType.cardTitle.copy(fontSize = 16.sp, lineHeight = 18.sp),
                                color = ShareInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            ShareFooter(accent = accentColor)
        }
    }
}

@Composable
internal fun TestSongShareCard(
    song: Song,
    plays: Int,
    listenedSeconds: Int,
    rank: Int?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val totalMinutes = listenedSeconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    ShareFrame(accent = accentColor, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            ShareHeader(right = if (rank != null) "En tu top" else "Tu canción")
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth()) {
                TestMatted(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(236.dp),
                    gap = 9.dp,
                    keyline = ShareInk.copy(alpha = 0.28f),
                ) {
                    TestCover(
                        url = song.thumbnailUrl,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        corner = 2.dp,
                        pixels = 720,
                        description = song.title,
                    )
                }
                if (rank != null) {
                    Text(
                        text = "Nº $rank",
                        style = TextStyle(
                            fontFamily = TestDisplay,
                            fontWeight = FontWeight.W300,
                            fontSize = 64.sp,
                            lineHeight = 64.sp,
                            drawStyle = Stroke(width = 1.2f),
                        ),
                        color = ShareInk.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.BottomStart),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = song.title,
                style = TextStyle(
                    fontFamily = TestDisplay,
                    fontWeight = FontWeight.W500,
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.01).em,
                ),
                color = ShareInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artist.ifBlank { "Artista desconocido" },
                style = TestType.aside.copy(fontSize = 18.sp, lineHeight = 22.sp),
                color = lerp(ShareInk, accentColor, 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            TestHairline(ink = ShareInk, alpha = 0.16f)
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                ShareFigure(
                    value = plays.toString(),
                    label = if (plays == 1) "REPRODUCCIÓN" else "REPRODUCCIONES",
                    modifier = Modifier.weight(1f),
                )
                ShareRule()
                ShareFigure(
                    value = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                    label = "ESCUCHADAS",
                    modifier = Modifier.weight(1f),
                )
            }
            TestHairline(ink = ShareInk, alpha = 0.16f)
            Spacer(Modifier.height(28.dp))
            ShareFooter(accent = accentColor)
        }
    }
}
