package com.frikimusic.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.DeviceLibraryViewModel

private fun surcoHasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

/** Inicio de Library en el look "Nueva": misma cabecera, numeración y líneas finas que Home. */
@Composable
internal fun SurcoLibraryHome(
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
    val accent = accentColor
    val ink = MaterialTheme.colorScheme.onBackground
    val context = LocalContext.current
    val hasScanned by deviceLibraryViewModel.hasScanned.collectAsStateWithLifecycle()
    val visibleDeviceTracks by deviceLibraryViewModel.visibleTracks.collectAsStateWithLifecycle()
    val totalDeviceTracks by deviceLibraryViewModel.totalCount.collectAsStateWithLifecycle()
    val omitWhatsapp by deviceLibraryViewModel.omitWhatsappAudio.collectAsStateWithLifecycle()
    val folderConfigured by deviceLibraryViewModel.isConfigured.collectAsStateWithLifecycle()

    LaunchedEffect(folderConfigured) {
        if (folderConfigured && surcoHasAudioPermission(context) && !hasScanned) deviceLibraryViewModel.scan()
    }

    val hasPermission = surcoHasAudioPermission(context)
    val deviceSubtitle = when {
        !folderConfigured -> "Toca para elegir la carpeta de tu música"
        !hasPermission -> "Toca para dar acceso a tu música guardada"
        !hasScanned -> "Buscando mp3 y otros audios del dispositivo…"
        totalDeviceTracks == 0 -> "No se encontraron archivos de audio"
        omitWhatsapp && totalDeviceTracks != visibleDeviceTracks.size ->
            "${visibleDeviceTracks.size} archivos · ${totalDeviceTracks - visibleDeviceTracks.size} notas de WhatsApp omitidas"
        else -> "${visibleDeviceTracks.size} archivos de audio en tu dispositivo"
    }
    val likedTotal = localLikeCount + (if (signedIn) youtubeLikeCount else 0) + (if (spotifySignedIn) spotifyLikeCount else 0)
    val playlistTotal = localPlaylistCount + (if (signedIn) playlistCount else 0) + (if (spotifySignedIn) spotifyPlaylistCount else 0)
    val accounts = listOfNotNull(
        if (signedIn) "YouTube Music" else null,
        if (spotifySignedIn) "Spotify" else null,
    ).joinToString(" · ")

    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = SurcoMaxWidth)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 32.dp + LocalBottomBarInset.current),
        ) {
            item(key = "n_l_header") {
                SurcoPageHeader(
                    kicker = if (accounts.isBlank()) "Tu música y tus colecciones" else "Conectado · $accounts",
                    title = "Tu",
                    titleAccent = "biblioteca",
                    accent = accent,
                )
            }

            item(key = "n_l_figures") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = SurcoEdge)
                        .padding(top = 28.dp),
                ) {
                    SurcoFigure(likedTotal.toString(), "ME GUSTA", accent, Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(ink.copy(alpha = 0.10f)))
                    SurcoFigure(playlistTotal.toString(), "PLAYLISTS", accent, Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(ink.copy(alpha = 0.10f)))
                    SurcoFigure(offlineSongCount.toString(), "OFFLINE", accent, Modifier.weight(1f))
                }
            }

            item(key = "n_l_head_collections") {
                SurcoHeading(
                    number = 1,
                    title = "Colecciones",
                    accent = accent,
                    label = "Índice",
                    modifier = Modifier.padding(top = 36.dp, bottom = 4.dp),
                )
            }
            item(key = "n_l_liked") {
                SurcoIndexRow(
                    number = 1,
                    icon = Icons.Filled.Favorite,
                    title = "Me gusta",
                    subtitle = buildString {
                        append("$localLikeCount FrikiMusic")
                        if (signedIn) append(" · $youtubeLikeCount YT")
                        if (spotifySignedIn) append(" · $spotifyLikeCount Spotify")
                    },
                    accent = accent,
                    onClick = onLikedClick,
                )
            }
            item(key = "n_l_playlists") {
                SurcoIndexRow(
                    number = 2,
                    icon = Icons.Filled.PlaylistPlay,
                    title = "Playlists",
                    subtitle = listOfNotNull(
                        if (signedIn) "$playlistCount YouTube" else null,
                        if (spotifySignedIn) "$spotifyPlaylistCount Spotify" else null,
                    ).joinToString(" · ").ifBlank { "FrikiMusic y YouTube" },
                    accent = accent,
                    onClick = onPlaylistsClick,
                )
            }
            item(key = "n_l_offline") {
                SurcoIndexRow(
                    number = 3,
                    icon = Icons.Filled.Download,
                    title = "Offline",
                    subtitle = if (offlineSongCount == 0) "Aún no hay descargas" else "$offlineSongCount canciones · $offlineAlbumCount álbumes",
                    accent = accent,
                    onClick = onOfflineClick,
                )
            }
            item(key = "n_l_cache") {
                SurcoIndexRow(
                    number = 4,
                    icon = Icons.Outlined.Storage,
                    title = "Caché",
                    subtitle = "Canciones escuchadas recientemente",
                    accent = accent,
                    onClick = onCacheClick,
                )
            }
            item(key = "n_l_device") {
                SurcoIndexRow(
                    number = 5,
                    icon = Icons.Filled.PhoneAndroid,
                    title = "En tu dispositivo",
                    subtitle = deviceSubtitle,
                    accent = accent,
                    onClick = onDeviceClick,
                    trailing = {
                        SurcoGhostButton(onClick = onDeviceSettingsClick) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Ajustes de audios locales",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    },
                )
            }

            item(key = "n_l_head_accounts") {
                SurcoHeading(
                    number = 2,
                    title = "Cuentas",
                    accent = accent,
                    label = "Conexiones",
                    modifier = Modifier.padding(top = 40.dp, bottom = 4.dp),
                )
            }
            item(key = "n_l_youtube") {
                SurcoIndexRow(
                    number = 1,
                    icon = Icons.Filled.Cloud,
                    title = "YouTube Music",
                    subtitle = if (signedIn) "Conectado" else "Conecta tu cuenta para ver tu biblioteca",
                    accent = accent,
                    onClick = if (signedIn) onSignOut else onSignIn,
                    trailing = { SurcoActionLabel(if (signedIn) "SALIR" else "CONECTAR", accent) },
                )
            }
            item(key = "n_l_spotify") {
                SurcoIndexRow(
                    number = 2,
                    icon = Icons.Filled.MusicNote,
                    title = "Spotify",
                    subtitle = if (spotifySignedIn) "Conectado" else "Inicia sesión para ver tu biblioteca",
                    accent = accent,
                    onClick = if (spotifySignedIn) onSpotifySignOut else onSpotifyLogin,
                    trailing = { SurcoActionLabel(if (spotifySignedIn) "SALIR" else "CONECTAR", accent) },
                )
            }
        }
    }
}

/** Selector de origen (FrikiMusic / YouTube / Spotify) con el estilo Surco. */
@Composable
internal fun SurcoSourcePicker(
    padding: PaddingValues,
    accentColor: Color,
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
    val ink = MaterialTheme.colorScheme.onBackground
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        Column(
            modifier = Modifier
                .widthIn(max = SurcoMaxWidth)
                .fillMaxSize()
                .align(Alignment.TopCenter),
        ) {
            Text(
                text = if (isLiked) "Elige dónde ver tus canciones favoritas" else "Elige una colección",
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.4).sp,
                color = ink,
                modifier = Modifier.padding(horizontal = SurcoEdge).padding(top = 14.dp, bottom = 16.dp),
            )
            SurcoIndexRow(
                number = 1,
                icon = Icons.Filled.Favorite,
                title = "FrikiMusic",
                subtitle = when {
                    isLiked -> "$localLikeCount canciones guardadas en esta app"
                    localPlaylistCount > 0 -> "$localPlaylistCount playlists creadas en la app"
                    else -> "Crea tu primera playlist"
                },
                accent = accentColor,
                onClick = onFriki,
            )
            SurcoIndexRow(
                number = 2,
                icon = Icons.Filled.Cloud,
                title = "YouTube",
                subtitle = when {
                    !signedIn -> "Conecta tu cuenta para ver tu biblioteca"
                    isLiked -> "$youtubeLikeCount canciones que te gustan"
                    else -> "$playlistCount playlists de tu cuenta"
                },
                accent = accentColor,
                onClick = onYoutube,
            )
            SurcoIndexRow(
                number = 3,
                icon = Icons.Filled.MusicNote,
                title = "Spotify",
                subtitle = when {
                    !spotifySignedIn -> "Inicia sesión con Spotify para ver tu biblioteca"
                    isLiked -> "$spotifyLikeCount canciones que te gustan"
                    else -> "$spotifyPlaylistCount playlists de tu cuenta"
                },
                accent = accentColor,
                onClick = if (spotifySignedIn) onSpotify else onSpotifyLogin,
            )
        }
    }
}

@Composable
private fun SurcoFigure(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier = modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 38.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.2).sp,
            color = accent,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.8.sp,
            color = ink.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SurcoActionLabel(text: String, accent: Color) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.8.sp,
        color = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.45f),
    )
}
