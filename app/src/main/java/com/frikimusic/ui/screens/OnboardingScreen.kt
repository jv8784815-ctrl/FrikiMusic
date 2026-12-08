package com.frikimusic.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.ui.auth.YouTubeLoginActivity
import com.frikimusic.ui.components.Premium
import com.frikimusic.ui.components.PremiumBackdrop
import com.frikimusic.ui.components.PremiumCta
import com.frikimusic.ui.components.PremiumEyebrow
import com.frikimusic.ui.components.PremiumServiceChip
import com.frikimusic.ui.components.PremiumStepDots
import com.frikimusic.ui.components.PremiumTurntableScene
import com.frikimusic.ui.components.PremiumVinylDisc
import com.frikimusic.ui.components.SpotifyLogo
import com.frikimusic.ui.components.YoutubeMusicLogo
import com.frikimusic.ui.components.revealIn
import com.frikimusic.ui.viewmodel.OnboardingStep
import com.frikimusic.ui.viewmodel.OnboardingViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    onSpotifyLogin: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val step by viewModel.step.collectAsStateWithLifecycle()
    val spotifyConnected by viewModel.spotifyConnected.collectAsStateWithLifecycle()
    val youTubeConnected by viewModel.youTubeConnected.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val deviceFolderPath by viewModel.deviceFolderPath.collectAsStateWithLifecycle()
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.onDeviceFolderPicked(uri)
    }
    val audioPermission = if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        folderLauncher.launch(null)
    }
    val youTubeLoginLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.onYouTubeLoginResult()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Premium.Ink),
    ) {
        PremiumBackdrop()
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(520)) togetherWith fadeOut(tween(260)) },
            label = "onboardingStep",
        ) { currentStep ->
            when (currentStep) {
                OnboardingStep.INTRO -> OnboardingIntroStep(onContinue = viewModel::continueFromIntro)
                OnboardingStep.WELCOME -> OnboardingWelcomeStep(
                    spotifyConnected = spotifyConnected,
                    youTubeConnected = youTubeConnected,
                    deviceFolderPath = deviceFolderPath,
                    onPickDeviceFolder = {
                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (granted) folderLauncher.launch(null) else audioPermissionLauncher.launch(audioPermission)
                    },
                    onLogin = onSpotifyLogin,
                    onYouTubeLogin = {
                        youTubeLoginLauncher.launch(Intent(context, YouTubeLoginActivity::class.java))
                    },
                    onContinue = viewModel::continueFromWelcome,
                    onSkip = viewModel::continueFromWelcome,
                )
                OnboardingStep.NAME -> OnboardingNameStep(viewModel, onFinished)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// 1) Intro
// ---------------------------------------------------------------------------------------

@Composable
private fun OnboardingIntroStep(onContinue: () -> Unit) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(900)
        revealed = true
    }

    Box(Modifier.fillMaxSize()) {
        PremiumTurntableScene(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        )
        // Desvanece la parte baja del vinilo hacia el texto
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.72f to Premium.Ink.copy(alpha = 0.88f),
                        1f to Premium.Ink,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp)
                .padding(bottom = 20.dp),
        ) {
            PremiumEyebrow("Música · Letras · Cuentas", Modifier.revealIn(revealed, 0))
            Spacer(Modifier.height(16.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Premium.TextHi, fontWeight = FontWeight.Bold)) { append("Friki") }
                    withStyle(
                        SpanStyle(
                            brush = Brush.linearGradient(listOf(Color(0xFF9FB0FF), Color(0xFF6FC9EE))),
                            fontWeight = FontWeight.Light,
                        ),
                    ) { append("Music") }
                },
                fontFamily = FontFamily.SansSerif,
                fontSize = 56.sp,
                lineHeight = 60.sp,
                letterSpacing = (-2.4).sp,
                modifier = Modifier.revealIn(revealed, 120),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Premium.TextHi, fontWeight = FontWeight.SemiBold)) { append("Pon play a tu mundo. ") }
                    withStyle(SpanStyle(color = Premium.TextLo)) { append("Tu música, tus letras y tus cuentas en un solo lugar.") }
                },
                fontSize = 16.sp,
                lineHeight = 24.sp,
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .revealIn(revealed, 240),
            )
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .revealIn(revealed, 360),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PremiumServiceChip("YouTube Music", Premium.Danger, 0)
                PremiumServiceChip("Spotify", Premium.Success, 1)
                PremiumServiceChip("Tu dispositivo", Premium.Accent, 2)
            }
            Spacer(Modifier.height(26.dp))
            PremiumCta(
                text = "Empezar",
                onClick = onContinue,
                modifier = Modifier.revealIn(revealed, 500),
            )
            Spacer(Modifier.height(16.dp))
            PremiumStepDots(
                current = 0,
                total = 3,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .revealIn(revealed, 620),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------
// 2) Conectar cuentas
// ---------------------------------------------------------------------------------------

@Composable
private fun OnboardingWelcomeStep(
    spotifyConnected: Boolean,
    youTubeConnected: Boolean,
    deviceFolderPath: String?,
    onPickDeviceFolder: () -> Unit,
    onLogin: () -> Unit,
    onYouTubeLogin: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val deviceConnected = !deviceFolderPath.isNullOrBlank()
    val count = (if (spotifyConnected) 1 else 0) + (if (youTubeConnected) 1 else 0) + (if (deviceConnected) 1 else 0)

    Box(Modifier.fillMaxSize()) {
        // Vinilo decorativo que asoma por la esquina y gira muy despacio
        PremiumVinylDisc(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 150.dp, y = (-120).dp)
                .size(320.dp)
                .graphicsLayer { alpha = 0.30f },
            spinSeconds = 40,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 210.dp),
        ) {
            PremiumStepDots(current = 1, total = 3, modifier = Modifier.revealIn(shown, 0))
            Spacer(Modifier.height(30.dp))
            PremiumEyebrow("Conecta tu mundo", Modifier.revealIn(shown, 80))
            Spacer(Modifier.height(14.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Premium.TextHi)) { append("Tu música, lista desde el ") }
                    withStyle(SpanStyle(brush = Brush.linearGradient(listOf(Color(0xFF9FB0FF), Color(0xFF6FC9EE))))) { append("primer día") }
                },
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                letterSpacing = (-1).sp,
                modifier = Modifier.revealIn(shown, 160),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Conecta tus cuentas para ver tus playlists y canciones guardadas en la Biblioteca de FrikiMusic.",
                color = Premium.TextLo,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                modifier = Modifier.revealIn(shown, 240),
            )
            Spacer(Modifier.height(24.dp))
            ConnectionProgress(count = count, total = 3, modifier = Modifier.revealIn(shown, 300))
            Spacer(Modifier.height(16.dp))

            PremiumServiceCard(
                title = "Spotify",
                description = "Playlists y canciones que te gustan",
                connected = spotifyConnected,
                connectedText = "Conectado",
                onConnect = onLogin,
                modifier = Modifier.revealIn(shown, 380),
                logo = { SpotifyLogo(size = 30.dp) },
            )
            Spacer(Modifier.height(12.dp))
            PremiumServiceCard(
                title = "YouTube Music",
                description = "Tu biblioteca y playlists de YouTube",
                connected = youTubeConnected,
                connectedText = "Conectado",
                onConnect = onYouTubeLogin,
                modifier = Modifier.revealIn(shown, 470),
                logo = { YoutubeMusicLogo(size = 30.dp) },
            )
            Spacer(Modifier.height(12.dp))
            PremiumServiceCard(
                title = "En tu dispositivo",
                description = "Elige la carpeta de donde sacar tus canciones (puedes omitirlo)",
                connected = deviceConnected,
                connectedText = "Carpeta: ${deviceFolderPath.orEmpty()}",
                onConnect = onPickDeviceFolder,
                modifier = Modifier.revealIn(shown, 560),
                logo = {
                    Icon(
                        imageVector = Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = Premium.Accent,
                        modifier = Modifier.size(26.dp),
                    )
                },
            )
        }

        // Barra inferior fija
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Premium.Ink.copy(alpha = 0.92f), Premium.Ink),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 36.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Tus colecciones seguirán en sus cuentas y aparecerán en Biblioteca.",
                color = Premium.TextLo,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.revealIn(shown, 650),
            )
            Spacer(Modifier.height(14.dp))
            PremiumCta(
                text = "Continuar",
                onClick = onContinue,
                modifier = Modifier.revealIn(shown, 720),
            )
            TextButton(onClick = onSkip) {
                Text("Conectarlo más tarde", color = Premium.TextMid, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun ConnectionProgress(count: Int, total: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "CUENTAS CONECTADAS",
                color = Premium.TextLo,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                modifier = Modifier.weight(1f),
            )
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                },
                label = "connectedCount",
            ) { c ->
                Text(
                    text = "$c / $total",
                    color = if (c == total) Premium.Success else Premium.TextHi,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                val color by animateColorAsState(
                    targetValue = if (i < count) Premium.Success else Color.White.copy(alpha = 0.10f),
                    animationSpec = tween(500),
                    label = "segment$i",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
    }
}

@Composable
private fun PremiumServiceCard(
    title: String,
    description: String,
    connected: Boolean,
    connectedText: String,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
    logo: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "cardScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (connected) Premium.Success.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(500),
        label = "cardBorder",
    )
    val glow by animateFloatAsState(if (connected) 1f else 0f, tween(700), label = "cardGlow")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.075f), Color.White.copy(alpha = 0.025f))))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Premium.Success.copy(alpha = 0.20f * glow), Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.8f,
                    ),
                )
            }
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = !connected, onClick = onConnect)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF151B2A), Color(0xFF0B0F1A))))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) { logo() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text(title, color = Premium.TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (connected) connectedText else description,
                    color = if (connected) Premium.Success.copy(alpha = 0.9f) else Premium.TextLo,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedContent(
                targetState = connected,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                label = "cardStatus",
            ) { done ->
                if (done) CheckBadge() else ConnectButton()
            }
        }
    }
}

@Composable
private fun ConnectButton() {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Premium.Accent.copy(alpha = 0.12f))
            .border(1.dp, Premium.Accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Link, contentDescription = "Conectar", tint = Premium.Accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CheckBadge() {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(CircleShape)
            .background(Premium.Success.copy(alpha = 0.18f))
            .border(1.dp, Premium.Success.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, contentDescription = "Conectado", tint = Premium.Success, modifier = Modifier.size(20.dp))
    }
}

// ---------------------------------------------------------------------------------------
// 3) Nombre
// ---------------------------------------------------------------------------------------

@Composable
private fun OnboardingNameStep(viewModel: OnboardingViewModel, onFinished: () -> Unit) {
    val name by viewModel.name.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PremiumStepDots(current = 2, total = 3, modifier = Modifier.revealIn(shown, 0))
        Spacer(Modifier.height(36.dp))
        Box(
            modifier = Modifier
                .size(88.dp)
                .revealIn(shown, 100)
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Premium.Accent.copy(alpha = 0.35f), Color.Transparent),
                            radius = size.minDimension * 0.95f,
                        ),
                        radius = size.minDimension * 0.95f,
                    )
                },
        ) {
            PremiumVinylDisc(Modifier.fillMaxSize(), spinSeconds = 12)
        }
        Spacer(Modifier.height(26.dp))
        PremiumEyebrow("Último paso", Modifier.revealIn(shown, 160))
        Spacer(Modifier.height(12.dp))
        Text(
            text = "¿Cómo te llamas?",
            color = Premium.TextHi,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            letterSpacing = (-1).sp,
            modifier = Modifier.revealIn(shown, 220),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Así te saludaremos en FrikiMusic.",
            color = Premium.TextLo,
            fontSize = 15.sp,
            modifier = Modifier.revealIn(shown, 280),
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = name,
            onValueChange = viewModel::updateName,
            placeholder = { Text("Tu nombre") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
            modifier = Modifier
                .fillMaxWidth()
                .revealIn(shown, 340),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { viewModel.confirmName(onFinished) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Premium.TextHi,
                unfocusedTextColor = Premium.TextHi,
                focusedBorderColor = Premium.Accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                cursorColor = Premium.Accent,
                focusedPlaceholderColor = Premium.TextLo,
                unfocusedPlaceholderColor = Premium.TextLo,
            ),
        )
        Spacer(Modifier.height(22.dp))
        PremiumCta(
            text = "Continuar",
            onClick = { viewModel.confirmName(onFinished) },
            enabled = name.isNotBlank(),
            modifier = Modifier.revealIn(shown, 420),
        )
    }
}
