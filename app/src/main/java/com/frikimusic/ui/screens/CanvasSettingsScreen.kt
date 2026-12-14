/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.frikimusic.canvas.CanvasHealth
import com.frikimusic.canvas.CanvasSource
import com.frikimusic.ui.components.GlassIconBadge
import com.frikimusic.ui.components.LiquidGlassPanel
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.CanvasSettingsAction
import com.frikimusic.ui.viewmodel.CanvasSettingsDialog
import com.frikimusic.ui.viewmodel.CanvasSettingsState
import com.frikimusic.ui.viewmodel.CanvasSettingsUiModel
import com.frikimusic.ui.viewmodel.CanvasSettingsViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CanvasSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: CanvasSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Canvas", onBack, scrollBehavior) },
    ) { padding ->
        when (val current = state) {
            CanvasSettingsState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            CanvasSettingsState.Empty -> CanvasFailure(
                message = "No se pudo cargar la configuración de Canvas",
                onRetry = { viewModel.onAction(CanvasSettingsAction.Retry) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            is CanvasSettingsState.Error -> CanvasFailure(
                message = current.message,
                onRetry = { viewModel.onAction(CanvasSettingsAction.Retry) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            is CanvasSettingsState.Success -> CanvasSettingsBody(
                model = current.model,
                accentColor = accentColor,
                onAction = viewModel::onAction,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = 32.dp + LocalBottomBarInset.current,
                ),
            )
        }
    }
}

@Composable
private fun CanvasFailure(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onRetry) { Text("Reintentar") }
    }
}

@Composable
private fun CanvasSettingsBody(
    model: CanvasSettingsUiModel,
    accentColor: Color,
    onAction: (CanvasSettingsAction) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                SwitchPreferenceRow(
                    icon = Icons.Default.Videocam,
                    title = "Activar Canvas",
                    subtitle = "Reproduce un video animado en la portada de las canciones que lo tengan",
                    checked = model.configuration.enabled,
                    accentColor = accentColor,
                    enabled = !model.busy,
                    showDivider = false,
                    onCheckedChange = { onAction(CanvasSettingsAction.SetEnabled(it)) },
                )
            }
        }

        item { PreferenceHeader("FUENTE") }
        item {
            SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                val sources = CanvasSource.entries.toList()
                sources.forEachIndexed { index, source ->
                    CanvasChoiceRow(
                        title = source.label(),
                        description = when (source) {
                            CanvasSource.ALL -> "Prueba todas las fuentes en orden hasta encontrar un Canvas"
                            CanvasSource.SPOTIFY -> "Requiere tener la sesión de Spotify iniciada"
                            else -> null
                        },
                        selected = model.configuration.source == source,
                        enabled = !model.busy,
                        showDivider = index != sources.lastIndex,
                        onClick = { onAction(CanvasSettingsAction.SelectSource(source)) },
                    )
                }
            }
        }

        item { PreferenceHeader("DATOS") }
        item {
            SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                SwitchPreferenceRow(
                    icon = Icons.Default.Wifi,
                    title = "Solo con Wi-Fi",
                    subtitle = "No descarga ni reproduce Canvas con datos móviles",
                    checked = model.configuration.wifiOnly,
                    accentColor = accentColor,
                    enabled = !model.busy,
                    showDivider = false,
                    onCheckedChange = { onAction(CanvasSettingsAction.SetWifiOnly(it)) },
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) { PreferenceHeader("ESTADO DE LOS PROVEEDORES") }
                TextButton(
                    onClick = { onAction(CanvasSettingsAction.RefreshHealth) },
                    enabled = model.canRefreshHealth && !model.busy,
                    modifier = Modifier.padding(top = 14.dp),
                ) {
                    Icon(Icons.Default.Sync, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Actualizar")
                }
            }
        }
        item {
            SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                CanvasHealthRow("Better Lyrics", model.health.betterLyrics, accentColor, showDivider = true)
                CanvasHealthRow("Apple Music", model.health.appleMusic, accentColor, showDivider = true)
                CanvasHealthRow("Tidal", model.health.tidal, accentColor, showDivider = true)
                CanvasHealthRow("Spotify", model.health.spotify, accentColor, showDivider = false)
            }
        }

        item { PreferenceHeader("CACHÉ") }
        item {
            SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconBadge(icon = Icons.Outlined.Storage, accentColor = accentColor)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "${model.cacheSize} usados",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Videos de Canvas guardados para verlos sin conexión",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (model.busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else if (model.configuration.cacheLimitMb > 0) {
                        LinearProgressIndicator(
                            progress = { model.cacheProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = accentColor,
                            trackColor = accentColor.copy(alpha = 0.15f),
                        )
                    }
                }
                GlassDivider()
                PreferenceRow(
                    icon = Icons.Outlined.Storage,
                    title = "Tamaño máximo de la caché",
                    subtitle = when (model.configuration.cacheLimitMb) {
                        0 -> "Desactivada"
                        -1 -> "Sin límite"
                        else -> model.cacheLimit
                    },
                    accentColor = accentColor,
                    showDivider = false,
                    onClick = { if (!model.busy) onAction(CanvasSettingsAction.ShowCacheLimit) },
                )
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            DestructiveActionButton(
                text = "Borrar caché de Canvas",
                enabled = !model.busy,
                onClick = { onAction(CanvasSettingsAction.ShowClearCache) },
            )
        }
    }

    when (model.dialog) {
        CanvasSettingsDialog.CACHE_LIMIT -> AlertDialog(
            onDismissRequest = { onAction(CanvasSettingsAction.DismissDialog) },
            title = { Text("Tamaño máximo de la caché") },
            text = {
                LazyColumn {
                    items(model.cacheOptions.values.size) { index ->
                        val option = model.cacheOptions.values[index]
                        CanvasChoiceRow(
                            title = when (option.limitMb) {
                                0 -> "Desactivada"
                                -1 -> "Sin límite"
                                else -> option.formattedSize
                            },
                            description = null,
                            selected = model.configuration.cacheLimitMb == option.limitMb,
                            enabled = !model.busy,
                            showDivider = false,
                            onClick = { onAction(CanvasSettingsAction.SetCacheLimit(option.limitMb)) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onAction(CanvasSettingsAction.DismissDialog) }) { Text("Cancelar") }
            },
        )
        CanvasSettingsDialog.CLEAR_CACHE -> AlertDialog(
            onDismissRequest = { onAction(CanvasSettingsAction.DismissDialog) },
            title = { Text("Borrar caché de Canvas") },
            text = { Text("Se eliminarán todos los videos de Canvas guardados. Se volverán a descargar cuando hagan falta.") },
            confirmButton = {
                TextButton(
                    onClick = { onAction(CanvasSettingsAction.ClearCache) },
                    enabled = !model.busy,
                ) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(CanvasSettingsAction.DismissDialog) }) { Text("Cancelar") }
            },
        )
        null -> Unit
    }
}

@Composable
private fun CanvasChoiceRow(
    title: String,
    description: String?,
    selected: Boolean,
    enabled: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { { Text(it) } },
        leadingContent = { RadioButton(selected = selected, onClick = null, enabled = enabled) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    if (showDivider) GlassDivider()
}

@Composable
private fun CanvasHealthRow(
    title: String,
    health: CanvasHealth,
    accentColor: Color,
    showDivider: Boolean,
) {
    val statusColor = when (health) {
        CanvasHealth.AVAILABLE -> accentColor
        CanvasHealth.UNAVAILABLE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(health.label(), color = statusColor) },
        leadingContent = { GlassIconBadge(icon = Icons.Default.MusicNote, accentColor = statusColor) },
        trailingContent = {
            if (health == CanvasHealth.CHECKING) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    if (showDivider) GlassDivider()
}

private fun CanvasSource.label(): String = when (this) {
    CanvasSource.BETTER_LYRICS -> "Better Lyrics"
    CanvasSource.APPLE_MUSIC -> "Apple Music"
    CanvasSource.TIDAL -> "Tidal"
    CanvasSource.SPOTIFY -> "Spotify"
    CanvasSource.ALL -> "Todas"
}

private fun CanvasHealth.label(): String = when (this) {
    CanvasHealth.NOT_CHECKED -> "Sin comprobar"
    CanvasHealth.CHECKING -> "Comprobando…"
    CanvasHealth.AVAILABLE -> "Disponible"
    CanvasHealth.UNAVAILABLE -> "No disponible"
    CanvasHealth.NOT_CONNECTED -> "Spotify no está conectado"
    CanvasHealth.NOT_SELECTED -> "No seleccionado"
    CanvasHealth.DISABLED -> "Canvas desactivado"
    CanvasHealth.OFFLINE -> "Sin conexión"
    CanvasHealth.WIFI_REQUIRED -> "Requiere Wi-Fi"
    CanvasHealth.LOW_DATA_MODE -> "Modo de datos reducidos"
}
