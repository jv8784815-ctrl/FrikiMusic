/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.data.social.SocialPlaylist
import com.frikimusic.ui.viewmodel.LocalPlaylistsViewModel
import com.frikimusic.ui.viewmodel.SocialPlaylistPickerViewModel
import androidx.compose.material.icons.outlined.Groups
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    song: Song,
    accentColor: Color,
    onDismiss: () -> Unit,
    viewModel: LocalPlaylistsViewModel = hiltViewModel(),
    socialViewModel: SocialPlaylistPickerViewModel = hiltViewModel(),
) {
    val socialState by socialViewModel.state.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allPlaylists.collectAsStateWithLifecycle()
     
    val playlists = allPlaylists.filter { it.isDevice == (song.localUri != null) }
    var showCreate by remember { mutableStateOf(false) }
    var addedFeedbackId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Añadir a playlist", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(song.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showCreate = true }
                    .padding(vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = accentColor)
                }
                Spacer(Modifier.width(14.dp))
                Text("Nueva playlist", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }

            val showSocial = socialState.signedIn && song.localUri == null && !song.isLive && song.videoId.isNotBlank()
            val socialPlaylists = if (showSocial) socialState.playlists else emptyList()
            if (playlists.isEmpty() && socialPlaylists.isEmpty() && !socialState.loading) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "Todavía no creaste ninguna playlist.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(playlists, key = { "local_${it.id}" }) { playlist ->
                        val alreadyIn = playlist.songs.any { it.id == song.id }
                        PlaylistPickerRow(
                            playlist = playlist,
                            alreadyAdded = alreadyIn || addedFeedbackId == playlist.id,
                            onClick = {
                                if (!alreadyIn) {
                                    viewModel.addSong(playlist.id, song)
                                    addedFeedbackId = playlist.id
                                }
                            },
                        )
                    }
                    if (showSocial) {
                        item(key = "social_header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp),
                            ) {
                                Icon(Icons.Outlined.Groups, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "PLAYLISTS SOCIALES",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (socialState.loading) {
                                    Spacer(Modifier.width(10.dp))
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                        items(socialPlaylists, key = { "social_${it.playlistId}" }) { playlist ->
                            SocialPlaylistPickerRow(
                                playlist = playlist,
                                accentColor = accentColor,
                                added = playlist.playlistId in socialState.addedIds,
                                busy = socialState.busyId == playlist.playlistId,
                                onClick = { socialViewModel.add(playlist, song) },
                            )
                        }
                        if (socialPlaylists.isEmpty() && !socialState.loading) {
                            item(key = "social_empty") {
                                Text(
                                    "Aún no tienes playlists sociales. Crea una desde Social.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            socialState.message?.let { status ->
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showCreate) {
        PlaylistEditorSheet(
            sheetTitle = "Nueva playlist",
            initialName = "",
            existingCoverUri = null,
            existingCoverIsVideo = false,
            confirmLabel = "Crear y añadir",
            accentColor = accentColor,
            onConfirm = { name, coverUri, coverIsVideo ->
                val playlist = viewModel.createAndAddSong(name, song)
                if (coverUri != null) {
                    viewModel.setCoverFromGallery(playlist.id, coverUri, coverIsVideo)
                }
                showCreate = false
                onDismiss()
            },
            onDismiss = { showCreate = false },
        )
    }
}

@Composable
private fun PlaylistPickerRow(playlist: LocalPlaylist, alreadyAdded: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !alreadyAdded, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            when {
                playlist.coverUri != null && playlist.coverIsVideo -> {
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                playlist.coverUri != null -> AsyncImage(model = playlist.coverUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                playlist.songs.isNotEmpty() -> AsyncImage(model = playlist.songs.first().thumbnailUrl.artworkAtSize(192), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else -> Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${playlist.songs.size} canciones", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (alreadyAdded) {
            Icon(Icons.Default.Check, contentDescription = "Ya está en esta playlist", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SocialPlaylistPickerRow(
    playlist: SocialPlaylist,
    accentColor: Color,
    added: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !added && !busy, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            if (!playlist.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = playlist.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(modifier = Modifier.fillMaxSize().background(accentColor.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Groups, contentDescription = null, tint = accentColor)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull("${playlist.trackCount} canciones", playlist.ownerName?.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            busy -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            added -> Icon(Icons.Default.Check, contentDescription = "Añadida", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
