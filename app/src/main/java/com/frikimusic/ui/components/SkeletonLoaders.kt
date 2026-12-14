/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

 
 
 
private val LocalSharedShimmerOffset = staticCompositionLocalOf<State<Float>?> { null }

 



@Composable
private fun rememberShimmerOffset(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shimmerTransition")
    return transition.animateFloat(
        initialValue = -400f,
        targetValue = 800f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerTranslate",
    )
}

@Composable
fun ShimmerBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
) {
    val offset = LocalSharedShimmerOffset.current ?: rememberShimmerOffset()
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
     
    val brush = remember(base, highlight) {
        Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(-200f, 0f),
            end = Offset(0f, 200f),
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val t = offset.value
                translate(left = t) {
                    drawRect(brush = brush, topLeft = Offset(-t, 0f), size = size)
                }
            }
    )
}

@Composable
private fun SharedShimmer(content: @Composable () -> Unit) {
    val offset = rememberShimmerOffset()
    CompositionLocalProvider(LocalSharedShimmerOffset provides offset, content = content)
}

 
@Composable
fun SongRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBlock(modifier = Modifier.size(48.dp), shape = RoundedCornerShape(8.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            ShimmerBlock(modifier = Modifier.fillMaxWidth(0.6f).height(14.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerBlock(modifier = Modifier.fillMaxWidth(0.35f).height(12.dp))
        }
    }
}

 
@Composable
fun SongListSkeleton(modifier: Modifier = Modifier, rows: Int = 8) {
    SharedShimmer {
        SongListSkeletonContent(modifier, rows)
    }
}

@Composable
private fun SongListSkeletonContent(modifier: Modifier, rows: Int) {
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(rows) { SongRowSkeleton() }
    }
}

 
@Composable
fun SearchResultsSkeleton(modifier: Modifier = Modifier) {
    SharedShimmer {
        Column(modifier = modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                ShimmerBlock(modifier = Modifier.width(60.dp).height(16.dp), shape = RoundedCornerShape(50))
                ShimmerBlock(modifier = Modifier.width(90.dp).height(16.dp), shape = RoundedCornerShape(50))
                ShimmerBlock(modifier = Modifier.width(80.dp).height(16.dp), shape = RoundedCornerShape(50))
            }
            SongListSkeletonContent(Modifier, rows = 7)
        }
    }
}

 
@Composable
fun SongCardSkeleton(size: Dp = 142.dp, modifier: Modifier = Modifier) {
    Column(modifier = modifier.width(size)) {
        ShimmerBlock(modifier = Modifier.size(size), shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(8.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp))
        Spacer(Modifier.height(6.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.5f).height(12.dp))
    }
}

 
@Composable
fun SongRailSkeleton(modifier: Modifier = Modifier, cardSize: Dp = 142.dp, count: Int = 4) {
    SharedShimmer {
        SongRailSkeletonContent(modifier, cardSize, count)
    }
}

@Composable
private fun SongRailSkeletonContent(modifier: Modifier, cardSize: Dp, count: Int) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(count) { SongCardSkeleton(size = cardSize) }
    }
}

 
@Composable
fun ArtistCircleSkeleton(modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(104.dp)) {
        ShimmerBlock(modifier = Modifier.size(100.dp), shape = CircleShape)
        Spacer(Modifier.height(10.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
    }
}

@Composable
fun ArtistRowSkeleton(modifier: Modifier = Modifier, count: Int = 5) {
    SharedShimmer {
        ArtistRowSkeletonContent(modifier, count)
    }
}

@Composable
private fun ArtistRowSkeletonContent(modifier: Modifier, count: Int) {
    Row(modifier = modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        repeat(count) { ArtistCircleSkeleton() }
    }
}
