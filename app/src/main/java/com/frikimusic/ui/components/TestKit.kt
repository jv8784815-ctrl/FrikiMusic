/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.frikimusic.R
import com.frikimusic.data.model.artworkAtSize

@OptIn(ExperimentalTextApi::class)
private fun testFace(resId: Int, weight: Int, italic: Boolean = false) = Font(
    resId = resId,
    weight = FontWeight(weight),
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

internal val TestDisplay = FontFamily(
    testFace(R.font.cormorant_garamond, 300),
    testFace(R.font.cormorant_garamond, 400),
    testFace(R.font.cormorant_garamond, 500),
    testFace(R.font.cormorant_garamond, 600),
    testFace(R.font.cormorant_garamond, 700),
)

internal val TestSerifItalic = FontFamily(
    testFace(R.font.eb_garamond_italic, 400, italic = true),
    testFace(R.font.eb_garamond_italic, 500, italic = true),
)

internal val TestSans = FontFamily(
    testFace(R.font.montserrat, 400),
    testFace(R.font.montserrat, 500),
    testFace(R.font.montserrat, 600),
)

internal val TestMono = FontFamily(
    testFace(R.font.jetbrains_mono, 400),
    testFace(R.font.jetbrains_mono, 500),
)

internal val TestEdge = 24.dp

internal object TestType {
    val masthead = TextStyle(
        fontFamily = TestDisplay,
        fontWeight = FontWeight.W300,
        fontSize = 52.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.02).em,
    )
    val display = TextStyle(
        fontFamily = TestDisplay,
        fontWeight = FontWeight.W400,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.01).em,
    )
    val heading = TextStyle(
        fontFamily = TestDisplay,
        fontWeight = FontWeight.W400,
        fontSize = 31.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.01).em,
    )
    val cardTitle = TextStyle(
        fontFamily = TestDisplay,
        fontWeight = FontWeight.W600,
        fontSize = 18.sp,
        lineHeight = 20.sp,
    )
    val title = TextStyle(
        fontFamily = TestSans,
        fontWeight = FontWeight.W500,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.01.em,
    )
    val aside = TextStyle(
        fontFamily = TestSerifItalic,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.W400,
        fontSize = 15.sp,
        lineHeight = 19.sp,
    )
    val numeral = TextStyle(
        fontFamily = TestSerifItalic,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.W400,
        fontSize = 16.sp,
        lineHeight = 18.sp,
    )
    val label = TextStyle(
        fontFamily = TestSans,
        fontWeight = FontWeight.W500,
        fontSize = 9.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.2.em,
    )
    val labelLarge = TextStyle(
        fontFamily = TestSans,
        fontWeight = FontWeight.W500,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.16.em,
    )
    val mono = TextStyle(
        fontFamily = TestMono,
        fontWeight = FontWeight.W400,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.04.em,
    )
}

internal val TestPlayerInk = Color(0xFFF4F0E8)

@Composable
internal fun testInk(): Color =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFF17150F) else TestPlayerInk

internal fun testRoman(value: Int): String {
    val numerals = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
        50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
    )
    var rest = value.coerceAtLeast(1)
    val out = StringBuilder()
    for ((amount, symbol) in numerals) {
        while (rest >= amount) {
            out.append(symbol)
            rest -= amount
        }
    }
    return out.toString()
}

internal fun testTwoDigits(value: Int): String = "%02d".format(value)

private val TestGrayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

internal fun Modifier.testReveal(): Modifier = composed {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 90f),
        label = "testReveal",
    )
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 28.dp.toPx()
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.testTap(
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.962f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "testTap",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.combinedClickable(
        interactionSource = source,
        indication = null,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}

@Composable
internal fun TestHairline(modifier: Modifier = Modifier, alpha: Float = 0.14f, ink: Color = testInk()) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(ink.copy(alpha = alpha)),
    )
}

@Composable
internal fun TestKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    filled: Boolean = false,
    description: String? = null,
    ink: Color = testInk(),
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val semanticsModifier = if (description != null) {
        Modifier.semantics { contentDescription = description }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(size)
            .then(semanticsModifier)
            .testTap(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            })
            .clip(CircleShape)
            .background(if (filled) ink else ink.copy(alpha = 0.07f))
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    listOf(ink.copy(alpha = if (filled) 0f else 0.34f), ink.copy(alpha = 0.06f)),
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
internal fun TestMatted(
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    keyline: Color = testInk().copy(alpha = 0.22f),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .border(0.75.dp, keyline, RoundedCornerShape(3.dp))
            .padding(gap),
        content = content,
    )
}

@Composable
internal fun TestCover(
    url: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 3.dp,
    pixels: Int = 512,
    grayscale: Boolean = false,
    description: String? = null,
    imageModifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = url?.takeIf { it.isNotBlank() }?.artworkAtSize(pixels),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            colorFilter = if (grayscale) TestGrayFilter else null,
            modifier = imageModifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), shape),
        )
    }
}

@Composable
internal fun TestSectionHeading(
    number: Int,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    kicker: String? = null,
    onPlayAll: (() -> Unit)? = null,
) {
    val ink = testInk()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TestEdge)
            .testReveal(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = testRoman(number),
                style = TestType.numeral,
                color = ink.copy(alpha = 0.5f),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .width(20.dp)
                    .height(0.75.dp)
                    .background(accent),
            )
            if (kicker != null) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = kicker.uppercase(),
                    style = TestType.label,
                    color = ink.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = title,
                style = TestType.heading,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onPlayAll != null) {
                TestKey(onClick = onPlayAll, size = 38.dp, description = "Reproducir todo: $title") {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        TestHairline()
    }
}
