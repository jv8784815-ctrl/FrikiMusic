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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val StationRedColor = Color(0xFFE5173F)

@Composable
fun StationProgressBar(
    modifier: Modifier = Modifier,
    barHeight: Dp = 4.dp,
    touchHeight: Dp = 28.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(barHeight / 2))
                .background(StationRedColor)
        )
    }
}

@Composable
fun StationLiveLabel(
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    centered: Boolean = false,
) {
    if (centered) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            StationBadge()
        }
    } else {
        StationBadge(modifier = modifier)
    }
}
