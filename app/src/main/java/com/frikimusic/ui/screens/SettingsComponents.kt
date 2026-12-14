/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.frikimusic.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal object SettingsDimensions {
    val ScreenHorizontalPadding = 20.dp
    val SegmentedGroupHorizontalPadding = 20.dp
    val SegmentedItemGap = 0.dp
    val SectionSpacing = 22.dp
    val GroupCardCornerRadius = 14.dp
    val BannerCornerRadius = 14.dp
}

internal object SettingsMotion {
    const val PressScale = 0.99f
}

@Composable
internal fun settingsInk(): Color {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return if (dark) Color.White else scheme.onBackground
}

@Composable
internal fun settingsBackdrop(): Color = com.frikimusic.ui.theme.artworkAwareBackdrop()

@Composable
internal fun settingsScrollBehavior(): TopAppBarScrollBehavior =
    TopAppBarDefaults.pinnedScrollBehavior()

@Composable
internal fun SettingsLargeTopBar(
    title: String,
    onBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val ink = settingsInk()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(settingsBackdrop())
            .statusBarsPadding()
            .padding(start = 8.dp, end = SettingsDimensions.ScreenHorizontalPadding, top = 6.dp, bottom = 14.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = ink.copy(alpha = 0.94f),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                letterSpacing = (-0.03).em,
            ),
            color = ink.copy(alpha = 0.94f),
            modifier = Modifier.padding(start = 12.dp, top = 4.dp),
        )
    }
}

@Composable
internal fun SettingsGroupCard(
    accentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SettingsDimensions.GroupCardCornerRadius),
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = settingsInk()
    Column(
        modifier = modifier
            .clip(shape)
            .background(ink.copy(alpha = 0.045f))
            .border(BorderStroke(0.5.dp, ink.copy(alpha = 0.14f)), shape),
        content = content,
    )
}

@Composable
internal fun SettingsRowIcon(icon: ImageVector, accentColor: Color, size: Dp = 40.dp) {
    Box(
        modifier = Modifier.size(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = settingsInk().copy(alpha = 0.78f),
            modifier = Modifier.size(22.dp),
        )
    }
}

internal data class SettingsMenuItem(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String?,
    val accent: Color,
    val badge: String? = null,
    val onClick: () -> Unit,
)

@Composable
internal fun SettingsMenuGroup(items: List<SettingsMenuItem>, modifier: Modifier = Modifier) {
    SettingsGroupCard(
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsDimensions.SegmentedGroupHorizontalPadding),
    ) {
        items.forEachIndexed { index, item ->
            SettingsMenuRow(item = item, showDivider = index < items.lastIndex)
        }
    }
}

@Composable
internal fun SettingsSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.12.em,
        ),
        color = settingsInk().copy(alpha = 0.58f),
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = SettingsDimensions.SegmentedGroupHorizontalPadding,
                end = SettingsDimensions.SegmentedGroupHorizontalPadding,
                top = 6.dp,
                bottom = 10.dp,
            ),
    )
}

@Composable
private fun SettingsMenuRow(item: SettingsMenuItem, showDivider: Boolean) {
    val ink = settingsInk()
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = item.onClick)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsRowIcon(item.icon, item.accent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        letterSpacing = (-0.01).em,
                    ),
                    color = ink.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                item.subtitle?.let { subtitle ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = ink.copy(alpha = 0.58f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item.badge?.let { badge ->
                Spacer(Modifier.width(10.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.12.em,
                    ),
                    color = ink.copy(alpha = 0.94f),
                    modifier = Modifier
                        .border(BorderStroke(0.5.dp, ink.copy(alpha = 0.4f)), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = ink.copy(alpha = 0.42f),
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .padding(start = 58.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(ink.copy(alpha = 0.10f)),
            )
        }
    }
}

@Composable
internal fun SettingsProfileHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = settingsInk()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsDimensions.ScreenHorizontalPadding)
            .clip(RoundedCornerShape(SettingsDimensions.BannerCornerRadius))
            .background(ink.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(BorderStroke(0.5.dp, ink.copy(alpha = 0.3f)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = ink.copy(alpha = 0.9f), modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    letterSpacing = (-0.02).em,
                ),
                color = ink.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = ink.copy(alpha = 0.58f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = ink.copy(alpha = 0.5f),
            modifier = Modifier.size(22.dp),
        )
    }
}
