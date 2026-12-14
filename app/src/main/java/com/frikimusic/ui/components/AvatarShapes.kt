/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

data class AvatarShapeOption(val id: String, val label: String)

const val DEFAULT_AVATAR_SHAPE_ID = "circle"

val AvatarShapeOptions = listOf(
    AvatarShapeOption("circle", "Círculo"),
    AvatarShapeOption("cookie4", "Galleta 4"),
    AvatarShapeOption("cookie6", "Galleta 6"),
    AvatarShapeOption("cookie7", "Galleta 7"),
    AvatarShapeOption("cookie9", "Galleta 9"),
    AvatarShapeOption("cookie12", "Galleta 12"),
    AvatarShapeOption("sunny", "Soleado"),
    AvatarShapeOption("very_sunny", "Muy soleado"),
    AvatarShapeOption("clover4", "Trébol"),
    AvatarShapeOption("flower", "Flor"),
    AvatarShapeOption("soft_burst", "Explosión"),
    AvatarShapeOption("pentagon", "Pentágono"),
    AvatarShapeOption("gem", "Gema"),
    AvatarShapeOption("diamond", "Diamante"),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun avatarShapeFor(id: String): Shape = when (id) {
    "cookie4" -> MaterialShapes.Cookie4Sided.toShape()
    "cookie6" -> MaterialShapes.Cookie6Sided.toShape()
    "cookie7" -> MaterialShapes.Cookie7Sided.toShape()
    "cookie9" -> MaterialShapes.Cookie9Sided.toShape()
    "cookie12" -> MaterialShapes.Cookie12Sided.toShape()
    "sunny" -> MaterialShapes.Sunny.toShape()
    "very_sunny" -> MaterialShapes.VerySunny.toShape()
    "clover4" -> MaterialShapes.Clover4Leaf.toShape()
    "flower" -> MaterialShapes.Flower.toShape()
    "soft_burst" -> MaterialShapes.SoftBurst.toShape()
    "pentagon" -> MaterialShapes.Pentagon.toShape()
    "gem" -> MaterialShapes.Gem.toShape()
    "diamond" -> MaterialShapes.Diamond.toShape()
    else -> CircleShape
}

fun Modifier.avatarShapeBounce(shapeId: String): Modifier = composed {
    val progress = remember { Animatable(1f) }
    var lastId by remember { mutableStateOf(shapeId) }
    LaunchedEffect(shapeId) {
        if (shapeId != lastId) {
            lastId = shapeId
            progress.snapTo(0f)
            progress.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow))
        }
    }
    graphicsLayer {
        val value = progress.value
        val scale = 0.6f + 0.4f * value
        scaleX = scale
        scaleY = scale
        rotationZ = (1f - value) * -40f
    }
}
