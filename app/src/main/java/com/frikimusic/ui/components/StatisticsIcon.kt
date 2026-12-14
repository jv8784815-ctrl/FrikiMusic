/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun StatisticsIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val barCount = 3

        val heightFractions = listOf(0.45f, 0.72f, 1f)
        val gapFraction = 0.22f
        val barWidth = this.size.width / (barCount + (barCount - 1) * gapFraction)
        val gap = barWidth * gapFraction
        val corner = CornerRadius(barWidth / 2.6f, barWidth / 2.6f)
        val baseline = this.size.height

        heightFractions.forEachIndexed { index, fraction ->
            val barHeight = this.size.height * fraction
            val left = index * (barWidth + gap)
            val top = baseline - barHeight
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
                style = Fill,
            )
        }
    }
}
