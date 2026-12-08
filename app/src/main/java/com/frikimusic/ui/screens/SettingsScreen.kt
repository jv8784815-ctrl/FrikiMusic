package com.frikimusic.ui.screens

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilterChip
import com.frikimusic.ui.performance.resolvePerformanceRefreshRate
import com.frikimusic.ui.performance.supportedPerformanceRefreshRates
import com.frikimusic.ui.components.LocalBottomBarInset
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.frikimusic.R
import com.frikimusic.data.repository.AudioQuality
import com.frikimusic.data.repository.PlayerEngine
import com.frikimusic.data.repository.StreamEngine
import com.frikimusic.data.repository.CacheSizeOption
import com.frikimusic.ui.components.GlassIconBadge
import com.frikimusic.ui.components.LiquidGlassGlow
import com.frikimusic.ui.components.LiquidGlassPanel
import com.frikimusic.ui.components.StyledPlaybackSlider
import com.frikimusic.ui.theme.AodAutoActivation
import com.frikimusic.ui.theme.AodStyle
import com.frikimusic.ui.theme.AppFont
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.MiniPlayerStyle
import com.frikimusic.ui.theme.WidgetBackgroundMode
import com.frikimusic.ui.theme.WidgetContentMode
import com.frikimusic.ui.theme.PlayerDesign
import com.frikimusic.ui.theme.PlayerSliderStyle
import com.frikimusic.ui.theme.ThemeMode
import com.frikimusic.ui.theme.LyricsMotion
import com.frikimusic.ui.viewmodel.DiscordSettingsViewModel
import com.frikimusic.ui.viewmodel.GeminiApiSettingsViewModel
import com.frikimusic.ui.viewmodel.LyricsTranslationSettingsViewModel
import com.frikimusic.ui.viewmodel.PlayerAudioSettingsViewModel
import com.frikimusic.ui.viewmodel.StorageViewModel
import com.frikimusic.ui.viewmodel.HomeViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun settingsBackgroundBrush(accentColor: Color): Brush {
    val base = MaterialTheme.colorScheme.background
    return Brush.verticalGradient(
        0f to lerp(base, accentColor, 0.18f),
        0.3f to lerp(base, accentColor, 0.06f),
        0.62f to base,
        1f to base,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
internal val settingsTopBarColors: androidx.compose.material3.TopAppBarColors
    @Composable get() = TopAppBarDefaults.centerAlignedTopAppBarColors(
        containerColor = Color.Transparent
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onSpotifyLogin: () -> Unit = {},
    libraryViewModel: com.frikimusic.ui.viewmodel.LibraryViewModel = hiltViewModel(),
    appIconViewModel: com.frikimusic.ui.viewmodel.AppIconViewModel = hiltViewModel(),
    geminiViewModel: GeminiApiSettingsViewModel = hiltViewModel(),
) {
    var showAppearance by remember { mutableStateOf(false) }
    var showPlayerAudio by remember { mutableStateOf(false) }
    var showFrikiMusicAddons by remember { mutableStateOf(false) }
    var showLyricsProviders by remember { mutableStateOf(false) }
    var showStorage by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showRoomSettings by remember { mutableStateOf(false) }
    var showAccounts by remember { mutableStateOf(false) }
    var showAiSettings by remember { mutableStateOf(false) }
    var showFrikiAuth by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val signedIn by libraryViewModel.signedIn.collectAsStateWithLifecycle()
    val spotifySignedIn by libraryViewModel.spotifySignedIn.collectAsStateWithLifecycle()
    val aiDjEnabled by geminiViewModel.aiDjEnabled.collectAsStateWithLifecycle()
    val youtubeLoginLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) libraryViewModel.onLoginResult()
    }
    val onConnectYoutube = { youtubeLoginLauncher.launch(Intent(context, com.frikimusic.ui.auth.YouTubeLoginActivity::class.java)) }

    val inSubScreen = showAppearance || showPlayerAudio || showStorage || showAdvanced ||
        showRoomSettings || showAccounts || showAiSettings || showFrikiAuth || showFrikiMusicAddons || showLyricsProviders
    androidx.activity.compose.BackHandler(enabled = inSubScreen) {
        showAppearance = false
        showPlayerAudio = false
        showFrikiMusicAddons = false
        showLyricsProviders = false
        showStorage = false
        showAdvanced = false
        showRoomSettings = false
        showAccounts = false
        showAiSettings = false
        showFrikiAuth = false
    }

    if (showAppearance) {
        AppearanceSettingsScreen(onBack = { showAppearance = false }, accentColor = accentColor)
        return
    }

    if (showPlayerAudio) {
        PlayerAudioSettingsScreen(onBack = { showPlayerAudio = false }, accentColor = accentColor)
        return
    }

    if (showFrikiMusicAddons) {
        FrikiMusicAddonsScreen(onBack = { showFrikiMusicAddons = false }, accentColor = accentColor)
        return
    }

    if (showLyricsProviders) {
        LyricsProvidersScreen(onBack = { showLyricsProviders = false }, accentColor = accentColor)
        return
    }

    if (showStorage) {
        StorageSettingsScreen(onBack = { showStorage = false }, accentColor = accentColor)
        return
    }

    if (showAdvanced) {
        AdvancedSettingsScreen(onBack = { showAdvanced = false }, accentColor = accentColor)
        return
    }

    if (showRoomSettings) {
        RoomScreen(onBack = { showRoomSettings = false }, accentColor = accentColor)
        return
    }

    if (showAiSettings) {
        AiSettingsScreen(onBack = { showAiSettings = false }, accentColor = accentColor)
        return
    }

    if (showFrikiAuth) {
        FrikiAuthSettingsScreen(onBack = { showFrikiAuth = false }, accentColor = accentColor)
        return
    }

    if (showAccounts) {
        AccountsSettingsScreen(
            onBack = { showAccounts = false },
            accentColor = accentColor,
            signedIn = signedIn,
            spotifySignedIn = spotifySignedIn,
            onConnectYoutube = onConnectYoutube,
            onSignOutYoutube = libraryViewModel::signOut,
            onConnectSpotify = onSpotifyLogin,
            onSignOutSpotify = libraryViewModel::signOutSpotify,
        )
        return
    }

    val colors = MaterialTheme.colorScheme
    val linkedServices = listOfNotNull(
        "YouTube Music".takeIf { signedIn },
        "Spotify".takeIf { spotifySignedIn },
    )
    val violet = lerp(colors.primary, Color(0xFF7C4DFF), 0.55f)
    val teal = lerp(colors.secondary, Color(0xFF00BFA5), 0.55f)
    val amber = lerp(colors.tertiary, Color(0xFFFFA000), 0.55f)
    val rose = lerp(colors.primary, Color(0xFFFF4F8B), 0.55f)
    val sky = lerp(colors.secondary, Color(0xFF29B6F6), 0.55f)
    val experienceGroup = listOf(
        SettingsMenuItem(
            key = "appearance",
            icon = Icons.Default.Palette,
            title = "Apariencia",
            subtitle = "Tema, colores y reproductor",
            accent = rose,
            onClick = { showAppearance = true },
        ),
        SettingsMenuItem(
            key = "player_audio",
            icon = Icons.Outlined.GraphicEq,
            title = "Reproductor y audio",
            subtitle = "Mezcla, calidad y silencios",
            accent = sky,
            onClick = { showPlayerAudio = true },
        ),
        SettingsMenuItem(
            key = "ai_dj",
            icon = Icons.Default.AutoAwesome,
            title = "DJ con IA",
            subtitle = if (aiDjEnabled) "Voz, gustos y memoria del DJ" else "Actívalo con tu API key de Gemini",
            accent = amber,
            badge = if (aiDjEnabled) "ON" else null,
            onClick = { showAiSettings = true },
        ),
        SettingsMenuItem(
            key = "room",
            icon = Icons.Default.Groups,
            title = "Modo Sala",
            subtitle = "Escucha en sincronía con otras personas",
            accent = teal,
            onClick = { showRoomSettings = true },
        ),
    )
    val extensionsGroup = listOf(
        SettingsMenuItem(
            key = "addons",
            icon = Icons.Outlined.Extension,
            title = "Addons",
            subtitle = "Amplía FrikiMusic con fuentes de audio extra",
            accent = violet,
            onClick = { showFrikiMusicAddons = true },
        ),
        SettingsMenuItem(
            key = "lyrics_providers",
            icon = Icons.Outlined.Lyrics,
            title = "Proveedores de letras",
            subtitle = "Activa, ordena y quita las fuentes de letras",
            accent = violet,
            onClick = { showLyricsProviders = true },
        ),
    )
    val dataGroup = listOf(
        SettingsMenuItem(
            key = "storage",
            icon = Icons.Outlined.Storage,
            title = "Almacenamiento",
            subtitle = "Cachés y descargas",
            accent = sky,
            onClick = { showStorage = true },
        ),
        SettingsMenuItem(
            key = "advanced",
            icon = Icons.Outlined.Science,
            title = "Avanzado",
            subtitle = "Discord Rich Presence",
            accent = amber,
            onClick = { showAdvanced = true },
        ),
    )
    val accountGroup = listOf(
        SettingsMenuItem(
            key = "friki_auth",
            icon = Icons.Default.Lock,
            title = "Friki Auth",
            subtitle = "Gestiona tu cuenta social, nombre y contraseña",
            accent = violet,
            onClick = { showFrikiAuth = true },
        ),
    )

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Ajustes", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            ),
        ) {
            item(key = "settings_profile") {
                SettingsProfileHeader(
                    title = if (linkedServices.isEmpty()) "Conecta tus cuentas" else "Cuentas conectadas",
                    subtitle = if (linkedServices.isEmpty()) {
                        "Inicia sesión para traer tu biblioteca y recomendaciones"
                    } else {
                        linkedServices.joinToString(" · ")
                    },
                    icon = Icons.Default.AccountCircle,
                    onClick = { showAccounts = true },
                )
            }
            item(key = "settings_spacing_0") { Spacer(Modifier.height(20.dp)) }
            item(key = "settings_header_experience") { SettingsSectionHeader("Experiencia") }
            item(key = "settings_group_experience") { SettingsMenuGroup(experienceGroup) }
            item(key = "settings_spacing_1") { Spacer(Modifier.height(SettingsDimensions.SectionSpacing)) }
            item(key = "settings_header_extensions") { SettingsSectionHeader("Extensiones") }
            item(key = "settings_group_extensions") { SettingsMenuGroup(extensionsGroup) }
            item(key = "settings_spacing_2") { Spacer(Modifier.height(SettingsDimensions.SectionSpacing)) }
            item(key = "settings_header_data") { SettingsSectionHeader("Datos") }
            item(key = "settings_group_data") { SettingsMenuGroup(dataGroup) }
            item(key = "settings_spacing_3") { Spacer(Modifier.height(SettingsDimensions.SectionSpacing)) }
            item(key = "settings_header_account") { SettingsSectionHeader("Cuenta social") }
            item(key = "settings_group_friki_auth") { SettingsMenuGroup(accountGroup) }
            item(key = "settings_spacing_4") { Spacer(Modifier.height(SettingsDimensions.SectionSpacing)) }
            item(key = "settings_header_community") { SettingsSectionHeader("Comunidad") }
            item(key = "settings_community") {
                Column(
                    modifier = Modifier.padding(horizontal = SettingsDimensions.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DonationSupportCard()
                    WhatsAppChannelCard()
                }
            }
            item(key = "settings_spacing_5") { Spacer(Modifier.height(SettingsDimensions.SectionSpacing)) }
            item(key = "settings_header_about") { SettingsSectionHeader("Acerca de") }
            item(key = "settings_about") {
                Column(
                    modifier = Modifier.padding(horizontal = SettingsDimensions.ScreenHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppVersionCard(accentColor = accentColor)
                    AppIconPickerCard(viewModel = appIconViewModel, accentColor = accentColor)
                    CreatorCreditCard()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountsSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    signedIn: Boolean,
    spotifySignedIn: Boolean,
    onConnectYoutube: () -> Unit,
    onSignOutYoutube: () -> Unit,
    onConnectSpotify: () -> Unit,
    onSignOutSpotify: () -> Unit,
) {
    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Cuentas", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            ),
        ) {
            item {
                AccountsCard(
                    signedIn = signedIn,
                    spotifySignedIn = spotifySignedIn,
                    accentColor = accentColor,
                    onConnectYoutube = onConnectYoutube,
                    onSignOutYoutube = onSignOutYoutube,
                    onConnectSpotify = onConnectSpotify,
                    onSignOutSpotify = onSignOutSpotify,
                )
            }
        }
    }
}

@Composable
private fun DonationSupportCard() {
    val context = LocalContext.current
    val shape = RoundedCornerShape(24.dp)
    val gradient = Brush.linearGradient(
        colors = listOf(Color(0xFFFF6FA5), Color(0xFF9B5DE5), Color(0xFFFF9142))
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(gradient)
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/josexo67"))
                    )
                }
            }
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Coffee,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Apoya FrikiMusic",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "Invítame a un café en Ko-fi",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun WhatsAppChannelCard() {
    val context = LocalContext.current
    val shape = RoundedCornerShape(24.dp)
    val gradient = Brush.linearGradient(
        colors = listOf(Color(0xFF25D366), Color(0xFF128C7E))
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(gradient)
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.whatsapp.com/channel/0029VbDIBXhGufIxjlrUvI3s")
                        )
                    )
                }
            }
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_whatsapp),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Novedades de la app",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "Únete al canal de WhatsApp de FrikiMusic",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun AppIconPickerCard(
    viewModel: com.frikimusic.ui.viewmodel.AppIconViewModel,
    accentColor: Color,
) {
    val context = LocalContext.current
    val currentIcon by viewModel.currentIcon.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }

    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true },
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = drawableIdFor(context, currentIcon.drawableName)),
                contentDescription = currentIcon.label,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Ícono de la app",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    currentIcon.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPicker) {
        AppIconPickerDialog(
            viewModel = viewModel,
            currentIcon = currentIcon,
            accentColor = accentColor,
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun AppIconPickerDialog(
    viewModel: com.frikimusic.ui.viewmodel.AppIconViewModel,
    currentIcon: com.frikimusic.data.repository.AppIcon,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    "Elige el ícono de la app",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 460.dp)
                ) {
                    items(viewModel.allIcons) { icon ->
                        AppIconOptionRow(
                            icon = icon,
                            selected = icon == currentIcon,
                            accentColor = accentColor,
                            onClick = {
                                viewModel.selectIcon(icon)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconOptionRow(
    icon: com.frikimusic.data.repository.AppIcon,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) accentColor.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = drawableIdFor(context, icon.drawableName)),
            contentDescription = icon.label,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Fandom: ${icon.fandom ?: "Ninguno"}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                "By: ${icon.credit}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Seleccionado",
                tint = accentColor
            )
        }
    }
}

private fun drawableIdFor(context: android.content.Context, name: String): Int =
    context.resources.getIdentifier(name, "drawable", context.packageName)

@Composable
private fun AppVersionCard(accentColor: Color) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull()
            .orEmpty()
            .ifBlank { "3.1.4" }
    }
    val badgeShape = RoundedCornerShape(18.dp)
    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(badgeShape)
                    .background(accentColor.copy(alpha = 0.24f))
                    .border(BorderStroke(0.8.dp, Color.White.copy(alpha = 0.30f)), badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "フ",
                    color = accentColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "FrikiMusic",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        "v$versionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountsCard(
    signedIn: Boolean,
    spotifySignedIn: Boolean,
    accentColor: Color,
    onConnectYoutube: () -> Unit,
    onSignOutYoutube: () -> Unit,
    onConnectSpotify: () -> Unit,
    onSignOutSpotify: () -> Unit,
) {
    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Cuentas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                "Conecta tus servicios para sincronizar tu música",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            AccountRow(
                logo = { com.frikimusic.ui.components.YoutubeMusicLogo(size = 40.dp) },
                title = "YouTube Music",
                connected = signedIn,
                accentColor = accentColor,
                onConnect = onConnectYoutube,
                onDisconnect = onSignOutYoutube,
            )
            Spacer(Modifier.height(12.dp))
            AccountRow(
                logo = { com.frikimusic.ui.components.SpotifyLogo(size = 40.dp) },
                title = "Spotify",
                connected = spotifySignedIn,
                accentColor = accentColor,
                onConnect = onConnectSpotify,
                onDisconnect = onSignOutSpotify,
            )
        }
    }
}

@Composable
private fun AccountRow(
    logo: @Composable () -> Unit,
    title: String,
    connected: Boolean,
    accentColor: Color,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) { logo() }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                if (connected) "Conectado" else "Toca para iniciar sesión",
                style = MaterialTheme.typography.bodySmall,
                color = if (connected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (connected) {
            TextButton(onClick = onDisconnect) { Text("Salir") }
        } else {
            androidx.compose.material3.Button(
                onClick = onConnect,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = accentColor)
            ) { Text("Conectar") }
        }
    }
}

@Composable
private fun CreatorCreditCard() {
    val gold = Color(0xFFD4AF37)
    val goldLight = Color(0xFFF6E4B3)
    val goldDeep = Color(0xFF9C7A22)
    val goldBorderBrush = Brush.linearGradient(
        colors = listOf(
            goldLight.copy(alpha = 0.9f),
            gold.copy(alpha = 0.25f),
            goldDeep.copy(alpha = 0.15f),
            gold.copy(alpha = 0.55f),
        )
    )
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .border(BorderStroke(1.4.dp, goldBorderBrush), cardShape)
    ) {
        LiquidGlassGlow(gold, modifier = Modifier.matchParentSize())
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.34f))
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            goldLight.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "BY JOSEXO",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    brush = Brush.linearGradient(
                        colors = listOf(goldLight, gold, goldDeep, gold, goldLight)
                    )
                ),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "CREADOR DE FRIKIMUSIC",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 2.sp
                ),
                color = goldLight.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            val imageShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .clip(imageShape)
                    .border(BorderStroke(1.dp, goldLight.copy(alpha = 0.45f)), imageShape)
                    .background(Color.Black.copy(alpha = 0.18f))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_josexo_2026),
                    contentDescription = "Firma de Josexo",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    translationViewModel: LyricsTranslationSettingsViewModel = hiltViewModel(),
) {
    val settings = LocalAppearanceSettings.current
    val homeViewModel: HomeViewModel = hiltViewModel()
    val spotifyAuthenticated by homeViewModel.spotifyAuthenticated.collectAsStateWithLifecycle()
    val spotifyHome by homeViewModel.spotifyHome.collectAsStateWithLifecycle()
    var showThemePicker by remember { mutableStateOf(false) }
    var showCornerPicker by remember { mutableStateOf(false) }
    var showLyricsMotionPicker by remember { mutableStateOf(false) }
    var showSliderStylePicker by remember { mutableStateOf(false) }
    var showPlayerDesignPicker by remember { mutableStateOf(false) }
    var showMiniPlayerStylePicker by remember { mutableStateOf(false) }
    var showCanvasSettings by remember { mutableStateOf(false) }
    var showFontPicker by remember { mutableStateOf(false) }
    var showTranslationLanguagePicker by remember { mutableStateOf(false) }
    var showAodStylePicker by remember { mutableStateOf(false) }
    var showAodAutoActivationPicker by remember { mutableStateOf(false) }
    var showWidgetBackgroundModePicker by remember { mutableStateOf(false) }
    var showWidgetContentModePicker by remember { mutableStateOf(false) }
    val useDarkControls = settings.themeMode != ThemeMode.LIGHT
    val translationEnabled by translationViewModel.enabled.collectAsStateWithLifecycle()
    val translationLanguage by translationViewModel.targetLanguage.collectAsStateWithLifecycle()
    val translationLanguageLabel = LyricsTranslationSettingsViewModel.SUPPORTED_LANGUAGES
        .firstOrNull { it.code == translationLanguage }?.label ?: translationLanguage

    if (showCanvasSettings) {
        CanvasSettingsScreen(onBack = { showCanvasSettings = false }, accentColor = accentColor)
        return
    }

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Apariencia", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            )
        ) {
            item { PreferenceHeader("APARIENCIA REPRODUCTOR COMPLETO") }
            item {
                AppLookSelector(
                    selected = settings.appLook,
                    accentColor = accentColor,
                    onSelect = settings::updateAppLook,
                )
            }

            item { PreferenceHeader("TEMA") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.DarkMode,
                        title = "Modo de tema",
                        subtitle = settings.themeMode.label(),
                        accentColor = accentColor,
                        onClick = { showThemePicker = true }
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Default.Palette,
                        title = "Colores dinámicos",
                        subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "Usa los colores de tu dispositivo"
                        } else {
                            "Disponible desde Android 12"
                        },
                        checked = settings.dynamicColor,
                        accentColor = accentColor,
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        onCheckedChange = settings::updateDynamicColor
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Default.DarkMode,
                        title = "Negro puro",
                        subtitle = "Fondo AMOLED para el modo oscuro",
                        checked = settings.pureBlack,
                        accentColor = accentColor,
                        enabled = useDarkControls,
                        onCheckedChange = settings::updatePureBlack
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Default.BlurOn,
                        title = "Liquid Glass",
                        subtitle = "Paneles translúcidos con efecto de cristal",
                        checked = settings.liquidGlassEnabled,
                        accentColor = accentColor,
                        showDivider = false,
                        onCheckedChange = settings::updateLiquidGlassEnabled
                    )
                }
            }

            item { PreferenceHeader("RENDIMIENTO") }
            item {
                val composeView = androidx.compose.ui.platform.LocalView.current
                val supportedRefreshRates = remember(composeView) {
                    composeView.display.supportedPerformanceRefreshRates()
                }
                val selectedRefreshRate = remember(supportedRefreshRates, settings.performanceRefreshRate) {
                    composeView.display.resolvePerformanceRefreshRate(settings.performanceRefreshRate)
                }
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Default.Speed,
                        title = "Alto rendimiento",
                        subtitle = if (settings.highPerformanceMode) {
                            "Usando hasta $selectedRefreshRate Hz"
                        } else {
                            "Fuerza la app a usar la tasa de refresco alta de tu pantalla"
                        },
                        checked = settings.highPerformanceMode,
                        accentColor = accentColor,
                        showDivider = settings.highPerformanceMode,
                        onCheckedChange = settings::updateHighPerformanceMode
                    )
                    if (settings.highPerformanceMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 56.dp, end = 16.dp, bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            supportedRefreshRates.forEach { rate ->
                                FilterChip(
                                    selected = rate == selectedRefreshRate,
                                    onClick = { settings.updatePerformanceRefreshRate(rate) },
                                    label = { Text("$rate Hz") },
                                )
                            }
                        }
                    }
                }
            }

            item { PreferenceHeader("TIPOGRAFÍA") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.TextFields,
                        title = "Fuente",
                        subtitle = settings.appFont.label(),
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showFontPicker = true }
                    )
                }
            }

            item { PreferenceHeader("PORTADAS Y REPRODUCTOR") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Default.Photo,
                        title = "Color de la portada",
                        subtitle = "Tiñe el fondo del reproductor con la canción actual",
                        checked = settings.useArtworkColors,
                        accentColor = accentColor,
                        onCheckedChange = settings::updateUseArtworkColors
                    )
                    PreferenceRow(
                        icon = Icons.Default.RoundedCorner,
                        title = "Esquinas de las portadas",
                        subtitle = "${settings.thumbnailCornerRadius.toInt()} dp",
                        accentColor = accentColor,
                        onClick = { showCornerPicker = true }
                    )
                    PreferenceRow(
                        icon = Icons.Default.Tune,
                        title = "Estilo de control deslizante del reproductor",
                        subtitle = settings.playerSliderStyle.label(),
                        accentColor = accentColor,
                        onClick = { showSliderStylePicker = true }
                    )
                    PreferenceRow(
                        icon = Icons.Default.ViewCarousel,
                        title = "Diseño del reproductor",
                        subtitle = settings.playerDesign.label(),
                        accentColor = accentColor,
                        onClick = { showPlayerDesignPicker = true }
                    )
                    PreferenceRow(
                        icon = Icons.Default.ViewCarousel,
                        title = "Estilo del mini reproductor",
                        subtitle = settings.miniPlayerStyle.label(),
                        accentColor = accentColor,
                        onClick = { showMiniPlayerStylePicker = true }
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Default.Info,
                        title = "Mostrar códec en el reproductor",
                        subtitle = "Muestra el códec, bitrate y sample rate debajo de la línea de tiempo",
                        checked = settings.showCodecOnPlayer,
                        accentColor = accentColor,
                        showDivider = false,
                        onCheckedChange = settings::updateShowCodecOnPlayer
                    )
                }
            }

            item { PreferenceHeader("CANVAS") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.Videocam,
                        title = "Canvas",
                        subtitle = "Video animado en la portada, fuentes, datos y caché",
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showCanvasSettings = true }
                    )
                }
            }

            item { PreferenceHeader("PORTADA ANIMADA COMO FONDO") }
            item {
                CanvasWallpaperSettingsCard(
                    accentColor = accentColor,
                    onOpenCanvasSettings = { showCanvasSettings = true },
                )
            }

            item { PreferenceHeader("PANTALLA DE INICIO") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Default.ViewCarousel,
                        title = "Chips de categorías",
                        subtitle = "Muestra accesos como Relax y Focus",
                        checked = settings.showHomeChips,
                        accentColor = accentColor,
                        showDivider = false,
                        onCheckedChange = settings::updateShowHomeChips
                    )
                }
            }

            item { PreferenceHeader("SPOTIFY EN INICIO") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Default.MusicNote,
                        title = "Mostrar contenido de Spotify",
                        subtitle = if (spotifyAuthenticated) "Activa o desactiva todo el contenido personalizado de Spotify" else "Inicia sesión con Spotify para cargar estas secciones",
                        checked = settings.showSpotifyContent,
                        accentColor = accentColor,
                        onCheckedChange = settings::updateShowSpotifyContent,
                        showDivider = true,
                    )
                    if (settings.showSpotifyContent) {
                        val knownSpotifySections = listOf(
                            "Sigue escuchando",
                            "Hecho para ti",
                            "Daily Mix",
                            "Discover Weekly",
                            "Release Radar",
                            "Descubre",
                            "Novedades",
                            "Tus mezclas",
                            "Más como",
                            "Estaciones recomendadas",
                        )
                        val loadedSpotifySections = spotifyHome?.sections.orEmpty().mapNotNull { it.title?.takeIf(String::isNotBlank) }
                        (knownSpotifySections + loadedSpotifySections).distinct().forEach { title ->
                            SwitchPreferenceRow(
                                icon = Icons.Default.ViewCarousel,
                                title = title,
                                subtitle = if (loadedSpotifySections.contains(title)) "Sección disponible en tu inicio de Spotify" else "Mostrar cuando Spotify la entregue",
                                checked = settings.isSpotifySectionVisible(title),
                                accentColor = accentColor,
                                showDivider = true,
                                onCheckedChange = { settings.updateSpotifySectionVisibility(title, it) },
                            )
                        }
                    }
                }
            }

            item { PreferenceHeader("LETRAS") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.ViewCarousel,
                        title = "Animación de letras",
                        subtitle = settings.lyricsMotion.label(),
                        accentColor = accentColor,
                        onClick = { showLyricsMotionPicker = true }
                    )
                    SliderPreferenceRow(
                        title = "Tamaño del texto",
                        value = settings.lyricsTextSize,
                        valueLabel = "${settings.lyricsTextSize.toInt()} sp",
                        range = 18f..34f,
                        onValueChange = settings::updateLyricsTextSize
                    )
                    SliderPreferenceRow(
                        title = "Separación entre líneas",
                        value = settings.lyricsLineSpacing,
                        valueLabel = "${settings.lyricsLineSpacing.toInt()} dp",
                        range = 8f..32f,
                        onValueChange = settings::updateLyricsLineSpacing
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Default.Translate,
                        title = "Traducir letras",
                        subtitle = "Muestra la traducción debajo de la letra original",
                        checked = translationEnabled,
                        accentColor = accentColor,
                        showDivider = translationEnabled,
                        onCheckedChange = translationViewModel::setEnabled
                    )
                    if (translationEnabled) {
                        PreferenceRow(
                            icon = Icons.Default.Language,
                            title = "Idioma de traducción",
                            subtitle = translationLanguageLabel,
                            accentColor = accentColor,
                            showDivider = false,
                            onClick = { showTranslationLanguagePicker = true }
                        )
                    }
                }
            }

            item { PreferenceHeader("PANTALLA ACTIVA (AOD)") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.Fullscreen,
                        title = "Estilo",
                        subtitle = settings.aodStyle.label(),
                        accentColor = accentColor,
                        onClick = { showAodStylePicker = true }
                    )
                    PreferenceRow(
                        icon = Icons.Default.Timer,
                        title = "Activación automática",
                        subtitle = settings.aodAutoActivation.label(),
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showAodAutoActivationPicker = true }
                    )
                }
            }
            item {
                Text(
                    "Se activa sola cuando no tocas la pantalla durante el tiempo elegido, mientras el reproductor está abierto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("WIDGET DE PANTALLA DE INICIO") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Outlined.Wallpaper,
                        title = "Modo de fondo",
                        subtitle = settings.widgetBackgroundMode.label(),
                        accentColor = accentColor,
                        onClick = { showWidgetBackgroundModePicker = true }
                    )
                    SliderPreferenceRow(
                        title = "Opacidad del scrim",
                        value = settings.widgetScrimOpacity,
                        valueLabel = "${settings.widgetScrimOpacity.toInt()}%",
                        range = 0f..100f,
                        onValueChange = settings::updateWidgetScrimOpacity
                    )
                    SliderPreferenceRow(
                        title = "Radio de esquinas",
                        value = settings.widgetCornerRadius,
                        valueLabel = "${settings.widgetCornerRadius.toInt()} dp",
                        range = 0f..32f,
                        onValueChange = settings::updateWidgetCornerRadius
                    )
                    SwitchPreferenceRow(
                        icon = Icons.Filled.LinearScale,
                        title = "Barra de progreso",
                        subtitle = "Mostrarla en el widget",
                        checked = settings.widgetShowProgressBar,
                        accentColor = accentColor,
                        onCheckedChange = settings::updateWidgetShowProgressBar
                    )
                    PreferenceRow(
                        icon = Icons.Default.MusicNote,
                        title = "Información a mostrar",
                        subtitle = settings.widgetContentMode.label(),
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showWidgetContentModePicker = true }
                    )
                }
            }
        }
    }

    if (showThemePicker) {
        ChoiceDialog(
            title = "Modo de tema",
            choices = ThemeMode.entries.map { it to it.label() },
            selected = settings.themeMode,
            onSelect = {
                settings.updateThemeMode(it)
                showThemePicker = false
            },
            onDismiss = { showThemePicker = false }
        )
    }

    if (showCornerPicker) {
        ChoiceDialog(
            title = "Esquinas de las portadas",
            choices = listOf(0f to "Cuadradas", 8f to "Suaves", 16f to "Redondeadas", 24f to "Muy redondeadas"),
            selected = settings.thumbnailCornerRadius,
            onSelect = {
                settings.updateThumbnailCornerRadius(it)
                showCornerPicker = false
            },
            onDismiss = { showCornerPicker = false }
        )
    }

    if (showLyricsMotionPicker) {
        ChoiceDialog(
            title = "Animación de letras",
            choices = LyricsMotion.entries.map { it to it.label() },
            selected = settings.lyricsMotion,
            onSelect = {
                settings.updateLyricsMotion(it)
                showLyricsMotionPicker = false
            },
            onDismiss = { showLyricsMotionPicker = false }
        )
    }

    if (showTranslationLanguagePicker) {
        ChoiceDialog(
            title = "Idioma de traducción",
            choices = LyricsTranslationSettingsViewModel.SUPPORTED_LANGUAGES.map { it.code to it.label },
            selected = translationLanguage,
            onSelect = {
                translationViewModel.setTargetLanguage(it)
                showTranslationLanguagePicker = false
            },
            onDismiss = { showTranslationLanguagePicker = false }
        )
    }

    if (showPlayerDesignPicker) {
        PlayerDesignPickerDialog(
            selected = settings.playerDesign,
            onSelect = {
                settings.updatePlayerDesign(it)
                showPlayerDesignPicker = false
            },
            onDismiss = { showPlayerDesignPicker = false }
        )
    }

    if (showMiniPlayerStylePicker) {
        MiniPlayerStylePickerDialog(
            selected = settings.miniPlayerStyle,
            onSelect = {
                settings.updateMiniPlayerStyle(it)
                showMiniPlayerStylePicker = false
            },
            onDismiss = { showMiniPlayerStylePicker = false }
        )
    }

    if (showSliderStylePicker) {
        PlayerSliderStylePickerDialog(
            selected = settings.playerSliderStyle,
            onSelect = {
                settings.updatePlayerSliderStyle(it)
                showSliderStylePicker = false
            },
            onDismiss = { showSliderStylePicker = false }
        )
    }

    if (showFontPicker) {
        ChoiceDialog(
            title = "Fuente",
            choices = AppFont.entries.map { it to it.label() },
            selected = settings.appFont,
            onSelect = {
                settings.updateAppFont(it)
                showFontPicker = false
            },
            onDismiss = { showFontPicker = false }
        )
    }

    if (showAodStylePicker) {
        ChoiceDialog(
            title = "Estilo de pantalla activa",
            choices = AodStyle.entries.map { it to it.label() },
            selected = settings.aodStyle,
            onSelect = {
                settings.updateAodStyle(it)
                showAodStylePicker = false
            },
            onDismiss = { showAodStylePicker = false }
        )
    }

    if (showAodAutoActivationPicker) {
        ChoiceDialog(
            title = "Activación automática",
            choices = AodAutoActivation.entries.map { it to it.label() },
            selected = settings.aodAutoActivation,
            onSelect = {
                settings.updateAodAutoActivation(it)
                showAodAutoActivationPicker = false
            },
            onDismiss = { showAodAutoActivationPicker = false }
        )
    }

    if (showWidgetBackgroundModePicker) {
        ChoiceDialog(
            title = "Modo de fondo",
            choices = WidgetBackgroundMode.entries.map { it to it.label() },
            selected = settings.widgetBackgroundMode,
            onSelect = {
                settings.updateWidgetBackgroundMode(it)
                showWidgetBackgroundModePicker = false
            },
            onDismiss = { showWidgetBackgroundModePicker = false }
        )
    }

    if (showWidgetContentModePicker) {
        ChoiceDialog(
            title = "Información a mostrar",
            choices = WidgetContentMode.entries.map { it to it.label() },
            selected = settings.widgetContentMode,
            onSelect = {
                settings.updateWidgetContentMode(it)
                showWidgetContentModePicker = false
            },
            onDismiss = { showWidgetContentModePicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerAudioSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: PlayerAudioSettingsViewModel = hiltViewModel(),
) {
    val crossfadeEnabled by viewModel.crossfadeEnabled.collectAsStateWithLifecycle()
    val crossfadeSeconds by viewModel.crossfadeSeconds.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val streamEngine by viewModel.streamEngine.collectAsStateWithLifecycle()
    val playerEngine by viewModel.playerEngine.collectAsStateWithLifecycle()
    val skipSilenceEnabled by viewModel.skipSilenceEnabled.collectAsStateWithLifecycle()
    val normalizeVolumeEnabled by viewModel.normalizeVolumeEnabled.collectAsStateWithLifecycle()
    var showAudioQualityPicker by remember { mutableStateOf(false) }
    var showStreamEnginePicker by remember { mutableStateOf(false) }
    var showPlayerEnginePicker by remember { mutableStateOf(false) }
    val highQualityAvailable = viewModel.highQualityAvailable
    val highQualityError = viewModel.highQualityError

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Reproductor y audio", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            )
        ) {
            item { PreferenceHeader("MOTOR DE REPRODUCCIÓN") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Outlined.HighQuality,
                        title = "Motor de reproducción",
                        subtitle = if (playerEngine == PlayerEngine.HIGH_QUALITY && highQualityAvailable) {
                            PlayerEngine.HIGH_QUALITY.label()
                        } else {
                            PlayerEngine.STANDARD.label()
                        },
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showPlayerEnginePicker = true }
                    )
                }
            }
            item {
                Text(
                    if (highQualityAvailable) {
                        "Estándar usa el reproductor de Android. Motor propio es el motor de audio de FrikiMusic, hecho en Rust, y suena mejor. Con él todavía no funciona Recortar silencios."
                    } else {
                        "El Motor propio no está disponible en este dispositivo. Motivo: ${highQualityError ?: "la librería nativa no está incluida en este APK"}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("CALIDAD DE AUDIO") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Outlined.HighQuality,
                        title = "Calidad de audio",
                        subtitle = audioQuality.label(),
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showAudioQualityPicker = true }
                    )
                }
            }
            item {
                Text(
                    "Más calidad usa más datos. Automática elige la mejor para cada canción.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("MOTOR DE EXTRACCIÓN") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Outlined.SettingsInputAntenna,
                        title = "Motor de extracción",
                        subtitle = streamEngine.label(),
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showStreamEnginePicker = true }
                    )
                }
            }
            item {
                Text(
                    "De dónde sale el audio de cada canción, para reproducir y para descargar. NewPipe es el original. InnerTube prueba varios clientes de YouTube y suele dar más calidades.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("MEZCLA DE PISTAS") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Outlined.GraphicEq,
                        title = "Mezclar canciones",
                        subtitle = "La siguiente canción empieza a sonar antes de que termine la actual",
                        checked = crossfadeEnabled,
                        accentColor = accentColor,
                        onCheckedChange = viewModel::setCrossfadeEnabled
                    )
                    SliderPreferenceRow(
                        title = "Segundos de solape",
                        value = crossfadeSeconds.toFloat(),
                        valueLabel = "$crossfadeSeconds s",
                        range = PlayerAudioSettingsViewModel.SECONDS_RANGE.first.toFloat()..PlayerAudioSettingsViewModel.SECONDS_RANGE.last.toFloat(),
                        steps = (PlayerAudioSettingsViewModel.SECONDS_RANGE.last - PlayerAudioSettingsViewModel.SECONDS_RANGE.first - 1)
                            .coerceAtLeast(0),
                        enabled = crossfadeEnabled,
                        showDivider = false,
                        onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) }
                    )
                }
            }
            item {
                Text(
                    "Con $crossfadeSeconds s, la siguiente canción arranca $crossfadeSeconds segundos antes de que termine la actual, y ambas suenan mezcladas ese tramo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("VOLUMEN") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Outlined.Equalizer,
                        title = "Normalizar volumen",
                        subtitle = "Empareja la sonoridad entre canciones (EBU R128, -14 LUFS)",
                        checked = normalizeVolumeEnabled,
                        accentColor = accentColor,
                        showDivider = false,
                        onCheckedChange = viewModel::setNormalizeVolumeEnabled
                    )
                }
            }
            item {
                Text(
                    "Analiza cada canción la primera vez que suena (tarda unos segundos en segundo plano) y guarda el resultado, así que temas muy fuertes o muy flojos quedan al mismo nivel sin que tengas que tocar el volumen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item { PreferenceHeader("REPRODUCCIÓN") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Outlined.FastForward,
                        title = "Recortar silencios",
                        subtitle = "Salta automáticamente los tramos de silencio dentro de una canción",
                        checked = skipSilenceEnabled,
                        accentColor = accentColor,
                        showDivider = false,
                        onCheckedChange = viewModel::setSkipSilenceEnabled
                    )
                }
            }
            item {
                Text(
                    "Detecta en tiempo real los fragmentos sin sonido (por ejemplo entre pistas de un álbum) y los descarta sobre la marcha, sin alterar la velocidad ni el tono del audio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (showAudioQualityPicker) {
        ChoiceDialog(
            title = "Calidad de audio",
            describe = {
                when (it) {
                    AudioQuality.LOW -> "Gasta menos datos."
                    AudioQuality.MEDIUM -> "Un punto medio."
                    AudioQuality.HIGH -> "Buena calidad."
                    AudioQuality.MAXIMUM -> "La mejor, gasta más datos."
                    AudioQuality.AUTOMATIC -> "Elige la mejor para cada canción."
                }
            },
            choices = AudioQuality.entries.map { it to it.label() },
            selected = audioQuality,
            onSelect = {
                viewModel.setAudioQuality(it)
                showAudioQualityPicker = false
            },
            onDismiss = { showAudioQualityPicker = false }
        )
    }

    if (showPlayerEnginePicker) {
        ChoiceDialog(
            title = "Motor de reproducción",
            describe = {
                when (it) {
                    PlayerEngine.STANDARD -> "El reproductor de Android. Es el más compatible."
                    PlayerEngine.HIGH_QUALITY -> "El motor de audio de FrikiMusic, hecho en Rust."
                }
            },
            choices = PlayerEngine.entries.map { it to it.label() },
            selected = if (highQualityAvailable) playerEngine else PlayerEngine.STANDARD,
            onSelect = {
                if (it == PlayerEngine.HIGH_QUALITY && !highQualityAvailable) {
                    com.frikimusic.ui.feedback.AppFeedback.show("El Motor propio no está incluido en esta compilación")
                } else {
                    viewModel.setPlayerEngine(it)
                }
                showPlayerEnginePicker = false
            },
            onDismiss = { showPlayerEnginePicker = false }
        )
    }

    if (showStreamEnginePicker) {
        ChoiceDialog(
            title = "Motor de extracción",
            describe = {
                when (it) {
                    StreamEngine.NEWPIPE -> "El extractor original de la app."
                    StreamEngine.INNERTUBE -> "Prueba varios clientes de YouTube y suele encontrar más calidades."
                }
            },
            choices = StreamEngine.entries.map { it to it.label() },
            selected = streamEngine,
            onSelect = {
                viewModel.setStreamEngine(it)
                showStreamEnginePicker = false
            },
            onDismiss = { showStreamEnginePicker = false }
        )
    }
}

@Composable
internal fun GeminiApiKeyDialog(currentKey: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var value by remember { mutableStateOf(currentKey) }
    var showKey by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("API key de Gemini") },
        text = {
            Column {
                Text(
                    "Es gratis y es tuya: la usas tú solo, con el límite de uso que te da Google a tu cuenta, sin compartir cuota con nadie más.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("API key") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "Ocultar" else "Mostrar")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                            )
                        }
                    },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text("Conseguir API key en Google AI Studio")
                }
                TextButton(
                    onClick = { showGuide = true },
                ) {
                    Text("¿No sabes cómo conseguirla? Ver guía paso a paso")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }, enabled = value.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showGuide) {
        GeminiApiKeyGuideDialog(onDismiss = { showGuide = false })
    }
}

@Composable
private fun GeminiApiKeyGuideDialog(onDismiss: () -> Unit) {
    val steps = listOf(
        "Entra a aistudio.google.com/app/apikey desde el navegador de tu teléfono o de una PC, e inicia sesión con tu cuenta de Google (puedes usar cualquier cuenta, no hace falta que sea especial).",
        "Si es la primera vez que entras, acepta los términos de uso de la API de Gemini que te aparecen en pantalla.",
        "Toca el botón \"Create API key\" (Crear clave de API).",
        "Elige \"Create key in new project\" para que Google te cree un proyecto nuevo automáticamente (es la opción más simple, no requiere configurar nada más).",
        "Copia la clave que aparece en pantalla (empieza con \"AIza...\") y pégala en el campo \"API key\" de FrikiMusic.",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cómo conseguir tu API key") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                steps.forEachIndexed { index, step ->
                    Row(modifier = Modifier.padding(bottom = 10.dp)) {
                        Text(
                            "${index + 1}.",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(step, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "Es gratis para el uso que hace esta función. No compartas esta clave con nadie: si algún día quieres invalidarla, entra de nuevo a aistudio.google.com/app/apikey y bórrala desde ahí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendido")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorageSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: StorageViewModel = hiltViewModel(),
) {
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val smartCutterEnabled by viewModel.smartCutterEnabled.collectAsStateWithLifecycle()
    val songCacheMax by viewModel.songCacheMax.collectAsStateWithLifecycle()
    val imageCacheMax by viewModel.imageCacheMax.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val downloadFolderLabel by viewModel.downloadFolderLabel.collectAsStateWithLifecycle()
    val hasCustomDownloadFolder by viewModel.hasCustomDownloadFolder.collectAsStateWithLifecycle()
    val downloadFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (viewModel.setDownloadFolder(uri)) {
                com.frikimusic.ui.feedback.AppFeedback.show("Las próximas descargas se guardarán en la carpeta elegida")
            } else {
                com.frikimusic.ui.feedback.AppFeedback.show("No se pudo usar esa carpeta")
            }
        }
    }

    var showSongSizePicker by remember { mutableStateOf(false) }
    var showImageSizePicker by remember { mutableStateOf(false) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var confirmClearImageCache by remember { mutableStateOf(false) }
    var confirmClearDownloads by remember { mutableStateOf(false) }

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Almacenamiento", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SmartCutterCard(
                    enabled = smartCutterEnabled,
                    onEnabledChange = viewModel::setSmartCutterEnabled,
                    accentColor = accentColor,
                )
            }

            item { PreferenceHeader("DESCARGAS") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.Download,
                        title = "Carpeta de descargas",
                        subtitle = downloadFolderLabel,
                        accentColor = accentColor,
                        showDivider = hasCustomDownloadFolder,
                        onClick = { downloadFolderLauncher.launch(null) }
                    )
                    if (hasCustomDownloadFolder) {
                        PreferenceRow(
                            icon = Icons.Default.Tune,
                            title = "Usar la carpeta predeterminada",
                            subtitle = "Música/FrikiMusic",
                            accentColor = accentColor,
                            showDivider = false,
                            onClick = { viewModel.resetDownloadFolder() }
                        )
                    }
                }
            }
            item {
                CacheInfoRow(
                    icon = Icons.Default.Download,
                    title = "Canciones descargadas",
                    subtitle = "${formatBytes(usage.downloadsUsedBytes)} usados",
                    accentColor = accentColor,
                )
            }
            item {
                DestructiveActionButton(
                    text = "Eliminar todas las descargas",
                    enabled = !busy,
                    onClick = { confirmClearDownloads = true }
                )
            }

            item { PreferenceHeader("CACHÉ DE CANCIONES") }
            item {
                CacheUsageCard(
                    icon = Icons.Default.MusicNote,
                    title = "Cache de canción",
                    usedBytes = usage.songCacheUsedBytes,
                    maxBytes = songCacheMax.bytes,
                    accentColor = accentColor,
                )
            }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.Tune,
                        title = "Tamaño máximo de cache",
                        subtitle = songCacheMax.label,
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showSongSizePicker = true }
                    )
                }
            }
            item {
                DestructiveActionButton(
                    text = "Eliminar cache de canciones",
                    enabled = !busy,
                    onClick = { confirmClearSongCache = true }
                )
            }

            item { PreferenceHeader("CACHÉ DE IMÁGENES") }
            item {
                CacheUsageCard(
                    icon = Icons.Default.Photo,
                    title = "Cache de imagen",
                    usedBytes = usage.imageCacheUsedBytes,
                    maxBytes = imageCacheMax.bytes,
                    accentColor = accentColor,
                )
            }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Default.Tune,
                        title = "Tamaño máximo de cache",
                        subtitle = imageCacheMax.label,
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showImageSizePicker = true }
                    )
                }
            }
            item {
                DestructiveActionButton(
                    text = "Eliminar cache de imágenes",
                    enabled = !busy,
                    onClick = { confirmClearImageCache = true }
                )
            }
        }
    }

    if (showSongSizePicker) {
        ChoiceDialog(
            title = "Tamaño máximo de cache",
            choices = CacheSizeOption.entries.filter { it != CacheSizeOption.UNLIMITED }.map { it to it.label },
            selected = songCacheMax,
            onSelect = {
                viewModel.setSongCacheMax(it)
                showSongSizePicker = false
            },
            onDismiss = { showSongSizePicker = false }
        )
    }

    if (showImageSizePicker) {
        ChoiceDialog(
            title = "Tamaño máximo de cache",
            choices = CacheSizeOption.entries.filter { it != CacheSizeOption.UNLIMITED }.map { it to it.label },
            selected = imageCacheMax,
            onSelect = {
                viewModel.setImageCacheMax(it)
                showImageSizePicker = false
            },
            onDismiss = { showImageSizePicker = false }
        )
    }

    if (confirmClearSongCache) {
        ConfirmDialog(
            title = "Eliminar cache de canciones",
            message = "Se borrará el audio guardado temporalmente en este dispositivo. Las canciones descargadas para escuchar sin conexión no se ven afectadas.",
            onConfirm = {
                viewModel.clearSongCache()
                confirmClearSongCache = false
            },
            onDismiss = { confirmClearSongCache = false }
        )
    }

    if (confirmClearImageCache) {
        ConfirmDialog(
            title = "Eliminar cache de imágenes",
            message = "Se borrarán las portadas guardadas temporalmente. Volverán a descargarse la próxima vez que se muestren.",
            onConfirm = {
                viewModel.clearImageCache()
                confirmClearImageCache = false
            },
            onDismiss = { confirmClearImageCache = false }
        )
    }

    if (confirmClearDownloads) {
        ConfirmDialog(
            title = "Eliminar todas las descargas",
            message = "Se borrarán todas las canciones descargadas para escuchar sin conexión. Esta acción no se puede deshacer.",
            onConfirm = {
                viewModel.clearDownloads()
                confirmClearDownloads = false
            },
            onDismiss = { confirmClearDownloads = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: DiscordSettingsViewModel = hiltViewModel(),
) {
    val presenceEnabled by viewModel.presenceEnabled.collectAsStateWithLifecycle()
    val token by viewModel.token.collectAsStateWithLifecycle()
    var showTokenDialog by remember { mutableStateOf(false) }
    var showClearTokenConfirm by remember { mutableStateOf(false) }

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Avanzado", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current
            )
        ) {
            item { PreferenceHeader("DISCORD") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Outlined.Forum,
                        title = "Mostrar lo que estoy escuchando",
                        subtitle = if (token.isNullOrBlank()) {
                            "Carga primero tu token de cuenta"
                        } else {
                            "Se ve como \"Escuchando FrikiMusic\" en tu perfil"
                        },
                        checked = presenceEnabled,
                        enabled = !token.isNullOrBlank(),
                        accentColor = accentColor,
                        onCheckedChange = viewModel::setPresenceEnabled
                    )
                    PreferenceRow(
                        icon = Icons.Outlined.Key,
                        title = "Token de cuenta",
                        subtitle = if (token.isNullOrBlank()) "No configurado" else "Configurado",
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showTokenDialog = true }
                    )
                }
            }
            item {

                Text(
                    "Muestra en tu perfil de Discord la canción que estás escuchando en este momento. " +
                        "Tu token queda guardado cifrado en este dispositivo y solo se usa para esto.\n\n" +
                        "Ojo: usar el token de tu cuenta por fuera del cliente oficial de Discord no está " +
                        "cubierto formalmente por sus Términos de Servicio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            if (!token.isNullOrBlank()) {
                item {
                    DestructiveActionButton(
                        text = "Eliminar token guardado",
                        enabled = true,
                        onClick = { showClearTokenConfirm = true }
                    )
                }
            }

        }
    }

    if (showTokenDialog) {
        DiscordTokenDialog(
            onSave = {
                viewModel.saveToken(it)
                showTokenDialog = false
            },
            onDismiss = { showTokenDialog = false }
        )
    }

    if (showClearTokenConfirm) {
        ConfirmDialog(
            title = "Eliminar token guardado",
            message = "Se desconecta Discord Rich Presence y se borra el token cifrado del dispositivo.",
            onConfirm = {
                viewModel.clearToken()
                showClearTokenConfirm = false
            },
            onDismiss = { showClearTokenConfirm = false }
        )
    }

}

@Composable
private fun DiscordTokenDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Token de cuenta de Discord") },
        text = {
            Column {
                Text(
                    "Este token es el de tu propia cuenta de Discord, y usarlo así (por fuera del cliente oficial) " +
                        "no está cubierto formalmente por sus Términos de Servicio. Usalo bajo tu propio criterio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Token") },
                    singleLine = true,
                    visualTransformation = if (showToken) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        TextButton(onClick = { showToken = !showToken }) {
                            Text(if (showToken) "Ocultar" else "Mostrar")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = { showGuide = true },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text("¿No sabes cómo conseguirlo? Ver guía paso a paso")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }, enabled = value.isNotBlank()) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showGuide) {
        DiscordTokenGuideDialog(onDismiss = { showGuide = false })
    }
}

@Composable
private fun DiscordTokenGuideDialog(onDismiss: () -> Unit) {
    val steps = listOf(
        "Instala \"Kiwi Browser\" desde Play Store (es gratis: un navegador basado en Chromium que trae las herramientas de desarrollador incorporadas, sin necesitar PC).",
        "Abre Kiwi Browser, entra a discord.com/app e inicia sesión con tu cuenta.",
        "Toca el menú (⋮, arriba a la derecha) y elige \"Developer tools\" (Herramientas de desarrollador). Se abre un panel abajo de la pantalla.",
        "Dentro de ese panel, ve a la pestaña \"Network\" (Red) y recarga la página para que vuelvan a salir los pedidos.",
        "Toca cualquier pedido que vaya a discord.com/api (por ejemplo uno llamado \"science\" o \"library\") y abre sus \"Headers\" (encabezados).",
        "Busca \"authorization\" entre los encabezados de la solicitud. Ese valor largo y sin espacios es tu token: cópialo tal cual (sin comillas) y pégalo en el campo \"Token\" de FrikiMusic.",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cómo conseguir tu token") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                steps.forEachIndexed { index, step ->
                    Row(modifier = Modifier.padding(bottom = 10.dp)) {
                        Text(
                            "${index + 1}.",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(step, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "No compartas este token con nadie ni lo pegues en ningún otro sitio: con él, cualquiera puede " +
                        "entrar a tu cuenta de Discord como si fueras tú. Si alguna vez quieres invalidarlo, cambia " +
                        "tu contraseña de Discord desde Ajustes de usuario.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendido")
            }
        }
    )
}

@Composable
private fun SmartCutterCard(enabled: Boolean, onEnabledChange: (Boolean) -> Unit, accentColor: Color) {
    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Cortador inteligente", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "El cortador inteligente administrará dinámicamente las canciones e imágenes en cache, eliminando viejas entradas y guardando espacio en disco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
    }
}

@Composable
private fun CacheInfoRow(icon: ImageVector, title: String, subtitle: String, accentColor: Color) {
    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(icon = icon, accentColor = accentColor)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CacheUsageCard(icon: ImageVector, title: String, usedBytes: Long, maxBytes: Long, accentColor: Color) {
    SettingsGroupCard(
        accentColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconBadge(icon = icon, accentColor = accentColor)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${formatBytes(usedBytes)} / ${formatBytes(maxBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val fraction = if (maxBytes > 0) (usedBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) else 0f
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = fraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.15f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun DestructiveActionButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
        )
    }
}

@Composable
internal fun ConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return if (unitIndex == 0) "${value.toInt()} ${units[unitIndex]}" else "%.1f %s".format(value, units[unitIndex])
}

@Composable
internal fun PreferenceHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp)
    )
}

@Composable
internal fun GlassDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 70.dp, end = 16.dp)
    )
}

@Composable
internal fun PreferenceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIcon(icon, accentColor)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
    if (showDivider) GlassDivider()
}

@Composable
internal fun SwitchPreferenceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIcon(icon, accentColor)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
    if (showDivider) GlassDivider()
}

@Composable
private fun SliderPreferenceRow(
    title: String,
    value: Float,
    valueLabel: String,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(valueLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range, steps = steps, enabled = enabled)
    }
    if (showDivider) GlassDivider()
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    describe: (T) -> String? = { null },
) {
    FrikiPickerDialog(title = title, onDismiss = onDismiss) {
        choices.forEach { (value, label) ->
            PickerOptionCard(
                title = label,
                description = describe(value),
                selected = selected == value,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Composable
private fun PlayerSliderStylePickerDialog(
    selected: PlayerSliderStyle,
    onSelect: (PlayerSliderStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    FrikiPickerDialog(title = "Control deslizante", onDismiss = onDismiss) {
        PlayerSliderStyle.entries.toList().chunked(2).forEach { rowStyles ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowStyles.forEach { style ->
                    Box(modifier = Modifier.weight(1f)) {
                        PlayerSliderStyleOption(
                            style = style,
                            isSelected = style == selected,
                            onClick = { onSelect(style) },
                        )
                    }
                }
                repeat(2 - rowStyles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PlayerSliderStyleOption(
    style: PlayerSliderStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val borderColor = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {

            StyledPlaybackSlider(
                style = style,
                value = 0.45f,
                onValueChange = {},
                activeColor = accentColor,
                inactiveColor = accentColor.copy(alpha = 0.25f),
                isPlaying = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            text = style.label(),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

private val selectablePlayerDesigns = listOf(
    PlayerDesign.CLASICO,
    PlayerDesign.RETRO,
    PlayerDesign.MODERNO,
    PlayerDesign.MINIMALISTA,
    PlayerDesign.CINEMATICO,
    PlayerDesign.COMPACTO,
    PlayerDesign.PORTADA_COMPLETA,
    PlayerDesign.EXPRESIVO,
    PlayerDesign.IPOD,
    PlayerDesign.SPOTIFY,
    PlayerDesign.INDEFINIDO,
    PlayerDesign.ANIME,
)

@Composable
private fun PlayerDesignPickerDialog(
    selected: PlayerDesign,
    onSelect: (PlayerDesign) -> Unit,
    onDismiss: () -> Unit,
) {
    FrikiPickerDialog(title = "Diseño del reproductor", onDismiss = onDismiss) {
        selectablePlayerDesigns.forEach { design ->
            PickerOptionCard(
                title = design.label(),
                selected = design == selected,
                onClick = { onSelect(design) },
            )
        }
    }
}

private fun PlayerDesign.label(): String = when (this) {
    PlayerDesign.CLASICO -> "Clásico"
    PlayerDesign.RETRO -> "Retro"
    PlayerDesign.MODERNO -> "Moderno"
    PlayerDesign.MINIMALISTA -> "Minimalista"
    PlayerDesign.CINEMATICO -> "Cinematográfico"
    PlayerDesign.COMPACTO -> "Pequeño"
    PlayerDesign.PORTADA_COMPLETA -> "Portada completa"
    PlayerDesign.EXPRESIVO -> "Expresivo"
    PlayerDesign.IPOD -> "iPod clásico"
    PlayerDesign.SPOTIFY -> "Spotify"
    PlayerDesign.INDEFINIDO -> "Indefinido"
    PlayerDesign.ANIME -> "Anime"
    else -> "Clásico"
}

@Composable
private fun MiniPlayerStylePickerDialog(
    selected: MiniPlayerStyle,
    onSelect: (MiniPlayerStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    FrikiPickerDialog(title = "Mini reproductor", onDismiss = onDismiss) {
        MiniPlayerStyle.entries.forEach { style ->
            PickerOptionCard(
                title = style.label(),
                description = style.description(),
                selected = style == selected,
                onClick = { onSelect(style) },
            )
        }
    }
}

private fun MiniPlayerStyle.label(): String = when (this) {
    MiniPlayerStyle.LIQUID_GLASS -> "Liquid Glass"
    MiniPlayerStyle.COLOR_SOLIDO -> "Color sólido"
    MiniPlayerStyle.PORTADA_EXPANDIDA -> "Portada expandida"
}

private fun MiniPlayerStyle.description(): String = when (this) {
    MiniPlayerStyle.LIQUID_GLASS -> "Vidrio esmerilado con reflejos, igual que el resto de la app"
    MiniPlayerStyle.COLOR_SOLIDO -> "Fondo plano con el color de la portada actual"
    MiniPlayerStyle.PORTADA_EXPANDIDA -> "La portada de la canción ocupa todo el mini reproductor"
}

private fun PlayerSliderStyle.label(): String = when (this) {
    PlayerSliderStyle.STANDARD -> "Standard"
    PlayerSliderStyle.WAVY -> "Wavy"
    PlayerSliderStyle.THICK -> "Thick"
    PlayerSliderStyle.CIRCULAR -> "Circular"
    PlayerSliderStyle.SIMPLE -> "Simple"
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "Según el sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
}

private fun AppFont.label(): String = when (this) {
    AppFont.SYSTEM -> "Sistema"
    AppFont.CUTIEHEART -> "Cutieheart"
    AppFont.SOMETIMES -> "Sometimes"
}

private fun LyricsMotion.label(): String = when (this) {
    LyricsMotion.SOFT -> "Suave y dinámica"
    LyricsMotion.GLOW -> "Resplandor"
    LyricsMotion.MINIMAL -> "Minimalista"
}

private fun AudioQuality.label(): String = when (this) {
    AudioQuality.LOW -> "Baja"
    AudioQuality.MEDIUM -> "Media"
    AudioQuality.HIGH -> "Alta"
    AudioQuality.MAXIMUM -> "Máxima"
    AudioQuality.AUTOMATIC -> "Automática"
}

private fun PlayerEngine.label(): String = when (this) {
    PlayerEngine.STANDARD -> "Estándar"
    PlayerEngine.HIGH_QUALITY -> "Motor propio"
}

private fun StreamEngine.label(): String = when (this) {
    StreamEngine.NEWPIPE -> "NewPipe"
    StreamEngine.INNERTUBE -> "InnerTube"
}

private fun AodStyle.label(): String = when (this) {
    AodStyle.CLASSIC -> "Clásico"
    AodStyle.BACKGROUND -> "Fondo con blur"
    AodStyle.MINIMAL -> "Mínimo"
    AodStyle.LARGE -> "Artwork grande"
    AodStyle.SPOTLIGHT -> "Destacado"
}

private fun AodAutoActivation.label(): String = when (this) {
    AodAutoActivation.NEVER -> "Nunca"
    AodAutoActivation.SECONDS_15 -> "15 segundos"
    AodAutoActivation.SECONDS_30 -> "30 segundos"
    AodAutoActivation.MINUTE_1 -> "1 minuto"
    AodAutoActivation.MINUTES_2 -> "2 minutos"
}

private fun WidgetBackgroundMode.label(): String = when (this) {
    WidgetBackgroundMode.BLUR -> "Difuminado (blur)"
    WidgetBackgroundMode.DOMINANT_COLOR -> "Color dominante de la portada"
    WidgetBackgroundMode.SOLID_COLOR -> "Color sólido"
}

private fun WidgetContentMode.label(): String = when (this) {
    WidgetContentMode.TITLE_ARTIST -> "Título y artista"
    WidgetContentMode.LYRICS -> "Letra actual"
}
