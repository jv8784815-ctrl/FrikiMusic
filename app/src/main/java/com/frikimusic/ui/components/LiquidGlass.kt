/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import com.frikimusic.ui.theme.LocalAppearanceSettings

 





@Composable
fun LiquidGlassGlow(accentColor: Color, modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Canvas(modifier = modifier.blur(48.dp)) {
            drawCircle(
                color = accentColor.copy(alpha = 0.40f),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.06f, -size.height * 0.18f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.26f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 1.05f, size.height * 1.15f)
            )
        }
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        accentColor.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                )
            )
        )
    }
}

@Composable
fun LiquidGlassPanel(
    accentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable ColumnScope.() -> Unit
) {

    if (!LocalAppearanceSettings.current.liquidGlassEnabled) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
        return
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.02f),
            Color.White.copy(alpha = 0.22f),
        )
    )
    Box(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(1.2.dp, borderBrush), shape)
    ) {
        LiquidGlassGlow(accentColor, modifier = Modifier.matchParentSize())
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.34f))
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun GlassIconBadge(icon: ImageVector, accentColor: Color, size: Dp = 40.dp) {
    val badgeShape = RoundedCornerShape(size / 3)
    Box(
        modifier = Modifier
            .size(size)
            .clip(badgeShape)
            .background(accentColor.copy(alpha = 0.24f))
            .border(BorderStroke(0.8.dp, Color.White.copy(alpha = 0.30f)), badgeShape),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Icon(icon, null, tint = accentColor, modifier = Modifier.size(size * 0.5f))
    }
}

data class LiquidGlassNavEntry(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun LiquidGlassNavBar(
    items: List<LiquidGlassNavEntry>,
    selectedIndex: Int,
    accentColor: Color,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassPanel(
        accentColor = accentColor,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val itemShape = RoundedCornerShape(18.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .clickable { com.frikimusic.ui.Haptics.tick(); onItemSelected(index) }
                        .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                        .padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
