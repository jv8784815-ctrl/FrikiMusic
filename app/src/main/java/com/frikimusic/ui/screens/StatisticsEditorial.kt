package com.frikimusic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.ui.viewmodel.ArtistStat
import com.frikimusic.ui.viewmodel.ListeningSummary
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SongStat
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

internal val StatsEdge = 22.dp

private val CountEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SpanishNumbers: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es"))

private fun twoDigits(n: Int): String = if (n < 10) "0$n" else n.toString()

/** Sube de 0 al valor la primera vez y de un periodo al siguiente cuando cambia el filtro. */
@Composable
private fun rememberCountUp(target: Long, durationMs: Int = 1_100, delayMs: Int = 0): Long {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(target.toFloat(), tween(durationMs, delayMillis = delayMs, easing = CountEasing))
    }
    return anim.value.roundToLong()
}

@Composable
private fun CountUp(
    target: Long,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Light,
    delayMs: Int = 0,
) {
    val shown = rememberCountUp(target, delayMs = delayMs)
    Text(
        text = SpanishNumbers.format(shown),
        modifier = modifier,
        maxLines = 1,
        style = TextStyle(
            fontSize = fontSize,
            lineHeight = fontSize * 1.08f,
            fontWeight = weight,
            letterSpacing = (-0.04f * fontSize.value).sp,
            fontFeatureSettings = "tnum",
            color = color,
        ),
    )
}

@Composable
private fun Hairline(modifier: Modifier = Modifier, alpha: Float = 0.10f) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = alpha)))
}

@Composable
internal fun StatsHeading(
    number: Int,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.fillMaxWidth().padding(horizontal = StatsEdge)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(8.dp))
            Text(
                text = twoDigits(number),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp,
                color = accent,
            )
            Spacer(Modifier.weight(1f))
            if (trailing != null) {
                Text(trailing, fontSize = 12.sp, color = ink.copy(alpha = 0.5f), maxLines = 1)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = title,
            fontSize = 27.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.6).sp,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(26.dp).height(1.dp).background(accent))
            Hairline(Modifier.weight(1f))
        }
    }
}

/** Selector de rango: pestañas de texto con subrayado, y debajo los periodos. */
@Composable
internal fun StatsRange(
    selectedOption: OptionStats,
    selectedIndex: Int,
    chipLabels: List<Pair<Int, String>>,
    accent: Color,
    onOptionSelected: (OptionStats) -> Unit,
    onChipIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = StatsEdge),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            OptionStats.entries.forEach { option ->
                val picked = option == selectedOption
                val underline by animateDpAsState(if (picked) 22.dp else 0.dp, tween(260), label = "tab")
                Column(
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onOptionSelected(option) },
                ) {
                    Text(
                        text = option.label,
                        fontSize = 18.sp,
                        fontWeight = if (picked) FontWeight.Medium else FontWeight.Light,
                        color = if (picked) ink else ink.copy(alpha = 0.36f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(underline).height(2.dp).background(accent))
                }
            }
        }
        if (chipLabels.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = StatsEdge),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(chipLabels, key = { it.first }) { (index, label) ->
                    val picked = index == selectedIndex
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onChipIndexChanged(index) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (picked) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (picked) FontWeight.Medium else FontWeight.Normal,
                            color = if (picked) ink else ink.copy(alpha = 0.5f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeHero(seconds: Long, ink: Color) {
    val shown = rememberCountUp(seconds, durationMs = 1_400)
    val hours = shown / 3_600
    val minutes = (shown % 3_600) / 60
    val unit = SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Light, letterSpacing = 0.sp, color = ink.copy(alpha = 0.5f))
    Text(
        text = buildAnnotatedString {
            if (hours > 0) {
                append(SpanishNumbers.format(hours))
                withStyle(unit) { append("h ") }
                append(if (minutes < 10) "0$minutes" else minutes.toString())
            } else {
                append(minutes.toString())
            }
            withStyle(unit) { append("m") }
        },
        maxLines = 1,
        style = TextStyle(
            fontSize = 76.sp,
            lineHeight = 80.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-3).sp,
            fontFeatureSettings = "tnum",
            color = ink,
        ),
    )
}

@Composable
private fun GridCell(value: Long, label: String, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.padding(vertical = 18.dp)) {
        CountUp(value, fontSize = 44.sp, color = ink)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 12.5.sp, color = ink.copy(alpha = 0.58f), maxLines = 1)
    }
}

@Composable
private fun GridRow(
    leftValue: Long,
    leftLabel: String,
    rightValue: Long,
    rightLabel: String,
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        GridCell(leftValue, leftLabel, Modifier.weight(1f))
        Box(Modifier.fillMaxHeight().width(1.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)))
        GridCell(rightValue, rightLabel, Modifier.weight(1f).padding(start = 20.dp))
    }
}

/** Cuadrícula editorial: una cifra grande de tiempo y cuatro celdas separadas por filetes. */
@Composable
internal fun StatsGrid(
    summary: ListeningSummary,
    option: OptionStats,
    periodLabel: String,
    accent: Color,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier.fillMaxWidth().padding(horizontal = StatsEdge)) {
        Text(
            text = "Tiempo escuchado · $periodLabel",
            fontSize = 12.5.sp,
            color = ink.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        TimeHero(summary.totalTimeListenedSeconds, ink)
        Spacer(Modifier.height(14.dp))
        Hairline()
        GridRow(
            summary.totalPlayCount.toLong(), "reproducciones",
            summary.uniqueSongsCount.toLong(), "canciones distintas",
        )
        Hairline()
        GridRow(
            summary.uniqueArtistsCount.toLong(), "artistas",
            summary.uniqueAlbumsCount.toLong(), "álbumes",
        )
        Hairline()
        TextButton(onClick = onShare, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
            Spacer(Modifier.width(8.dp))
            Text(
                text = when (option) {
                    OptionStats.WEEKS -> "Compartir tu semana"
                    OptionStats.MONTHS -> "Compartir tu mes"
                    OptionStats.YEARS -> "Compartir tu año"
                    OptionStats.CONTINUOUS -> "Compartir resumen"
                },
                color = accent,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun FavoriteTile(
    label: String,
    main: String,
    sub: String,
    imageUrl: String?,
    circle: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val shape = if (circle) CircleShape else RoundedCornerShape(6.dp)
    Column(modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl.artworkAtSize(512),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = accent, maxLines = 1)
        Text(
            main,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(sub, fontSize = 12.5.sp, color = ink.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun StatsFavorites(
    topArtist: ArtistStat?,
    topSong: SongStat?,
    accent: Color,
    onArtistClick: (String) -> Unit,
    onSongClick: (SongStat) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (topArtist == null && topSong == null) return
    Row(
        modifier.fillMaxWidth().padding(horizontal = StatsEdge),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (topArtist != null) {
            FavoriteTile(
                label = "Artista",
                main = topArtist.name,
                sub = "${playCountLabel(topArtist.plays)} · ${formatDuration(topArtist.listenedSeconds.toLong())}",
                imageUrl = topArtist.thumbnailUrl.ifBlank { null },
                circle = true,
                accent = accent,
                onClick = { onArtistClick(topArtist.name) },
                modifier = Modifier.weight(1f),
            )
        }
        if (topSong != null) {
            FavoriteTile(
                label = "Canción",
                main = topSong.title,
                sub = "${playCountLabel(topSong.plays)} · ${formatDuration(topSong.listenedSeconds.toLong())}",
                imageUrl = topSong.thumbnailUrl,
                circle = false,
                accent = accent,
                onClick = { onSongClick(topSong) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Fila de ranking: posición, portada, título, veces escuchada (que sube) y una barra proporcional al número 1. */
@Composable
internal fun StatsRankRow(
    song: SongStat,
    rank: Int,
    maxPlays: Int,
    accent: Color,
    onClick: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val fraction = remember { Animatable(0f) }
    val target = if (maxPlays > 0) song.plays.toFloat() / maxPlays else 0f
    LaunchedEffect(target) {
        fraction.animateTo(target, tween(900, delayMillis = (rank.coerceAtMost(10) - 1) * 45, easing = CountEasing))
    }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = StatsEdge, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = twoDigits(rank),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = if (rank <= 3) accent else ink.copy(alpha = 0.34f),
                modifier = Modifier.width(30.dp),
            )
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(192),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 12.5.sp, color = ink.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                CountUp(song.plays.toLong(), fontSize = 24.sp, color = if (rank <= 3) accent else ink, delayMs = (rank.coerceAtMost(10) - 1) * 45)
                Text(
                    text = if (song.plays == 1) "vez" else "veces",
                    fontSize = 11.sp,
                    color = ink.copy(alpha = 0.5f),
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Share,
                    contentDescription = "Compartir estadísticas de ${song.title}",
                    tint = ink.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            Modifier
                .padding(start = StatsEdge + 44.dp, end = StatsEdge)
                .fillMaxWidth()
                .height(2.dp)
                .background(ink.copy(alpha = 0.06f))
                .drawBehind {
                    drawRect(accent.copy(alpha = 0.75f), size = Size(size.width * fraction.value, size.height))
                },
        )
    }
}
