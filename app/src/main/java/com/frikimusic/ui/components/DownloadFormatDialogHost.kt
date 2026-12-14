/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.data.model.DownloadFormat
import com.frikimusic.ui.viewmodel.SongDownloadViewModel

@Composable
fun DownloadFormatDialogHost(
    viewModel: SongDownloadViewModel = hiltViewModel(),
) {
    val request by viewModel.pendingSelection.collectAsStateWithLifecycle()
    val currentRequest = request ?: return

    val count = currentRequest.songs.size
    AlertDialog(
        onDismissRequest = viewModel::dismissFormatSelection,
        title = { Text("Formato de descarga") },
        text = {
            Column {
                Text(
                    if (count == 1) "Elige cómo guardar ${currentRequest.songs.first().title}."
                    else "Elige el formato para las $count canciones.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { viewModel.selectFormat(DownloadFormat.OPUS) },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Opus · máxima calidad", fontWeight = FontWeight.SemiBold)
                        Text("Usa la calidad máxima actual de FrikiMusic")
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.selectFormat(DownloadFormat.LOSSLESS) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Lossless · FLAC", fontWeight = FontWeight.SemiBold)
                        Text("Hasta 24-bit/192 kHz, según disponibilidad")
                        Text("Sin sesión de Deezer; usa flacdownloader.com", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "La disponibilidad depende del servicio externo.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = viewModel::dismissFormatSelection) {
                Text("Cancelar")
            }
        },
    )
}
