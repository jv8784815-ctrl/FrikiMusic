/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.frikimusic.Screen

 



@Composable
fun AppNavigationRail(
    screens: List<Screen>,
    selected: Screen,
    accentColor: Color,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = Color.Transparent,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Spacer(Modifier.weight(1f))
        screens.forEach { screen ->
            val isSelected = screen == selected
            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelect(screen) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                        contentDescription = screen.title,
                    )
                },
                label = { Text(screen.title) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = accentColor,
                    selectedTextColor = accentColor,
                    indicatorColor = accentColor.copy(alpha = 0.22f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}
