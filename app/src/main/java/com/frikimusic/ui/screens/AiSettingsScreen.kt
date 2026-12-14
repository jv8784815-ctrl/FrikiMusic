/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.player.AiDjNarrator
import com.frikimusic.player.AiVoiceOption
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.GeminiApiSettingsViewModel

@Composable
internal fun AiSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: GeminiApiSettingsViewModel = hiltViewModel(),
) {
    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val aiDjEnabled by viewModel.aiDjEnabled.collectAsStateWithLifecycle()
    val voiceName by viewModel.voiceName.collectAsStateWithLifecycle()
    val previewing by viewModel.isPreviewing.collectAsStateWithLifecycle()
    val knownArtists by viewModel.knownArtists.collectAsStateWithLifecycle()
    val tasteNotes by viewModel.tasteNotes.collectAsStateWithLifecycle()
    val sessionCount by viewModel.sessionCount.collectAsStateWithLifecycle()
    var showKeyDialog by remember { mutableStateOf(false) }
    var showClearKeyConfirm by remember { mutableStateOf(false) }
    var showForgetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshKnownArtists() }

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("DJ con IA", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp + LocalBottomBarInset.current,
            ),
        ) {
            item { AiHeroCard() }

            item { PreferenceHeader("MODO DJ") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceRow(
                        icon = Icons.Outlined.Forum,
                        title = "Modo DJ con IA",
                        subtitle = if (aiDjEnabled) "Activado" else "Necesita tu propia API key de Gemini",
                        checked = aiDjEnabled,
                        accentColor = accentColor,
                        onCheckedChange = { enabled ->
                            if (enabled && apiKey.isNullOrBlank()) {
                                showKeyDialog = true
                            } else {
                                viewModel.setAiDjEnabled(enabled)
                            }
                        },
                    )
                    PreferenceRow(
                        icon = Icons.Outlined.Key,
                        title = "API key de Gemini",
                        subtitle = if (apiKey.isNullOrBlank()) "No configurada" else "Configurada",
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showKeyDialog = true },
                    )
                }
            }
            item {
                AiFootnote(
                    "Cada sesión se arma con tu historial real: lo que más escuchas, lo que repites, lo que saltas y la hora del día. " +
                        "El DJ recuerda sus bienvenidas anteriores para no repetirse y cambia de enfoque cada vez. " +
                        "Se usa tu propia API key, guardada cifrada en este dispositivo."
                )
            }

            item { PreferenceHeader("VOZ DEL DJ") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    AiDjNarrator.VOICES.forEachIndexed { index, option ->
                        AiVoiceRow(
                            option = option,
                            selected = option.name == voiceName,
                            isPreviewing = previewing == option.name,
                            accentColor = accentColor,
                            showDivider = index < AiDjNarrator.VOICES.lastIndex,
                            onSelect = { viewModel.selectVoice(option.name) },
                            onPreview = { viewModel.previewVoice(option.name) },
                        )
                    }
                }
            }
            item {
                AiFootnote(
                    if (apiKey.isNullOrBlank()) {
                        "Estas voces usan Gemini y necesitan tu API key. Mientras no la configures, el DJ habla con una voz alternativa del dispositivo."
                    } else {
                        "Toca una voz para elegirla y escucharla. Si Gemini no responde, el DJ usa una voz alternativa del dispositivo."
                    }
                )
            }

            item { PreferenceHeader("LO QUE SABE DE TI") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (knownArtists.isEmpty()) {
                            Text(
                                "Todavía no hay historial. Escucha algo de música y el DJ empezará a conocer tus gustos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "Artistas con los que más conecta tu oído",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                knownArtists.forEach { artist -> AiTasteChip(artist, accentColor) }
                            }
                        }
                        tasteNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Estilos que ha deducido",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (sessionCount == 0) "Aún no has hecho ninguna sesión de DJ." else "Sesiones de DJ hechas: $sessionCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showForgetConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Olvidar lo que aprendió el DJ")
                }
            }

            if (!apiKey.isNullOrBlank()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    DestructiveActionButton(
                        text = "Eliminar API key guardada",
                        enabled = true,
                        onClick = { showClearKeyConfirm = true },
                    )
                }
            }
        }
    }

    if (showKeyDialog) {
        GeminiApiKeyDialog(
            currentKey = apiKey.orEmpty(),
            onSave = {
                viewModel.saveApiKey(it)
                viewModel.setAiDjEnabled(true)
                showKeyDialog = false
            },
            onDismiss = { showKeyDialog = false },
        )
    }

    if (showClearKeyConfirm) {
        ConfirmDialog(
            title = "Eliminar API key guardada",
            message = "Se desactiva el Modo DJ con IA y se borra la API key cifrada de este dispositivo.",
            onConfirm = {
                viewModel.clearApiKey()
                showClearKeyConfirm = false
            },
            onDismiss = { showClearKeyConfirm = false },
        )
    }

    if (showForgetConfirm) {
        ConfirmDialog(
            title = "Olvidar lo que aprendió",
            message = "El DJ borra sus bienvenidas anteriores, los estilos que dedujo y su registro de sesiones. Tu historial de reproducciones no se toca.",
            onConfirm = {
                viewModel.forgetEverything()
                showForgetConfirm = false
            },
            onDismiss = { showForgetConfirm = false },
        )
    }
}

@Composable
private fun AiHeroCard() {
    val shape = RoundedCornerShape(SettingsDimensions.BannerCornerRadius)
    val teal = Color(0xFF39D6C6)
    val pink = Color(0xFFFF4F8B)
    val violet = Color(0xFF8E6BFF)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(teal.copy(alpha = 0.28f), violet.copy(alpha = 0.26f), pink.copy(alpha = 0.28f)))),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(teal, violet, pink, teal))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Tu DJ personal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Te conoce, te habla con su propia voz y nunca arranca igual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AiFootnote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun AiTasteChip(label: String, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.16f),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AiVoiceRow(
    option: AiVoiceOption,
    selected: Boolean,
    isPreviewing: Boolean,
    accentColor: Color,
    showDivider: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(option.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                option.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isPreviewing) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accentColor)
            }
        } else {
            IconButton(onClick = onPreview) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Escuchar voz ${option.label}", tint = accentColor)
            }
        }
    }
    if (showDivider) GlassDivider()
}
