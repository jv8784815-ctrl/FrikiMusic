/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frikimusic.R

private val HorizonAmber = Color(0xFFFFA24D)

@Suppress("UNUSED_PARAMETER")
@Composable
fun SurcoRunout(
    accent: Color,
    spinning: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val page = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .tapGestures(onClick, null),
    ) {
        Column {
            Image(
                painter = painterResource(R.drawable.art_horizon),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1536f / 1024f),
            )
            Spacer(Modifier.height(104.dp))
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.verticalGradient(0f to page, 1f to Color.Transparent)),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(72.dp)
                .background(Brush.verticalGradient(0f to Color.Transparent, 1f to page)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(Brush.verticalGradient(0f to Color.Transparent, 1f to HorizonAmber)),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Fin de la cara",
                fontSize = 20.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 0.5.sp,
                color = Color.White.copy(alpha = 0.92f),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "volver al inicio",
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = HorizonAmber,
            )
        }
    }
}
