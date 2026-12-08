package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.net.Uri
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.data.repository.FrikiMusicAddon
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.FrikiMusicAddonsViewModel

private data class PendingInstall(val url: String, val expectedId: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FrikiMusicAddonsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: FrikiMusicAddonsViewModel = hiltViewModel(),
) {
    val addons by viewModel.addons.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val isLoadingCatalog by viewModel.isLoadingCatalog.collectAsStateWithLifecycle()
    val isAdding by viewModel.isAdding.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var endpoint by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<PendingInstall?>(null) }
    val scrollBehavior = settingsScrollBehavior()

    pending?.let { request ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("¿Instalar este addon?") },
            text = {
                Text(
                    "Al reproducir, FrikiMusic enviará el título y el artista de cada canción a ${Uri.parse(request.url).host ?: request.url}. Instala solo addons de proveedores en los que confíes.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addAddon(request.url, request.expectedId)
                        pending = null
                    },
                ) { Text("Instalar") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } },
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Addons", onBack, scrollBehavior) },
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
            AddonsHero(accentColor = accentColor, count = addons.size)

            SettingsGroupCard(accentColor = accentColor) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Agregar un addon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Pega la URL HTTPS del addon o de su manifest.json. FrikiMusic buscará una coincidencia por título, artista y duración enviando esos datos al servidor del addon, y conservará YouTube como respaldo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("URL del addon") },
                        placeholder = { Text("https://servidor.example/addon") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Button(
                        onClick = { pending = PendingInstall(endpoint.trim(), null) },
                        enabled = endpoint.isNotBlank() && !isAdding,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (isAdding) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Agregar addon")
                        }
                    }
                    message?.let { status ->
                        Text(
                            status,
                            color = if (status.startsWith("Addon")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        "Los addons que exigen autenticación exclusiva de otra app no se pueden usar aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SettingsGroupCard(accentColor = accentColor) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Catálogo comunitario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.refreshCatalog() }, enabled = !isLoadingCatalog) { Text("Actualizar") }
                    }
                    Text("Extensiones publicadas por desarrolladores independientes. La reproducción se realiza directamente desde el proveedor. La marca de verificado la declara el propio catálogo y no es una auditoría de seguridad.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (isLoadingCatalog && catalog.isEmpty()) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    if (catalog.isEmpty() && !isLoadingCatalog) Text("No se pudo cargar el catálogo o todavía no hay extensiones publicadas. También puedes agregar una URL manualmente.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    catalog.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                    if (item.verified) Text("Listado como verificado", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                }
                                Text("${item.category} · ${item.publisher} · v${item.version}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val installedAddon = addons.firstOrNull { it.id == item.id }
                            val installed = installedAddon != null
                            val hasUpdate = installedAddon != null && item.version.isNotBlank() && item.version != installedAddon.version
                            Button(
                                onClick = {
                                    if (installed) viewModel.addAddon(item.baseUrl, item.id)
                                    else pending = PendingInstall(item.baseUrl, item.id)
                                },
                                enabled = item.installable && (!installed || hasUpdate) && !isAdding,
                            ) {
                                Text(
                                    when {
                                        hasUpdate -> "Actualizar"
                                        installed -> "Instalado"
                                        !item.installable -> "Próximamente"
                                        else -> "Instalar"
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (addons.isEmpty()) {
                SettingsGroupCard(accentColor = accentColor) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            "Todavía no agregaste addons.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                addons.forEach { addon ->
                    AddonCard(
                        addon = addon,
                        accentColor = accentColor,
                        onEnabledChange = { viewModel.setEnabled(addon.id, it) },
                        onQualityChange = { viewModel.setQuality(addon.id, it) },
                        onRemove = { viewModel.remove(addon.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddonCard(
    addon: FrikiMusicAddon,
    accentColor: Color,
    onEnabledChange: (Boolean) -> Unit,
    onQualityChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    SettingsGroupCard(accentColor = accentColor) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = if (addon.enabled) 0.22f else 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Extension,
                        contentDescription = null,
                        tint = if (addon.enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(addon.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(
                            addon.version.takeIf(String::isNotBlank)?.let { "v$it" },
                            if (addon.enabled) "Activo" else "Desactivado",
                            if (addon.allowDownloads) null else "Solo streaming",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = addon.enabled, onCheckedChange = onEnabledChange)
            }
            if (addon.qualityOptions.isNotEmpty()) {
                Text("Calidad", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    addon.qualityOptions.forEach { option ->
                        FilterChip(
                            selected = addon.selectedQuality == option.value,
                            onClick = { onQualityChange(option.value) },
                            label = { Text(option.label) },
                        )
                    }
                }
            }
            TextButton(onClick = onRemove) { Text("Quitar addon", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun AddonsHero(accentColor: Color, count: Int) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(container, lerp(container, MaterialTheme.colorScheme.tertiaryContainer, 0.8f)),
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(130.dp)
                .clip(CircleShape)
                .background(onContainer.copy(alpha = 0.07f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(onContainer.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Extension, contentDescription = null, tint = onContainer, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Fuentes de audio extra",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                )
                Text(
                    if (count == 0) "Conecta addons para ampliar tu catálogo" else "$count instalado" + if (count == 1) "" else "s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainer.copy(alpha = 0.75f),
                )
            }
        }
    }
}
