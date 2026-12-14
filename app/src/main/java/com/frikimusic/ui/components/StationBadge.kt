/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun BroadcastWaveIcon(scale: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp * scale, 14.dp * scale)) {
        val c = center
        val strokeWidth = 1.7.dp.toPx() * scale
        drawCircle(color = Color.White, radius = 2.1.dp.toPx() * scale, center = c)
        for (radiusDp in listOf(4.8f, 7.8f)) {
            val r = radiusDp.dp.toPx() * scale
            val topLeft = Offset(c.x - r, c.y - r)
            val arcSize = Size(r * 2f, r * 2f)
            drawArc(
                color = Color.White,
                startAngle = -38f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawArc(
                color = Color.White,
                startAngle = 142f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun StationBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scale = if (compact) 0.75f else 1f
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 5.dp else 7.dp))
            .background(StationRedColor)
            .padding(
                horizontal = if (compact) 5.dp else 8.dp,
                vertical = if (compact) 2.dp else 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BroadcastWaveIcon(scale = scale)
        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
        Text(
            text = "ESTACIÓN",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.3.sp,
                fontSize = if (compact) 9.sp else 12.sp,
            ),
            color = Color.White,
            maxLines = 1,
        )
    }
}
