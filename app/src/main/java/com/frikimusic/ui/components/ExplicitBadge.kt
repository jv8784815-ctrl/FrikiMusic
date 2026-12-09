package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cuadradito con una "E": la canción tiene contenido explícito. */
@Composable
fun ExplicitBadge(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "E",
            color = MaterialTheme.colorScheme.surface,
            fontSize = (size.value * 0.68f).sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = (size.value * 0.68f).sp,
        )
    }
}
