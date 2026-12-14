/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val PrimaryLight = Color(0xFF1A5FD6)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFD9E5FF)
val OnPrimaryContainerLight = Color(0xFF001B44)

val SecondaryLight = Color(0xFF565F72)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFDAE2F9)
val OnSecondaryContainerLight = Color(0xFF131C2B)

val TertiaryLight = Color(0xFF00677E)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFB7EAFF)
val OnTertiaryContainerLight = Color(0xFF001F28)

val BackgroundLight = Color(0xFFF8F9FF)
val OnBackgroundLight = Color(0xFF191C20)
val SurfaceLight = Color(0xFFF8F9FF)
val OnSurfaceLight = Color(0xFF191C20)
val SurfaceVariantLight = Color(0xFFE0E2EC)
val OnSurfaceVariantLight = Color(0xFF43474F)

val OutlineLight = Color(0xFF73777F)
val OutlineVariantLight = Color(0xFFC3C6CF)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF2F3FA)
val SurfaceContainerLight = Color(0xFFECEEF4)
val SurfaceContainerHighLight = Color(0xFFE6E8EE)
val SurfaceContainerHighestLight = Color(0xFFE0E2E8)

val PrimaryDark = Color(0xFF6EA8FF)
val OnPrimaryDark = Color(0xFF002F67)
val PrimaryContainerDark = Color(0xFF0B3F8F)
val OnPrimaryContainerDark = Color(0xFFD9E5FF)

val SecondaryDark = Color(0xFFBEC6DC)
val OnSecondaryDark = Color(0xFF283041)
val SecondaryContainerDark = Color(0xFF1B2538)
val OnSecondaryContainerDark = Color(0xFFDAE2F9)

val TertiaryDark = Color(0xFF55D6F2)
val OnTertiaryDark = Color(0xFF003543)
val TertiaryContainerDark = Color(0xFF004E60)
val OnTertiaryContainerDark = Color(0xFFB7EAFF)

val BackgroundDark = Color(0xFF05070B)
val OnBackgroundDark = Color(0xFFE3E6EE)
val SurfaceDark = Color(0xFF05070B)
val OnSurfaceDark = Color(0xFFE3E6EE)
val SurfaceVariantDark = Color(0xFF1C2330)
val OnSurfaceVariantDark = Color(0xFFC3C7D1)

val OutlineDark = Color(0xFF8D919B)
val OutlineVariantDark = Color(0xFF2A303C)
val SurfaceContainerLowestDark = Color(0xFF020306)
val SurfaceContainerLowDark = Color(0xFF0A0D13)
val SurfaceContainerDark = Color(0xFF0F131A)
val SurfaceContainerHighDark = Color(0xFF161B24)
val SurfaceContainerHighestDark = Color(0xFF1D232E)
val SurfaceBrightDark = Color(0xFF252C38)
val SurfaceDimDark = Color(0xFF05070B)

val PlayerBackgroundDark = Color(0xFF121212)
val PlayerSurfaceDark = Color(0xFF1E1E1E)
val GlassmorphismOverlay = Color(0xCC05070B)

val AccentBlendWarm1 = Color(0xFF0B1424)
val AccentBlendWarm2 = Color(0xFF070C16)
val AccentBlendWarm3 = Color(0xFF04060A)

 
 

 
val OnAccentInk = Color(0xFF10121A)

 
val LikeRed = Color(0xFFE84A6F)

 
val PlayerCream = Color(0xFFF2E9DC)
val PlayerCreamInk = Color(0xFF1A1610)

 
fun onAccentColor(accent: Color, threshold: Float = 0.48f): Color =
    if (accent.luminance() > threshold) OnAccentInk else Color.White
