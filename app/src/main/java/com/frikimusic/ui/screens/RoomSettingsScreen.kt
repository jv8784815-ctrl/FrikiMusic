/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.frikimusic.together.ChatMessagePayload
import com.frikimusic.together.RoomRole
import com.frikimusic.together.RoomSocketState
import com.frikimusic.ui.components.LiquidGlassPanel
import com.frikimusic.ui.viewmodel.RoomSettingsViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: RoomSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()

    var username by rememberSaveable { mutableStateOf(viewModel.savedUsername) }
    var roomCodeInput by rememberSaveable { mutableStateOf("") }
    var showServerUrlDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    val scrollBehavior = settingsScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsBackgroundBrush(accentColor))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Modo Sala", onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 32.dp
            ),
        ) {
            item { PreferenceHeader("MODO SALA") }

            if (!state.isInRoom) {
                item {
                    SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Escucha música al mismo tiempo que otras personas, sincronizado en tiempo real.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(
                                value = username,
                                onValueChange = { if (it.length <= 24) username = it },
                                label = { Text("Tu nombre") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.createRoom(username.ifBlank { "Anfitrion" }) },
                                enabled = state.connectionState != RoomSocketState.CONNECTING,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Crear sala")
                            }
                            Spacer(Modifier.height(20.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "o",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { if (it.length <= 6) roomCodeInput = it.uppercase() },
                                label = { Text("Código de sala") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { viewModel.joinRoom(roomCodeInput, username.ifBlank { "Invitado" }) },
                                enabled = roomCodeInput.isNotBlank() && state.connectionState != RoomSocketState.CONNECTING,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Unirse a una sala")
                            }
                        }
                    }
                }
            } else {
                item {
                    SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Groups, null, tint = accentColor, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        state.roomCode.orEmpty(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 4.sp,
                                    )
                                    Text(
                                        if (state.role == RoomRole.HOST) "Eres el anfitrión" else "Estás como invitado",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val clipboard = LocalClipboardManager.current
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(state.roomCode.orEmpty()))
                                }) {
                                    Icon(Icons.Default.ContentCopy, "Copiar código")
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            ConnectionStatusLabel(state.connectionState)
                        }
                    }
                }

                if (state.role == RoomRole.HOST && state.pendingJoinRequests.isNotEmpty()) {
                    item { PreferenceHeader("SOLICITUDES PARA UNIRSE") }
                    item {
                        SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                            state.pendingJoinRequests.forEachIndexed { index, request ->
                                ListItem(
                                    headlineContent = { Text(request.username) },
                                    supportingContent = { Text("Quiere unirse a la sala") },
                                    trailingContent = {
                                        Row {
                                            IconButton(onClick = { viewModel.approveJoin(request.userId) }) {
                                                Icon(Icons.Default.Check, "Aceptar", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(onClick = { viewModel.rejectJoin(request.userId) }) {
                                                Icon(Icons.Default.Close, "Rechazar", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                                if (index != state.pendingJoinRequests.lastIndex) GlassDivider()
                            }
                        }
                    }
                }

                item { PreferenceHeader("CHAT") }
                item {
                    SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                        RoomChatPanel(
                            messages = state.chatMessages,
                            myUserId = state.myUserId,
                            accentColor = accentColor,
                            onSend = viewModel::sendChat,
                        )
                    }
                }

                item { PreferenceHeader("PARTICIPANTES (${state.users.size})") }
                item {
                    SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                        state.users.forEachIndexed { index, user ->
                            ListItem(
                                headlineContent = { Text(user.username) },
                                supportingContent = {
                                    Text(if (user.isConnected) "Conectado" else "Desconectado")
                                },
                                leadingContent = if (user.isHost) {
                                    { Icon(Icons.Default.Star, "Anfitrión", tint = accentColor) }
                                } else null,
                                trailingContent = if (state.role == RoomRole.HOST && !user.isHost) {
                                    {
                                        IconButton(onClick = { viewModel.kickUser(user.userId) }) {
                                            Icon(Icons.Default.PersonRemove, "Expulsar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                } else null,
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                            if (index != state.users.lastIndex) GlassDivider()
                        }
                    }
                }

                if (state.role == RoomRole.HOST) {
                    item { PreferenceHeader("PERMISOS") }
                    item {
                        SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                            SwitchPreferenceRow(
                                icon = Icons.Default.Groups,
                                title = "Los invitados pueden controlar la música",
                                subtitle = "Pausar, cambiar de canción y saltar pistas",
                                checked = state.allowParticipantControl,
                                accentColor = accentColor,
                                showDivider = false,
                                onCheckedChange = viewModel::setAllowParticipantControl,
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(8.dp)) }
                item {
                    DestructiveActionButton(
                        text = "Salir de la sala",
                        enabled = true,
                        onClick = { showLeaveConfirm = true },
                    )
                }
            }

            item { PreferenceHeader("SERVIDOR") }
            item {
                SettingsGroupCard(accentColor = accentColor, modifier = Modifier.fillMaxWidth()) {
                    PreferenceRow(
                        icon = Icons.Outlined.SettingsInputAntenna,
                        title = "Relay del Modo Sala",
                        subtitle = serverUrl,
                        accentColor = accentColor,
                        showDivider = false,
                        onClick = { showServerUrlDialog = true },
                    )
                }
            }
            item {
                Text(
                    "El relay corre en un servicio gratuito. Si nadie lo usó en un rato, la primera " +
                        "conexión puede tardar hasta 50 segundos en despertar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (showServerUrlDialog) {
        RoomServerUrlDialog(
            currentUrl = serverUrl,
            onSave = {
                viewModel.setServerUrl(it)
                showServerUrlDialog = false
            },
            onReset = {
                viewModel.resetServerUrl()
                showServerUrlDialog = false
            },
            onDismiss = { showServerUrlDialog = false },
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Salir de la sala") },
            text = { Text("Te desconectas del modo sala. Puedes volver a crear o unirte a otra cuando quieras.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.leaveRoom()
                    showLeaveConfirm = false
                }) { Text("Salir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    state.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Modo Sala") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            }
        )
    }
}

@Composable
private fun ConnectionStatusLabel(socketState: RoomSocketState) {
    val (color, label) = when (socketState) {
        RoomSocketState.OPEN -> MaterialTheme.colorScheme.primary to "Conectado"
        RoomSocketState.CONNECTING -> Color(0xFFFFA726) to "Conectando…"
        RoomSocketState.DISCONNECTED -> MaterialTheme.colorScheme.error to "Desconectado"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun RoomChatPanel(
    messages: List<ChatMessagePayload>,
    myUserId: String?,
    accentColor: Color,
    onSend: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = Modifier.padding(16.dp)) {
        if (messages.isEmpty()) {
            Text(
                "Todavía no hay mensajes. Saluda 👋",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(messages, key = { "${it.userId}-${it.timestamp}-${it.message.hashCode()}" }) { message ->
                    ChatMessageBubble(
                        message = message,
                        isMine = message.userId == myUserId,
                        accentColor = accentColor,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 500) input = it },
                placeholder = { Text("Escribe un mensaje") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                val trimmed = input.trim()
                if (trimmed.isNotEmpty()) {
                    onSend(trimmed)
                    input = ""
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, "Enviar", tint = accentColor)
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(message: ChatMessagePayload, isMine: Boolean, accentColor: Color) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isMine) accentColor.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (!isMine) {
                Text(
                    message.username,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                )
            }
            Text(
                message.message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
@Composable
private fun RoomServerUrlDialog(
    currentUrl: String,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Relay del Modo Sala") },
        text = {
            Column {
                Text(
                    "Dirección del servidor WebSocket que conecta las salas. Solo cámbiala si estás " +
                        "corriendo tu propio relay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    label = { Text("wss://...") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("Restaurar") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}
