/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScanningLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    trackColor: Color = color.copy(alpha = 0.15f),
    strokeWidth: Dp = 3.5.dp,
    indicatorSize: Dp = 24.dp,
) {
    CircularWavyProgressIndicator(
        modifier = modifier.requiredSize(indicatorSize),
        color = color,
        trackColor = trackColor,
    )
}
