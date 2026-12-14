/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.CustomArtworkStore
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

 




@Composable
fun rememberEffectiveArtworkUrl(song: Song): String {
    val context = LocalContext.current
    remember(song.id) { CustomArtworkStore.pathFor(context, song.id) }
    val artworkBySongId by CustomArtworkStore.artwork.collectAsStateWithLifecycle()
    return artworkBySongId[song.id] ?: song.thumbnailUrl
}

@Composable
fun rememberHasCustomArtwork(song: Song): Boolean {
    val context = LocalContext.current
    val artworkBySongId by CustomArtworkStore.artwork.collectAsStateWithLifecycle()
    remember(song.id) { CustomArtworkStore.pathFor(context, song.id) }
    return artworkBySongId.containsKey(song.id)
}

 




@Composable
fun rememberArtworkPicker(song: Song, onSaved: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val isVideo = context.contentResolver.getType(uri)?.startsWith("video") == true
            if (isVideo) {
                Toast.makeText(context, "Convirtiendo vídeo a GIF en bucle…", Toast.LENGTH_SHORT).show()
            }
            scope.launch {
                val saved = CustomArtworkStore.setCustomArtwork(context, song.id, uri)
                if (saved == null && isVideo) {
                    Toast.makeText(context, "No se pudo convertir el vídeo", Toast.LENGTH_SHORT).show()
                }
                onSaved()
            }
        }
    }
    return {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }
}
