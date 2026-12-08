package com.frikimusic.ui.components

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.model.Song
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.MiniPlayerStyle
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.skydoves.cloudy.cloudy
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

 




@Composable
fun PlaybackFraction(
    progress: StateFlow<Long>,
    duration: StateFlow<Long>,
    content: @Composable (fraction: Float) -> Unit,
) {
    val progressMillis by progress.collectAsStateWithLifecycle()
    val durationMillis by duration.collectAsStateWithLifecycle()
    content(
        if (durationMillis > 0L) {
            (progressMillis.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean = false,
    isLoading: Boolean = false,

    progress: Float = 0f,
    onPlayPause: () -> Unit,
    onClick: () -> Unit,
    onToggleLike: () -> Unit = {},
    onArtistClick: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onDismiss: () -> Unit = {},
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier
) {
    val miniPlayerStyle = LocalAppearanceSettings.current.miniPlayerStyle
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val skipThresholdPx = with(density) { 90.dp.toPx() }
    val dismissThresholdPx = with(density) { 70.dp.toPx() }
    val shape = RoundedCornerShape(50)
    val useLiquidGlass = miniPlayerStyle == MiniPlayerStyle.LIQUID_GLASS &&
        backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useSoftwareGlass = miniPlayerStyle == MiniPlayerStyle.LIQUID_GLASS && !useLiquidGlass
    val useSolidColor = miniPlayerStyle == MiniPlayerStyle.COLOR_SOLIDO
    val useExpandedCover = miniPlayerStyle == MiniPlayerStyle.PORTADA_EXPANDIDA
    val tintColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val accentColor by rememberArtworkAccentColor(song.thumbnailUrl)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp, top = 2.dp)
            .graphicsLayer {
                translationX = offsetX.value
                translationY = offsetY.value
                alpha = 1f - (abs(offsetY.value) / (dismissThresholdPx * 3.2f)).coerceIn(0f, 0.7f)
            }
            .pointerInput(song.id) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount.x) }
                        if (offsetY.value + dragAmount.y <= 0f) {
                            scope.launch { offsetY.snapTo(offsetY.value + dragAmount.y) }
                        }
                    },
                    onDragEnd = {
                        val x = offsetX.value
                        val y = offsetY.value
                        when {
                            y < -dismissThresholdPx -> {
                                onDismiss()
                                scope.launch { offsetY.snapTo(0f) }
                                scope.launch { offsetX.snapTo(0f) }
                            }
                            x > skipThresholdPx -> {
                                onSkipPrevious()
                                scope.launch { offsetX.snapTo(0f) }
                                scope.launch { offsetY.animateTo(0f, animationSpec = spring()) }
                            }
                            x < -skipThresholdPx -> {
                                onSkipNext()
                                scope.launch { offsetX.snapTo(0f) }
                                scope.launch { offsetY.animateTo(0f, animationSpec = spring()) }
                            }
                            else -> {
                                scope.launch { offsetX.animateTo(0f, animationSpec = spring()) }
                                scope.launch { offsetY.animateTo(0f, animationSpec = spring()) }
                            }
                        }
                    }
                )
            }
            .shadow(8.dp, shape, clip = false)
            .clip(shape)
            .then(
                if (useLiquidGlass) {
                    Modifier
                        .drawBackdrop(
                            backdrop = backdrop!!,
                            shape = { shape },
                            effects = {
                                vibrancy()
                                blur(8.dp.toPx())
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    lens(
                                        refractionHeight = 16.dp.toPx(),
                                        refractionAmount = 36.dp.toPx(),
                                        chromaticAberration = true
                                    )
                                }
                            },
                            onDrawSurface = {
                                drawRect(tintColor.copy(alpha = 0.38f))
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
                                    )
                                )
                            }
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.50f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.04f),
                                    Color.White.copy(alpha = 0.26f),
                                )
                            ),
                            shape = shape
                        )
                } else if (useSolidColor) {
                    Modifier
                        .background(accentColor.copy(alpha = 0.20f))
                        .background(tintColor.copy(alpha = 0.55f))
                        .border(
                            width = 1.dp,
                            color = accentColor.copy(alpha = 0.35f),
                            shape = shape
                        )
                } else if (useExpandedCover) {
                    Modifier
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.White.copy(alpha = 0.06f),
                                )
                            ),
                            shape = shape
                        )
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = shape
                    )
                }
            )
            .clickable(onClickLabel = "Abrir reproductor", onClick = onClick)
             
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Canción siguiente") { onSkipNext(); true },
                    CustomAccessibilityAction("Canción anterior") { onSkipPrevious(); true },
                    CustomAccessibilityAction("Cerrar reproductor") { onDismiss(); true },
                )
            },
    ) {
        if (useSoftwareGlass) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(384),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .cloudy(radius = 20)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(tintColor.copy(alpha = 0.62f))
            )
        }
        if (useExpandedCover) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAtSize(768),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.40f),
                                Color.Black.copy(alpha = 0.62f),
                            )
                        )
                    )
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 9.dp, end = 11.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Aro "wave" siempre activo (igual que la barra de reproducción Wavy), también en
            // vidrio líquido: ondula mientras suena y se congela al pausar.
            val onGlass = useLiquidGlass || useSoftwareGlass
            val ringPrimary = MaterialTheme.colorScheme.primary
            CircularWavyArtworkProgress(
                progress = progress,
                isPlaying = isPlaying,
                // Sobre vidrio / portada el primario se pierde: se aclara y el riel va en blanco.
                activeColor = when {
                    useExpandedCover -> Color.White
                    onGlass -> lerp(ringPrimary, Color.White, 0.35f)
                    else -> ringPrimary
                },
                inactiveColor = when {
                    useExpandedCover || onGlass -> Color.White.copy(alpha = 0.30f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                },
                strokeWidth = 3.dp,
                gap = 3.dp,
                wavyTrack = true,
                modifier = Modifier.size(46.dp),
            ) {
                AsyncImage(
                    model = song.thumbnailUrl.artworkAtSize(192),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f), CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (useExpandedCover) Color.White else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (useExpandedCover) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onArtistClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = "Ver artista",
                    tint = if (useExpandedCover) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onToggleLike, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isLiked) "Quitar de favoritos" else "Añadir a favoritos",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else if (useExpandedCover) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ScallopedShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = !isLoading, onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {

                AnimatedContent(
                    targetState = isLoading,
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.55f, animationSpec = tween(220)) + fadeIn(tween(180))) togetherWith
                            (scaleOut(targetScale = 0.55f, animationSpec = tween(180)) + fadeOut(tween(140)))
                    },
                    label = "miniPlayerPlayButton"
                ) { loading ->
                    if (loading) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

private object ScallopedShape : Shape {

    private const val LOBES = 12
    private const val AMPLITUDE = 0.13f

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxRadius = min(cx, cy)

        val baseRadius = maxRadius / (1f + AMPLITUDE)

        val steps = LOBES * 24
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * Math.PI.toFloat())
            val r = baseRadius * (1f + AMPLITUDE * cos(LOBES * theta))
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}
