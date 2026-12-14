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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SpotifyLogo(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(Color(0xFF25E56A), Color(0xFF1DB954)),
                start = Offset(w * 0.15f, 0f),
                end = Offset(w * 0.85f, h),
            ),
            radius = w / 2f,
            center = Offset(w / 2f, h / 2f),
        )
        val ink = Color(0xFF0B0B0B)
        data class Wave(val sx: Float, val sy: Float, val cx: Float, val cy: Float, val ex: Float, val ey: Float, val stroke: Float)
        val waves = listOf(
            Wave(0.205f, 0.360f, 0.510f, 0.250f, 0.795f, 0.425f, 0.088f),
            Wave(0.250f, 0.525f, 0.505f, 0.430f, 0.750f, 0.575f, 0.072f),
            Wave(0.300f, 0.675f, 0.500f, 0.600f, 0.700f, 0.722f, 0.058f),
        )
        waves.forEach { wave ->
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * wave.sx, h * wave.sy)
                quadraticBezierTo(w * wave.cx, h * wave.cy, w * wave.ex, h * wave.ey)
            }
            drawPath(
                path = path,
                color = ink,
                style = Stroke(width = w * wave.stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun YoutubeMusicLogo(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val centerX = this.size.width / 2f
        val centerY = this.size.height / 2f
        val red = Color(0xFFFF0000)
        drawCircle(color = red, radius = radius, center = Offset(centerX, centerY))
        drawCircle(color = Color.White, radius = radius * 0.66f, center = Offset(centerX, centerY))
        drawCircle(
            color = red,
            radius = radius * 0.66f,
            center = Offset(centerX, centerY),
            style = Stroke(width = radius * 0.09f),
        )
        val triangleHalfHeight = radius * 0.34f
        val triangleLeft = centerX - radius * 0.18f
        val triangleRight = centerX + radius * 0.34f
        val path = Path().apply {
            moveTo(triangleLeft, centerY - triangleHalfHeight)
            lineTo(triangleLeft, centerY + triangleHalfHeight)
            lineTo(triangleRight, centerY)
            close()
        }
        drawPath(path, color = red)
    }
}
