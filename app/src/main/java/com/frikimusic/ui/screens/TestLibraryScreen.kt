/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.components.TestDisplay
import com.frikimusic.ui.components.TestEdge
import com.frikimusic.ui.components.TestHairline
import com.frikimusic.ui.components.TestKey
import com.frikimusic.ui.components.TestSectionHeading
import com.frikimusic.ui.components.TestSerifItalic
import com.frikimusic.ui.components.TestType
import com.frikimusic.ui.components.testInk
import com.frikimusic.ui.components.testReveal
import com.frikimusic.ui.components.testRoman
import com.frikimusic.ui.components.testTap
import com.frikimusic.ui.viewmodel.DeviceLibraryViewModel

private fun testHasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

@Composable
internal fun TestLibrarySubBar(
    title: String,
    onBack: () -> Unit,
    onSettings: (() -> Unit)?,
) {
    val ink = testInk()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TestKey(onClick = onBack, size = 38.dp, description = "Volver") {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
        }
        Text(
            text = title,
            style = TextStyle(
                fontFamily = TestDisplay,
                fontWeight = FontWeight.W500,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.01).em,
            ),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        if (onSettings != null) {
            TestKey(onClick = onSettings, size = 38.dp, description = "Ajustes de audios locales") {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            }
        } else {
            Spacer(Modifier.size(38.dp))
        }
    }
}

@Composable
internal fun TestLibraryHome(
    padding: PaddingValues,
    accentColor: Color,
    signedIn: Boolean,
    spotifySignedIn: Boolean,
    localLikeCount: Int,
    youtubeLikeCount: Int,
    spotifyLikeCount: Int,
    playlistCount: Int,
    spotifyPlaylistCount: Int,
    localPlaylistCount: Int,
    offlineSongCount: Int,
    offlineAlbumCount: Int,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSpotifyLogin: () -> Unit,
    onSpotifySignOut: () -> Unit,
    onLikedClick: () -> Unit,
    onPlaylistsClick: () -> Unit,
    onOfflineClick: () -> Unit,
    onCacheClick: () -> Unit,
    onDeviceClick: () -> Unit,
    onDeviceSettingsClick: () -> Unit,
    deviceLibraryViewModel: DeviceLibraryViewModel,
) {
    val ink = testInk()
    val accent = lerp(ink, accentColor, 0.65f)
    val context = LocalContext.current
    val hasScanned by deviceLibraryViewModel.hasScanned.collectAsStateWithLifecycle()
    val visibleDeviceTracks by deviceLibraryViewModel.visibleTracks.collectAsStateWithLifecycle()
    val totalDeviceTracks by deviceLibraryViewModel.totalCount.collectAsStateWithLifecycle()
    val omitWhatsapp by deviceLibraryViewModel.omitWhatsappAudio.collectAsStateWithLifecycle()
    val folderConfigured by deviceLibraryViewModel.isConfigured.collectAsStateWithLifecycle()

    LaunchedEffect(folderConfigured) {
        if (folderConfigured && testHasAudioPermission(context) && !hasScanned) deviceLibraryViewModel.scan()
    }

    val hasPermission = testHasAudioPermission(context)
    val deviceSubtitle = when {
        !folderConfigured -> "Elige la carpeta de tu música"
        !hasPermission -> "Da acceso a tu música guardada"
        !hasScanned -> "Buscando audios del dispositivo…"
        totalDeviceTracks == 0 -> "No se encontraron archivos de audio"
        omitWhatsapp && totalDeviceTracks != visibleDeviceTracks.size ->
            "${totalDeviceTracks - visibleDeviceTracks.size} notas de WhatsApp omitidas"
        else -> "Mp3 y otros audios guardados"
    }
    val likedTotal = localLikeCount + (if (signedIn) youtubeLikeCount else 0) + (if (spotifySignedIn) spotifyLikeCount else 0)
    val playlistTotal = localPlaylistCount + (if (signedIn) playlistCount else 0) + (if (spotifySignedIn) spotifyPlaylistCount else 0)
    val accounts = listOfNotNull(
        if (signedIn) "YouTube Music" else null,
        if (spotifySignedIn) "Spotify" else null,
    ).joinToString(" · ")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 1.1f,
                    ),
                )
            },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp + LocalBottomBarInset.current),
        ) {
            item(key = "t_l_header") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = TestEdge)
                        .padding(top = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "FRIKIMUSIC",
                            style = TestType.labelLarge.copy(letterSpacing = 0.34.em),
                            color = ink.copy(alpha = 0.85f),
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(text = "Biblioteca,", style = TestType.masthead.copy(fontSize = 54.sp, lineHeight = 54.sp), color = ink)
                    Text(
                        text = "todo lo tuyo.",
                        style = TextStyle(
                            fontFamily = TestSerifItalic,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.W400,
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                        ),
                        color = lerp(ink, accent, 0.5f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (accounts.isBlank()) "SIN CUENTAS CONECTADAS" else "CONECTADO · ${accounts.uppercase()}",
                        style = TestType.label,
                        color = ink.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            item(key = "t_l_figures") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = TestEdge)
                        .padding(top = 30.dp)
                        .testReveal(),
                ) {
                    TestHairline()
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        TestLibraryFigure(likedTotal.toString(), "ME GUSTA", Modifier.weight(1f))
                        TestLibraryRule()
                        TestLibraryFigure(playlistTotal.toString(), "PLAYLISTS", Modifier.weight(1f))
                        TestLibraryRule()
                        TestLibraryFigure(offlineSongCount.toString(), "OFFLINE", Modifier.weight(1f))
                    }
                    TestHairline()
                }
            }

            item(key = "t_l_index_head") {
                TestSectionHeading(
                    number = 1,
                    title = "Colecciones",
                    accent = accent,
                    kicker = "Índice",
                    modifier = Modifier.padding(top = 46.dp, bottom = 4.dp),
                )
            }
            item(key = "t_l_liked") {
                TestIndexRow(
                    number = 1,
                    title = "Me gusta",
                    subtitle = listOfNotNull(
                        "$localLikeCount FrikiMusic",
                        if (signedIn) "$youtubeLikeCount YouTube" else null,
                        if (spotifySignedIn) "$spotifyLikeCount Spotify" else null,
                    ).joinToString(" · "),
                    count = likedTotal.toString(),
                    onClick = onLikedClick,
                )
            }
            item(key = "t_l_playlists") {
                TestIndexRow(
                    number = 2,
                    title = "Playlists",
                    subtitle = listOfNotNull(
                        "$localPlaylistCount FrikiMusic",
                        if (signedIn) "$playlistCount YouTube" else null,
                        if (spotifySignedIn) "$spotifyPlaylistCount Spotify" else null,
                    ).joinToString(" · "),
                    count = playlistTotal.toString(),
                    onClick = onPlaylistsClick,
                )
            }
            item(key = "t_l_offline") {
                TestIndexRow(
                    number = 3,
                    title = "Offline",
                    subtitle = if (offlineSongCount == 0) "Aún no hay descargas" else "$offlineSongCount canciones · $offlineAlbumCount álbumes",
                    count = offlineSongCount.toString(),
                    onClick = onOfflineClick,
                )
            }
            item(key = "t_l_cache") {
                TestIndexRow(
                    number = 4,
                    title = "Caché",
                    subtitle = "Lo que escuchaste hace poco",
                    count = null,
                    onClick = onCacheClick,
                )
            }
            item(key = "t_l_device") {
                TestIndexRow(
                    number = 5,
                    title = "En tu dispositivo",
                    subtitle = deviceSubtitle,
                    count = if (hasScanned && totalDeviceTracks > 0) visibleDeviceTracks.size.toString() else null,
                    onClick = onDeviceClick,
                    trailing = {
                        TestKey(onClick = onDeviceSettingsClick, size = 34.dp, description = "Ajustes de audios locales") {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = ink.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                        }
                    },
                )
            }

            item(key = "t_l_accounts_head") {
                TestSectionHeading(
                    number = 2,
                    title = "Cuentas",
                    accent = accent,
                    kicker = "Conexiones",
                    modifier = Modifier.padding(top = 50.dp, bottom = 4.dp),
                )
            }
            item(key = "t_l_youtube") {
                TestAccountRow(
                    name = "YouTube Music",
                    connected = signedIn,
                    accent = accent,
                    onConnect = onSignIn,
                    onDisconnect = onSignOut,
                )
            }
            item(key = "t_l_spotify") {
                TestAccountRow(
                    name = "Spotify",
                    connected = spotifySignedIn,
                    accent = accent,
                    onConnect = onSpotifyLogin,
                    onDisconnect = onSpotifySignOut,
                )
            }

            item(key = "t_l_end") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 52.dp)
                        .testReveal(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.width(28.dp).height(0.75.dp).background(accent))
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Tu música, a tu manera.",
                        style = TestType.aside,
                        color = ink.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TestLibraryFigure(value: String, label: String, modifier: Modifier = Modifier) {
    val ink = testInk()
    Column(
        modifier = modifier.padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = TestDisplay,
                fontWeight = FontWeight.W300,
                fontSize = 40.sp,
                lineHeight = 42.sp,
            ),
            color = ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = TestType.label.copy(fontSize = 7.5.sp, letterSpacing = 0.14.em),
            color = ink.copy(alpha = 0.5f),
            maxLines = 1,
        )
    }
}

@Composable
private fun TestLibraryRule() {
    Box(
        Modifier
            .fillMaxHeight()
            .width(0.75.dp)
            .padding(vertical = 14.dp)
            .background(testInk().copy(alpha = 0.14f)),
    )
}

@Composable
internal fun TestIndexRow(
    number: Int,
    title: String,
    subtitle: String,
    count: String?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ink = testInk()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTap(onClick = onClick)
                .padding(horizontal = TestEdge, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = testRoman(number),
                style = TestType.numeral,
                color = ink.copy(alpha = 0.4f),
                modifier = Modifier.width(34.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = title,
                        style = TextStyle(
                            fontFamily = TestDisplay,
                            fontWeight = FontWeight.W500,
                            fontSize = 28.sp,
                            lineHeight = 30.sp,
                            letterSpacing = (-0.01).em,
                        ),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (count != null) {
                        Canvas(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                                .padding(bottom = 7.dp)
                                .height(1.dp),
                        ) {
                            drawLine(
                                color = ink.copy(alpha = 0.22f),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())),
                            )
                        }
                        Text(
                            text = count,
                            style = TestType.mono.copy(fontSize = 13.sp),
                            color = ink.copy(alpha = 0.8f),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge), alpha = 0.1f)
    }
}

@Composable
private fun TestAccountRow(
    name: String,
    connected: Boolean,
    accent: Color,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val ink = testInk()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TestEdge, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (connected) accent else ink.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = TestType.cardTitle.copy(fontSize = 22.sp, lineHeight = 24.sp),
                    color = ink,
                )
                Text(
                    text = if (connected) "Conectado" else "Sin conectar",
                    style = TestType.aside,
                    color = ink.copy(alpha = 0.55f),
                )
            }
            Text(
                text = if (connected) "SALIR" else "CONECTAR",
                style = TestType.labelLarge,
                color = if (connected) ink.copy(alpha = 0.7f) else accent,
                modifier = Modifier
                    .testTap(onClick = if (connected) onDisconnect else onConnect)
                    .padding(horizontal = 6.dp, vertical = 10.dp),
            )
        }
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge), alpha = 0.1f)
    }
}

@Composable
internal fun TestSourcePicker(
    padding: PaddingValues,
    isLiked: Boolean,
    localLikeCount: Int,
    youtubeLikeCount: Int,
    playlistCount: Int,
    spotifyLikeCount: Int,
    spotifyPlaylistCount: Int,
    localPlaylistCount: Int,
    signedIn: Boolean,
    spotifySignedIn: Boolean,
    onSpotifyLogin: () -> Unit,
    onFriki: () -> Unit,
    onYoutube: () -> Unit,
    onSpotify: () -> Unit,
) {
    val ink = testInk()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
    ) {
        Text(
            text = if (isLiked) "Elige dónde ver tus favoritas" else "Elige una colección",
            style = TestType.aside.copy(fontSize = 20.sp, lineHeight = 26.sp),
            color = ink.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(horizontal = TestEdge)
                .padding(top = 12.dp, bottom = 18.dp),
        )
        TestHairline(modifier = Modifier.padding(horizontal = TestEdge), alpha = 0.1f)
        TestIndexRow(
            number = 1,
            title = "FrikiMusic",
            subtitle = if (isLiked) "$localLikeCount canciones guardadas en esta app"
            else if (localPlaylistCount > 0) "$localPlaylistCount playlists creadas en la app"
            else "Crea tu primera playlist",
            count = null,
            onClick = onFriki,
        )
        TestIndexRow(
            number = 2,
            title = "YouTube",
            subtitle = when {
                !signedIn -> "Conecta tu cuenta para ver tu biblioteca"
                isLiked -> "$youtubeLikeCount canciones que te gustan"
                else -> "$playlistCount playlists de tu cuenta"
            },
            count = null,
            onClick = onYoutube,
        )
        TestIndexRow(
            number = 3,
            title = "Spotify",
            subtitle = when {
                !spotifySignedIn -> "Inicia sesión con Spotify para ver tu biblioteca"
                isLiked -> "$spotifyLikeCount canciones que te gustan"
                else -> "$spotifyPlaylistCount playlists de tu cuenta"
            },
            count = null,
            onClick = if (spotifySignedIn) onSpotify else onSpotifyLogin,
        )
    }
}
