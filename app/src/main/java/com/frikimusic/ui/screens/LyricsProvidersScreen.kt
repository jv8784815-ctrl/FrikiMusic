/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.data.remote.lyrics.LyricsProviderId
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.LyricsProviderSettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsProvidersScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: LyricsProviderSettingsViewModel = hiltViewModel(),
) {
    val enabledById by viewModel.enabledById.collectAsStateWithLifecycle()
    val priorityOrder by viewModel.priorityOrder.collectAsStateWithLifecycle()
    val removedIds by viewModel.removedIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scrollBehavior = settingsScrollBehavior()
    var pendingRemoval by remember { mutableStateOf<LyricsProviderId?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    pendingRemoval?.let { provider ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("¿Quitar ${provider.displayName}?") },
            text = {
                Text("Dejará de usarse para buscar letras. Puedes volver a agregarlo cuando quieras desde la sección de quitados.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.remove(provider)
                        pendingRemoval = null
                    },
                ) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("Cancelar") } },
        )
    }

    val visible = priorityOrder.filter { it !in removedIds }
    val removed = priorityOrder.filter { it in removedIds }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Proveedores de letras", onBack, scrollBehavior) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + LocalBottomBarInset.current,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "FrikiMusic prueba los proveedores activos en este orden y usa el primero que tenga la letra. Los de palabra por palabra permiten el efecto karaoke.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            SettingsGroupCard(accentColor = accentColor) {
                visible.forEachIndexed { index, provider ->
                    ProviderRow(
                        position = index + 1,
                        provider = provider,
                        enabled = enabledById[provider] ?: provider.defaultEnabled,
                        canMoveUp = index > 0,
                        canMoveDown = index < visible.lastIndex,
                        accentColor = accentColor,
                        onToggle = { viewModel.setEnabled(provider, it) },
                        onMoveUp = { viewModel.moveUp(provider) },
                        onMoveDown = { viewModel.moveDown(provider) },
                        onRemove = { pendingRemoval = provider },
                    )
                }
            }

            if (removed.isNotEmpty()) {
                Text(
                    "Quitados",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )
                SettingsGroupCard(accentColor = accentColor) {
                    removed.forEach { provider ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(provider.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    provider.timingLabel(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { viewModel.restore(provider) }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Agregar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    position: Int,
    provider: LyricsProviderId,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    accentColor: Color,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (enabled) 0.22f else 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    position.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    provider.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    provider.timingLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir ${provider.displayName}")
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Bajar ${provider.displayName}")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onRemove) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text("Quitar", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun LyricsProviderId.timingLabel(): String =
    if (supportsWordTiming) "Letra palabra por palabra" else "Letra por líneas"
