/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.ui.viewmodel.ShareImportState
import com.frikimusic.ui.viewmodel.ShareImportViewModel

@Composable
fun ImportSharedPlaylistHost(viewModel: ShareImportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val s = state) {
        null -> Unit
        ShareImportState.Loading -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            confirmButton = {},
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Cancelar") } },
            title = { Text("Abriendo playlist") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(16.dp))
                    Text("Descargando la lista compartida…")
                }
            },
        )
        is ShareImportState.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text("Entendido") } },
            title = { Text("No se pudo abrir") },
            text = { Text(s.message) },
        )
        is ShareImportState.Ready -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            confirmButton = { TextButton(onClick = viewModel::confirmImport) { Text("Importar") } },
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Cancelar") } },
            title = { Text(s.playlist.name) },
            text = {
                val owner = s.playlist.ownerName?.let { " de $it" }.orEmpty()
                val missing = s.playlist.tracks.size - s.playable
                Text(
                    "Playlist$owner con ${s.playable} canciones." +
                        (if (missing > 0) "\n$missing no se pueden reproducir en FrikiMusic y se omitirán." else "") +
                        "\n\nSe guardará como una playlist nueva en tu biblioteca."
                )
            },
        )
    }
}
