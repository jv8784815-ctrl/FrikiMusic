/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.frikimusic.data.model.Song

const val StationArtworkAspectRatio = 16f / 9f

fun Song.stationArtworkCandidates(): List<String> = buildList {
    val own = thumbnailUrl.trim()
    if (own.isNotEmpty()) add(if (own.startsWith("//")) "https:$own" else own)
    if (videoId.isNotBlank()) {
        add("https://i.ytimg.com/vi/$videoId/maxresdefault_live.jpg")
        add("https://i.ytimg.com/vi/$videoId/hq720_live.jpg")
        add("https://i.ytimg.com/vi/$videoId/hqdefault_live.jpg")
        add("https://i.ytimg.com/vi/$videoId/hqdefault.jpg")
    }
}.distinct()

@Composable
fun StationArtworkContent(
    song: Song,
    modifier: Modifier = Modifier,
    compactBadge: Boolean = false,
    badgePadding: Dp = 8.dp,
    showBadge: Boolean = true,
) {
    val context = LocalContext.current
    val candidates = remember(song.videoId, song.thumbnailUrl) { song.stationArtworkCandidates() }
    var index by remember(candidates) { mutableIntStateOf(0) }
    Box(modifier = modifier) {
        val url = candidates.getOrNull(index)
        if (url != null) {
            val request = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { if (index < candidates.lastIndex) index += 1 },
            )
        }
        if (showBadge) {
            StationBadge(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(badgePadding),
                compact = compactBadge,
            )
        }
    }
}

@Composable
fun StationArtwork(
    song: Song,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    compactBadge: Boolean = false,
    badgePadding: Dp = 8.dp,
) {
    StationArtworkContent(
        song = song,
        compactBadge = compactBadge,
        badgePadding = badgePadding,
        modifier = modifier
            .aspectRatio(StationArtworkAspectRatio)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF25283A)),
    )
}
