/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecargaDeFormas(
    recargando: Boolean,
    onRecargar: () -> Unit,
    modifier: Modifier = Modifier,
    contenido: @Composable BoxScope.() -> Unit
) {
    val estado = rememberPullToRefreshState()
    var retenida by remember { mutableStateOf(false) }
    LaunchedEffect(retenida, recargando) {
        if (retenida && !recargando) {
            delay(2600)
            retenida = false
        }
    }
    val activa = recargando || retenida
    val formas = remember {
        listOf(
            MaterialShapes.Cookie4Sided,
            MaterialShapes.Pentagon,
            MaterialShapes.Cookie7Sided,
            MaterialShapes.Sunny
        )
    }

    PullToRefreshBox(
        isRefreshing = activa,
        onRefresh = {
            retenida = true
            onRecargar()
        },
        state = estado,
        modifier = modifier,
        indicator = {
            val posicion = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .graphicsLayer {
                    val avance = estado.distanceFraction.coerceIn(0f, 1.3f)
                    translationY = avance * 80.dp.toPx() - size.height
                    alpha = (avance * 3f).coerceIn(0f, 1f)
                    val escala = 0.6f + 0.4f * avance.coerceAtMost(1f)
                    scaleX = escala
                    scaleY = escala
                }
                .size(56.dp)

            if (activa) {
                ContainedLoadingIndicator(modifier = posicion, polygons = formas)
            } else {
                ContainedLoadingIndicator(
                    progress = { estado.distanceFraction.coerceIn(0f, 1f) },
                    modifier = posicion,
                    polygons = formas
                )
            }
        },
        content = contenido
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CargaCookie(color: Color, modifier: Modifier = Modifier) {
    val transicion = rememberInfiniteTransition(label = "cargaCookie")
    val giro by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "cargaCookieGiro",
    )
    val pulso by transicion.animateFloat(
        initialValue = 0.86f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "cargaCookiePulso",
    )
    Box(
        modifier
            .semantics { contentDescription = "Cargando" }
            .graphicsLayer {
                rotationZ = giro
                scaleX = pulso
                scaleY = pulso
            }
            .background(color, MaterialShapes.Cookie7Sided.toShape())
    )
}
