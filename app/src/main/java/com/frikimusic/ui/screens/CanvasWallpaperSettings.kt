/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.frikimusic.canvas.CanvasNetworkAccess
import com.frikimusic.wallpaper.CanvasWallpaperController

@Composable
internal fun CanvasWallpaperSettingsCard(
    accentColor: Color,
    onOpenCanvasSettings: () -> Unit,
) {
    val context = LocalContext.current
    val enabled by CanvasWallpaperController.enabled(context).collectAsStateWithLifecycle()
    val policy by CanvasNetworkAccess.policy.collectAsStateWithLifecycle()
    var active by remember { mutableStateOf(CanvasWallpaperController.isActive(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) active = CanvasWallpaperController.isActive(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val canvasEnabled = policy.configuration.enabled
    val status by CanvasWallpaperController.status.collectAsStateWithLifecycle()

    SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
        SwitchPreferenceRow(
            icon = Icons.Outlined.Wallpaper,
            title = "Portada animada como fondo",
            subtitle = "Cambia con cada canción que tenga portada animada",
            checked = enabled,
            accentColor = accentColor,
            onCheckedChange = { CanvasWallpaperController.setEnabled(context, it) },
        )
        if (!canvasEnabled) {
            PreferenceRow(
                icon = Icons.Outlined.Wallpaper,
                title = "Activa las portadas animadas",
                subtitle = "Sin Canvas no hay video para el fondo",
                accentColor = accentColor,
                onClick = onOpenCanvasSettings,
            )
        }
        PreferenceRow(
            icon = Icons.Outlined.Wallpaper,
            title = if (active) "Fondo animado activo" else "Establecer fondo animado",
            subtitle = if (active) {
                "Ya está en tu pantalla. Toca para cambiarlo"
            } else {
                "Se abre el selector de fondos de Android"
            },
            accentColor = accentColor,
            showDivider = false,
            onClick = {
                CanvasWallpaperController.setEnabled(context, true)
                if (!CanvasWallpaperController.activate(context)) {
                    Toast.makeText(context, "Este dispositivo no admite fondos animados", Toast.LENGTH_LONG).show()
                }
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Cómo usarlo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            listOf(
                "Activa Canvas, enciende el interruptor y toca «Establecer fondo animado».",
                "En la pantalla de Android elige dónde aplicarlo.",
                "Pon música. El fondo cambia con cada canción que tenga portada animada; si no tiene, se queda la anterior.",
            ).forEach { step ->
                Text(
                    step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (status.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Estado: $status",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Algunos teléfonos solo lo permiten en la pantalla de inicio. El video va sin sonido.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}
