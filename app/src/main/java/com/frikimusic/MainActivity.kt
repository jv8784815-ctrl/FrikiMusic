package com.frikimusic

import com.frikimusic.ui.performance.resolvePerformanceRefreshRate
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.frikimusic.ui.components.BottomTab
import com.frikimusic.ui.components.GlassNavBar
import com.frikimusic.ui.components.LocalAppBackdrop
import com.frikimusic.ui.components.isGlassSupported
import com.frikimusic.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.frikimusic.ui.icons.FrikiMusicIcons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.feedback.AppSnackbarHost
import com.frikimusic.ui.adaptive.AppNavigationRail
import com.frikimusic.ui.adaptive.LocalWidthClass
import com.frikimusic.ui.adaptive.WidthClass
import com.frikimusic.ui.adaptive.rememberWidthClass
import androidx.compose.ui.platform.LocalLayoutDirection
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.Album
import com.frikimusic.ui.components.DonationSheet
import com.frikimusic.ui.components.LiquidGlassNavBar
import com.frikimusic.ui.components.MiniPlayer
import com.frikimusic.ui.components.PeriodStatsShareDialog
import com.frikimusic.ui.components.UpdateSheet
import com.frikimusic.ui.screens.*
import com.frikimusic.ui.theme.FrikimusicTheme
import com.frikimusic.ui.theme.LocalAppearanceSettings
import com.frikimusic.ui.theme.ThemeMode
import com.frikimusic.ui.theme.rememberAppearanceSettings
import com.frikimusic.ui.theme.rememberArtworkAccentColor
import com.frikimusic.ui.theme.tintedWithArtwork
import com.frikimusic.ui.viewmodel.DonationViewModel
import com.frikimusic.ui.viewmodel.OptionStats
import com.frikimusic.ui.viewmodel.SearchViewModel
import com.frikimusic.ui.viewmodel.UpdateViewModel
import com.frikimusic.ui.viewmodel.WrappedViewModel
import kotlinx.coroutines.flow.first
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.compose.collectAsStateWithLifecycle

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : Screen("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    data object Search : Screen("search", "Search", Icons.Filled.Search, Icons.Outlined.Search)
    data object Library : Screen("library", "Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic)
    data object More : Screen("more", "More", Icons.Filled.MoreVert, Icons.Outlined.MoreVert)
    data object Social : Screen("social", "Social", Icons.Filled.Groups, Icons.Filled.Groups)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private fun hideStatusBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideStatusBar()
        }
    }

    private fun applyPerformanceMode(enabled: Boolean, refreshRate: Int, composeView: android.view.View) {
        val supportedRefreshRate = composeView.display.resolvePerformanceRefreshRate(refreshRate)
        window.attributes = window.attributes.apply {
            preferredRefreshRate = if (enabled) supportedRefreshRate.toFloat() else 0f
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.setFrameRatePowerSavingsBalanced(!enabled)
            composeView.requestedFrameRate = if (enabled) {
                supportedRefreshRate.toFloat()
            } else {
                android.view.View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
            }
        }
    }

     
     
    private var firstFrameReady = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.frikimusic.data.share.ShareLinkInbox.offer(intent)
    }

    override fun onStop() {
        super.onStop()
        com.frikimusic.util.CrashReporter.markSocialOpen(this, false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { !firstFrameReady }
        splash.setOnExitAnimationListener { provider ->
             
             
            provider.view.animate()
                .alpha(0f)
                .scaleX(1.06f)
                .scaleY(1.06f)
                .setDuration(220L)
                .withEndAction { provider.remove() }
                .start()
        }
        super.onCreate(savedInstanceState)
        val freshLaunch = savedInstanceState == null
        // Enlace de playlist compartida que abrió la app (solo en un arranque nuevo, no al rotar).
        if (savedInstanceState == null) com.frikimusic.data.share.ShareLinkInbox.offer(intent)
        hideStatusBar()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 40)
        }
        enableEdgeToEdge()
        com.frikimusic.ui.Haptics.attach(window.decorView)
        setContent {
            val appearance = rememberAppearanceSettings()
            val systemIsDark = androidx.compose.foundation.isSystemInDarkTheme()
            val useDarkTheme = when (appearance.themeMode) {
                ThemeMode.SYSTEM -> systemIsDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CompositionLocalProvider(
                LocalAppearanceSettings provides appearance,
                LocalWidthClass provides rememberWidthClass(),
            ) {
                val composeView = androidx.compose.ui.platform.LocalView.current
                LaunchedEffect(appearance.highPerformanceMode, appearance.performanceRefreshRate, composeView) {
                    applyPerformanceMode(appearance.highPerformanceMode, appearance.performanceRefreshRate, composeView)
                }
                val fontFamily = when (appearance.appFont) {
                    com.frikimusic.ui.theme.AppFont.SYSTEM -> androidx.compose.ui.text.font.FontFamily.Default
                    com.frikimusic.ui.theme.AppFont.CUTIEHEART -> com.frikimusic.ui.theme.CutieheartFontFamily
                    com.frikimusic.ui.theme.AppFont.SOMETIMES -> com.frikimusic.ui.theme.SometimesFontFamily
                }
                FrikimusicTheme(
                    darkTheme = useDarkTheme,
                    dynamicColor = appearance.dynamicColor,
                    pureBlack = appearance.pureBlack,
                    fontFamily = fontFamily,
                ) {
                    SideEffect { firstFrameReady = true }
                    com.frikimusic.ui.components.CrashReportHost()
                    val appEntryViewModel: com.frikimusic.ui.viewmodel.AppEntryViewModel = hiltViewModel()
                    val onboardingCompleted by appEntryViewModel.onboardingCompleted.collectAsStateWithLifecycle()
                    val tutorialCompleted by appEntryViewModel.tutorialCompleted.collectAsStateWithLifecycle()
                    if (onboardingCompleted) {
                        MainScreen()
                        com.frikimusic.ui.components.DownloadFormatDialogHost()
                        com.frikimusic.ui.components.ImportSharedPlaylistHost()
                        if (!tutorialCompleted) {
                            com.frikimusic.ui.components.AppTutorialSheet(
                                onFinish = appEntryViewModel::completeTutorial,
                            )
                        }
                    } else {
                        OnboardingScreen(
                            onFinished = {},
                            onSpotifyLogin = {
                                startActivity(Intent(this@MainActivity, com.frikimusic.ui.auth.SpotifyAuthActivity::class.java))
                            },
                        )
                    }
                    // Animación de inicio (estrellas que forman el logo). Sale en cada arranque de la pantalla
                    // (savedInstanceState == null): al abrir la app tras cerrarla, aunque el proceso siga vivo
                    // por la música. No sale al rotar ni al volver desde recientes con la app ya abierta.
                    // Se decide con el ajuste que había al abrir, así que activarlo en Apariencia
                    // no la dispara encima de Ajustes.
                    var showStartupIntro by remember {
                        mutableStateOf(freshLaunch && appearance.startupAnimationEnabled)
                    }
                    if (showStartupIntro) {
                        com.frikimusic.ui.components.StarLogoIntro(onFinished = { showStartupIntro = false })
                    }
                }
            }
        }
    }
}

/**
 * Envuelve la app con un tema cuyos negros toman el color dominante de la carátula que suena
 * (solo en tema oscuro y si "Color de la portada" está activo).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen() {
    val appearance = LocalAppearanceSettings.current
    val tintViewModel: SearchViewModel = hiltViewModel()
    val song by tintViewModel.currentSong.collectAsStateWithLifecycle()
    val baseScheme = MaterialTheme.colorScheme
    val fallback = baseScheme.primary
    val rawAccent by rememberArtworkAccentColor(song?.thumbnailUrl, fallback)
    val isDark = baseScheme.background.luminance() < 0.5f
    val tintActive = appearance.useArtworkColors && song != null && isDark
    val animatedAccent by androidx.compose.animation.animateColorAsState(
        targetValue = if (tintActive) rawAccent else fallback,
        animationSpec = tween(650),
        label = "appBackgroundTint",
    )
    val scheme = remember(baseScheme, animatedAccent, tintActive) {
        if (tintActive) baseScheme.tintedWithArtwork(animatedAccent) else baseScheme
    }
    androidx.compose.material3.MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = androidx.compose.material3.MotionScheme.expressive(),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.frikimusic.ui.theme.LocalArtworkTintActive provides tintActive,
        ) {
            MainScreenContent()
        }
    }
}

@Composable
private fun MainScreenContent() {
    val context = LocalContext.current
    var selectedScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    var showSettings by remember { mutableStateOf(false) }
    var showStatistics by remember { mutableStateOf(false) }
    var showRoomMode by remember { mutableStateOf(false) }

    var playerSong by remember { mutableStateOf<Song?>(null) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var selectedLocalPlaylistId by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<Album?>(null) }
    var artistNameBackStack by remember { mutableStateOf<List<String>>(emptyList()) }
    val currentArtist = artistNameBackStack.lastOrNull()

    val searchViewModel: SearchViewModel = hiltViewModel()
    val currentSong by searchViewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by searchViewModel.isPlaying.collectAsStateWithLifecycle()
    val batteryPromptContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(isPlaying) {
        if (isPlaying) com.frikimusic.player.requestBatteryExemptionOnce(batteryPromptContext)
    }
    val isLoadingPlayback by searchViewModel.isLoadingPlayback.collectAsStateWithLifecycle()

    val appearanceSettings = LocalAppearanceSettings.current
    val fallbackAccentColor = MaterialTheme.colorScheme.primary
    val rawAccentColor by rememberArtworkAccentColor(currentSong?.thumbnailUrl, fallbackAccentColor)
    val animatedAccentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (appearanceSettings.useArtworkColors && currentSong != null) rawAccentColor else fallbackAccentColor,
        animationSpec = tween(650),
        label = "appAccentColor",
    )
     
     
    val themeBackground = MaterialTheme.colorScheme.background
    val appBackgroundBrush = remember(themeBackground) { SolidColor(themeBackground) }
    val glassBackdrop = rememberKyantLayerBackdrop()
    val appBackdrop = rememberKyantLayerBackdrop()
    val navBarScroll = rememberFloatingTabBarScrollConnection()
     
    val wideLayout = LocalWidthClass.current != WidthClass.Compact
    val useGlassNav = appearanceSettings.liquidGlassEnabled && isGlassSupported() && !wideLayout

    val onSongClick: (Song) -> Unit = { song -> playerSong = song }
    val onArtistClick: (String) -> Unit = { name ->
        artistNameBackStack = artistNameBackStack + name
    }

    val updateViewModel: UpdateViewModel = hiltViewModel()
    val updateInfo by updateViewModel.updateInfo.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { updateViewModel.checkForUpdateOnce() }

    updateInfo?.let { info ->
        val context = LocalContext.current

        val updateAccentColor by rememberArtworkAccentColor(
            updateViewModel.lastPlayedThumbnailUrl,
            fallbackAccentColor,
        )
        UpdateSheet(
            updateInfo = info,
            accentColor = updateAccentColor,
            onDownload = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                }
                updateViewModel.dismiss()
            },
            onDismiss = updateViewModel::dismiss,
        )
    }

    val donationViewModel: DonationViewModel = hiltViewModel()
    val showDonationPrompt by donationViewModel.showDonationPrompt.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1200)
        if (updateViewModel.updateInfo.value == null) {
            donationViewModel.maybeShowOnce()
        }
    }

    if (showDonationPrompt) {
        val context = LocalContext.current
        DonationSheet(
            onDonate = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/josexo67"))
                    )
                }
                donationViewModel.dismiss()
            },
            onDismiss = donationViewModel::dismiss,
        )
    }

     
     
     
    val wrappedViewModel: WrappedViewModel = hiltViewModel()
    val wrappedState by wrappedViewModel.wrapped.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1800)
        kotlinx.coroutines.flow.combine(
            updateViewModel.updateInfo,
            donationViewModel.showDonationPrompt,
        ) { update, donation -> update == null && !donation }
            .first { it }
        kotlinx.coroutines.delay(600)
        wrappedViewModel.checkAutoTrigger()
    }

    val yearState by wrappedViewModel.year.collectAsStateWithLifecycle()
    yearState?.let { year ->
        com.frikimusic.ui.screens.YearWrappedScreen(year, wrappedViewModel.preview, wrappedViewModel::dismissYear)
    }
    wrappedState?.let { wrapped ->
        com.frikimusic.ui.screens.WrappedScreen(
            data = wrapped,
            preview = wrappedViewModel.preview,
            countries = wrappedViewModel.countries.collectAsStateWithLifecycle().value,
            onDismiss = wrappedViewModel::dismiss,
        )
    }

    val canNavigateBack = showSettings ||
        showStatistics ||
        showRoomMode ||
        playerSong != null ||
        selectedAlbum != null ||
        currentArtist != null ||
        selectedPlaylist != null ||
        selectedLocalPlaylistId != null ||
        selectedScreen != Screen.Home

    BackHandler(enabled = canNavigateBack) {
        when {
            showSettings -> showSettings = false
            showStatistics -> showStatistics = false
            showRoomMode -> showRoomMode = false
            playerSong != null -> playerSong = null
            selectedAlbum != null -> selectedAlbum = null
            currentArtist != null -> artistNameBackStack = artistNameBackStack.dropLast(1)
            selectedPlaylist != null -> selectedPlaylist = null
            selectedLocalPlaylistId != null -> selectedLocalPlaylistId = null
            selectedScreen != Screen.Home -> selectedScreen = Screen.Home
        }
    }

     
     
    val navKey: TopLevelRoute = when {
        showSettings -> TopLevelRoute.Settings
        showStatistics -> TopLevelRoute.Statistics
        showRoomMode -> TopLevelRoute.RoomMode
        selectedAlbum != null -> TopLevelRoute.AlbumRoute(selectedAlbum!!)
        currentArtist != null -> TopLevelRoute.ArtistRoute(currentArtist)
        selectedPlaylist != null -> TopLevelRoute.PlaylistRoute(selectedPlaylist!!)
        selectedLocalPlaylistId != null -> TopLevelRoute.LocalPlaylistRoute(selectedLocalPlaylistId!!)
        else -> TopLevelRoute.Main
    }

    val screenContent: @Composable (Screen) -> Unit = { screen ->
                    when (screen) {
                        Screen.Home -> HomeScreen(
                            onSongClick = onSongClick,
                            onArtistClick = onArtistClick,
                            onAlbumClick = { selectedAlbum = it },
                            onPlaylistClick = { selectedPlaylist = it },
                            onLocalPlaylistClick = { selectedLocalPlaylistId = it.id },
                            onSettingsClick = { showSettings = true },
                            onStatisticsClick = { showStatistics = true },
                            onRoomModeClick = { showRoomMode = true },
                        )
                        Screen.Search -> SearchScreen(
                            onSongClick = onSongClick,
                            onArtistClick = onArtistClick,
                            onAlbumClick = { selectedAlbum = it },
                        )
                        Screen.Library -> LibraryScreen(
                            accentColor = animatedAccentColor,
                            onPlaylistClick = { selectedPlaylist = it },
                            onLocalPlaylistClick = { selectedLocalPlaylistId = it },
                            onSpotifyLogin = {
                                context.startActivity(Intent(context, com.frikimusic.ui.auth.SpotifyAuthActivity::class.java))
                            },
                        )
                        Screen.Social -> FrikiSocialScreen(accentColor = animatedAccentColor)
                        Screen.More -> SettingsScreen(
                            onBack = { selectedScreen = Screen.Home },
                            accentColor = animatedAccentColor,
                            onSpotifyLogin = {
                                context.startActivity(Intent(context, com.frikimusic.ui.auth.SpotifyAuthActivity::class.java))
                            },
                        )
                    }
    }

     
    val miniPlayerHost: @Composable () -> Unit = {
        val host: @Composable () -> Unit = {
            MiniPlayerHost(
                viewModel = searchViewModel,
                onExpand = { playerSong = it },
                onArtistClick = onArtistClick,
                backdrop = glassBackdrop,
            )
        }
        if (wideLayout) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                Box(modifier = Modifier.widthIn(max = 640.dp)) { host() }
            }
        } else {
            host()
        }
    }

     
     
    var mainBottomInset by remember { mutableStateOf(0.dp) }

    var lastPlayerSong by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(playerSong) { playerSong?.let { lastPlayerSong = it } }

    Box(modifier = Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = navKey,
        modifier = Modifier
            .fillMaxSize()
            .background(appBackgroundBrush),
        transitionSpec = {
            val forward = targetState.level >= initialState.level
            val enter = if (forward) {
                slideInHorizontally(animationSpec = tween(320)) { it / 4 } + fadeIn(animationSpec = tween(260))
            } else {
                slideInHorizontally(animationSpec = tween(320)) { -it / 4 } + fadeIn(animationSpec = tween(260))
            }
            val exit = if (forward) {
                slideOutHorizontally(animationSpec = tween(320)) { -it / 6 } + fadeOut(animationSpec = tween(200))
            } else {
                slideOutHorizontally(animationSpec = tween(320)) { it / 6 } + fadeOut(animationSpec = tween(200))
            }
            enter.togetherWith(exit)
        },
        label = "topLevelNav"
    ) { route ->
        when (route) {
            is TopLevelRoute.Settings -> SettingsScreen(
                onBack = { showSettings = false },
                accentColor = animatedAccentColor,
                onSpotifyLogin = {
                    context.startActivity(Intent(context, com.frikimusic.ui.auth.SpotifyAuthActivity::class.java))
                },
            )

            is TopLevelRoute.Statistics -> StatisticsScreen(
                onBack = { showStatistics = false },
                accentColor = animatedAccentColor,
                onArtistClick = { name ->
                    showStatistics = false
                    artistNameBackStack = artistNameBackStack + name
                },
                onSongClick = onSongClick,
            )

            is TopLevelRoute.RoomMode -> com.frikimusic.ui.screens.RoomScreen(
                onBack = { showRoomMode = false },
                accentColor = animatedAccentColor,
            )

            is TopLevelRoute.AlbumRoute -> AlbumScreen(
                album = route.album,
                onBack = { selectedAlbum = null },
                onSongClick = onSongClick,
            )

            is TopLevelRoute.ArtistRoute -> ArtistScreen(
                artistName = route.name,
                onBack = { artistNameBackStack = artistNameBackStack.dropLast(1) },
                onSongClick = onSongClick,
                onAlbumClick = { selectedAlbum = it },
                onArtistClick = onArtistClick,
            )

            is TopLevelRoute.PlaylistRoute -> PlaylistDetailScreen(
                playlistId = route.playlist.id,
                title = route.playlist.title,
                thumbnailUrl = route.playlist.thumbnailUrl,
                source = route.playlist.source,
                onBack = { selectedPlaylist = null }
            )

            is TopLevelRoute.LocalPlaylistRoute -> LocalPlaylistScreen(
                playlistId = route.playlistId,
                onBack = { selectedLocalPlaylistId = null },
                onSongClick = onSongClick,
                accentColor = animatedAccentColor,
            )

            TopLevelRoute.Main -> if (useGlassNav) {
                val displayOrder = listOf(Screen.Home, Screen.Library, Screen.Social, Screen.More, Screen.Search)
                val glassTabs = remember {
                    listOf(
                        BottomTab(Screen.Home.title, FrikiMusicIcons.Play),
                        BottomTab(Screen.Library.title, FrikiMusicIcons.Library),
                        BottomTab(Screen.Social.title, Icons.Default.Groups),
                        BottomTab(Screen.More.title, Icons.Rounded.MoreHoriz),
                        BottomTab(Screen.Search.title, FrikiMusicIcons.Search),
                    )
                }
                val density = LocalDensity.current
                var barHeightPx by remember(currentSong != null) { mutableIntStateOf(0) }
                val barInset = with(density) { barHeightPx.toDp() }
                SideEffect { mainBottomInset = barInset }
                CompositionLocalProvider(
                    LocalBottomBarInset provides barInset,
                    LocalAppBackdrop provides appBackdrop,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(appBackgroundBrush)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .kyantLayerBackdrop(appBackdrop)
                                .nestedScroll(navBarScroll)
                        ) {
                            AnimatedContent(
                                targetState = selectedScreen,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(200)) togetherWith
                                            fadeOut(animationSpec = tween(200))
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                                label = "bottomTabsGlass"
                            ) { screen ->
                                screenContent(screen)
                            }
                        }
                        GlassNavBar(
                            tabs = glassTabs,
                            selectedIndex = displayOrder.indexOf(selectedScreen),
                            onTabSelected = { index -> selectedScreen = displayOrder[index] },
                            scrollConnection = navBarScroll,
                            song = currentSong,
                            isPlaying = isPlaying,
                            isLoading = isLoadingPlayback,
                            onPlayPause = searchViewModel::togglePlayPause,
                            onNext = { searchViewModel.playNext() },
                            onPrevious = { searchViewModel.playPrevious() },
                            onExpand = { currentSong?.let { playerSong = it } },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onSizeChanged { if (it.height > barHeightPx) barHeightPx = it.height },
                        )
                    }
                }
            } else Scaffold(
                modifier = Modifier.background(appBackgroundBrush),
                containerColor = Color.Transparent,
                // Sin insets propios: el padding superior lo aplicamos abajo igual que en el camino
                // con Liquid Glass, para que no quede una franja de otro color arriba de Home.
                contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
                bottomBar = {
                    // Keep the custom bottom navigation above Android's system buttons.
                    Column(modifier = Modifier.navigationBarsPadding()) {

                        miniPlayerHost()

                        if (!wideLayout) LiquidGlassNavBar(
                            items = listOf(
                                com.frikimusic.ui.components.LiquidGlassNavEntry(Screen.Home.title, Screen.Home.selectedIcon, Screen.Home.unselectedIcon),
                                com.frikimusic.ui.components.LiquidGlassNavEntry(Screen.Search.title, Screen.Search.selectedIcon, Screen.Search.unselectedIcon),
                                com.frikimusic.ui.components.LiquidGlassNavEntry(Screen.Library.title, Screen.Library.selectedIcon, Screen.Library.unselectedIcon),
                                com.frikimusic.ui.components.LiquidGlassNavEntry(Screen.Social.title, Screen.Social.selectedIcon, Screen.Social.unselectedIcon),
                                com.frikimusic.ui.components.LiquidGlassNavEntry(Screen.More.title, Screen.More.selectedIcon, Screen.More.unselectedIcon),
                            ),
                            selectedIndex = listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Social, Screen.More).indexOf(selectedScreen),
                            accentColor = animatedAccentColor,
                            onItemSelected = { index ->
                                selectedScreen = listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Social, Screen.More)[index]
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            ) { padding ->
                val layoutDirection = LocalLayoutDirection.current
                SideEffect { mainBottomInset = padding.calculateBottomPadding() }
                CompositionLocalProvider(LocalBottomBarInset provides padding.calculateBottomPadding()) {
                Row(modifier = Modifier.fillMaxSize().background(appBackgroundBrush)) {
                if (wideLayout) {
                    val railScreens = listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Social, Screen.More)
                    AppNavigationRail(
                        screens = railScreens,
                        selected = selectedScreen,
                        accentColor = animatedAccentColor,
                        onSelect = { selectedScreen = it },
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Start))
                            .padding(bottom = padding.calculateBottomPadding()),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .kyantLayerBackdrop(glassBackdrop)
                        .background(appBackgroundBrush)
                ) {
                AnimatedContent(
                    targetState = selectedScreen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(200))
                    },
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.systemBars.only(
                            if (wideLayout) WindowInsetsSides.Top + WindowInsetsSides.End
                            else WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    ),
                    label = "bottomTabs"
                ) { screen ->
                    screenContent(screen)
                }
                }
                }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = playerSong != null,
        enter = slideInVertically(animationSpec = tween(320)) { it } + fadeIn(animationSpec = tween(220)),
        exit = slideOutVertically(animationSpec = tween(240)) { it / 3 } + fadeOut(animationSpec = tween(200)),
        modifier = Modifier.fillMaxSize(),
    ) {
        val overlaySong = playerSong ?: lastPlayerSong
        if (overlaySong != null) {
            PlayerScreen(
                song = overlaySong,
                collapseTargetBottomInset = mainBottomInset,
                onBack = { playerSong = null },
                onArtistClick = { name ->
                    playerSong = null
                    artistNameBackStack = artistNameBackStack + name
                }
            )
        }
    }

     
     
     
    val isMainRoute = navKey is TopLevelRoute.Main && playerSong == null
    AppSnackbarHost(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .then(if (isMainRoute) Modifier else Modifier.navigationBarsPadding())
            .padding(bottom = if (isMainRoute) mainBottomInset + 8.dp else 8.dp)
    )
    // Ambientación navideña de toda la app (no recibe toques).
    com.frikimusic.ui.components.ChristmasDecor()
    }
}

 




@Composable
private fun MiniPlayerHost(
    viewModel: SearchViewModel,
    onExpand: (Song) -> Unit,
    onArtistClick: (String) -> Unit,
    backdrop: com.kyant.backdrop.Backdrop,
) {
    val song by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingPlayback.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val progressMillis by viewModel.progress.collectAsStateWithLifecycle()
    val durationMillis by viewModel.duration.collectAsStateWithLifecycle()
    val progress = when {
        durationMillis > 0 -> (progressMillis.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
        // Directo: no hay duración, así que el aro va completo y ondulando mientras suena.
        song?.isLive == true -> 1f
        else -> 0f
    }

    song?.let { currentSong ->
        MiniPlayer(
            song = currentSong,
            isPlaying = isPlaying,
            isLiked = currentSong.id in likedSongs,
            isLoading = isLoading,
            progress = progress,
            onPlayPause = viewModel::togglePlayPause,
            onClick = { onExpand(currentSong) },
            onToggleLike = { viewModel.toggleLike(currentSong) },
            onArtistClick = { onArtistClick(currentSong.artist) },
            onSkipNext = viewModel::playNext,
            onSkipPrevious = viewModel::playPrevious,
            onDismiss = viewModel::stopPlayback,
            backdrop = backdrop,
        )
    }
}

private sealed class TopLevelRoute(val level: Int) {
    data object Main : TopLevelRoute(0)
    data object Settings : TopLevelRoute(1)
    data object Statistics : TopLevelRoute(1)
    data object RoomMode : TopLevelRoute(1)
    data class AlbumRoute(val album: Album) : TopLevelRoute(1)
    data class ArtistRoute(val name: String) : TopLevelRoute(1)
    data class PlaylistRoute(val playlist: Playlist) : TopLevelRoute(1)
    data class LocalPlaylistRoute(val playlistId: String) : TopLevelRoute(1)
}
