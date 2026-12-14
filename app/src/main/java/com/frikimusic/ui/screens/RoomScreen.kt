/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.frikimusic.data.model.Song
import com.frikimusic.data.model.artworkAtSize
import com.frikimusic.room.RoomConnectionStatus
import com.frikimusic.room.RoomPendingJoin
import com.frikimusic.room.RoomState
import com.frikimusic.room.RoomSuggestion
import com.frikimusic.room.RoomTrack
import com.frikimusic.room.RoomUser
import com.frikimusic.ui.viewmodel.RoomViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RoomScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: RoomViewModel = hiltViewModel(),
) {
    val state by viewModel.roomState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.status == RoomConnectionStatus.IN_ROOM) "Sala ${state.roomCode.orEmpty()}" else "Modo Sala") },
                navigationIcon = {
                    IconButton(onClick = {
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (state.status == RoomConnectionStatus.IN_ROOM) {
                        TextButton(onClick = {
                            viewModel.leaveRoom()
                            onBack()
                        }) {
                            Text("Salir", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (state.status) {
                RoomConnectionStatus.DISCONNECTED, RoomConnectionStatus.ERROR ->
                    RoomLandingContent(state = state, accentColor = accentColor, viewModel = viewModel)

                RoomConnectionStatus.CONNECTING, RoomConnectionStatus.WAITING_APPROVAL ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = accentColor)
                            Spacer(Modifier.height(12.dp))
                            Text("Conectando a la sala…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                RoomConnectionStatus.IN_ROOM ->
                    RoomLobbyContent(state = state, accentColor = accentColor, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RoomLandingContent(state: RoomState, accentColor: Color, viewModel: RoomViewModel) {
    var username by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(0) }  

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Icon(Icons.Default.Groups, contentDescription = null, tint = accentColor, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            "Escucha música en sala con amigos: la misma canción, al mismo tiempo, en todos los dispositivos.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))

        state.errorMessage?.let { error ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(error, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                    IconButton(onClick = viewModel::clearError) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        SegmentedButtonRow(mode = mode, onModeChange = { mode = it }, accentColor = accentColor)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Tu nombre") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        if (mode == 1) {
            OutlinedTextField(
                value = joinCode,
                onValueChange = { joinCode = it.uppercase().take(5) },
                label = { Text("Código de sala") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = {
                if (mode == 0) viewModel.createRoom(username) else viewModel.joinRoom(joinCode, username)
            },
            enabled = mode == 0 || joinCode.length >= 4,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(if (mode == 0) "Crear sala" else "Unirse a la sala")
        }
    }
}

@Composable
private fun SegmentedButtonRow(mode: Int, onModeChange: (Int) -> Unit, accentColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        listOf("Crear sala" to 0, "Unirse" to 1).forEach { (label, value) ->
            val selected = mode == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accentColor.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable { onModeChange(value) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun RoomLobbyContent(state: RoomState, accentColor: Color, viewModel: RoomViewModel) {
    var tab by remember { mutableStateOf(0) }
    val clipboard = LocalClipboardManager.current

    Column(Modifier.fillMaxSize()) {
         
        Surface(
            color = accentColor.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .clickable { state.roomCode?.let { clipboard.setText(AnnotatedString(it)) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Código de sala (toca para copiar)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        state.roomCode.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp,
                    )
                }
                Icon(Icons.Default.ContentCopy, contentDescription = "Copiar código", tint = accentColor)
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Sala") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Chat") })
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> RoomTab(state = state, accentColor = accentColor, viewModel = viewModel)
                1 -> ChatTab(state = state, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RoomTab(state: RoomState, accentColor: Color, viewModel: RoomViewModel) {
    var query by remember { mutableStateOf("") }
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        item {
            NowPlayingCard(state = state, accentColor = accentColor, onTogglePlayPause = viewModel::togglePlayPauseInRoom)
            Spacer(Modifier.height(16.dp))
        }

        if (state.isHost && state.pendingJoinRequests.isNotEmpty()) {
            item { SectionLabel("Pedidos para unirse") }
            items(state.pendingJoinRequests, key = { it.userId }) { pending ->
                PendingJoinRow(pending, onApprove = { viewModel.approveJoin(pending.userId) }, onReject = { viewModel.rejectJoin(pending.userId) })
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        if (state.isHost && state.pendingSuggestions.isNotEmpty()) {
            item { SectionLabel("Sugerencias de la sala") }
            items(state.pendingSuggestions, key = { it.suggestionId }) { suggestion ->
                SuggestionRow(
                    suggestion,
                    onApprove = { viewModel.approveSuggestion(suggestion.suggestionId) },
                    onReject = { viewModel.rejectSuggestion(suggestion.suggestionId) },
                )
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        item {
            SectionLabel("Buscar y ${if (state.canControl) "reproducir" else "sugerir"}")
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    viewModel.searchForRoom(it)
                },
                singleLine = true,
                placeholder = { Text("Buscar una canción…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(searchResults.take(8), key = { it.id }) { song ->
            SongPickRow(
                song = song,
                actionLabel = if (state.canControl) "Reproducir" else "Sugerir",
                onClick = {
                    if (state.canControl) viewModel.playTrackInRoom(song) else viewModel.suggestTrack(song)
                    query = ""
                    viewModel.clearSearch()
                },
            )
        }

        if (state.queue.isNotEmpty()) {
            item { Spacer(Modifier.height(8.dp)); SectionLabel("Cola de la sala") }
            items(state.queue, key = { it.id + it.videoId }) { track -> RoomTrackRow(track) }
        }

        item { Spacer(Modifier.height(16.dp)); SectionLabel("En la sala (${state.users.size})") }
        items(state.users, key = { it.userId }) { user ->
            UserRow(
                user = user,
                isSelf = user.userId == state.selfUserId,
                canManage = state.isHost && user.userId != state.selfUserId,
                onKick = { viewModel.kickUser(user.userId) },
                onMakeHost = { viewModel.transferHost(user.userId) },
            )
        }

        if (state.isHost) {
            item {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Dejar controlar a invitados", fontWeight = FontWeight.Medium)
                        Text(
                            "Si lo activas, cualquiera en la sala puede pausar, saltar o cambiar la canción.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.allowParticipantControl,
                        onCheckedChange = viewModel::setAllowParticipantControl,
                        colors = SwitchDefaults.colors(checkedThumbColor = accentColor),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        } else {
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun NowPlayingCard(state: RoomState, accentColor: Color, onTogglePlayPause: () -> Unit) {
    val track = state.currentTrack
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = track?.thumbnailUrl?.artworkAtSize(256),
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: "Nada sonando todavía",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track?.artist.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.canControl && track != null) {
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor),
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun PendingJoinRow(pending: RoomPendingJoin, onApprove: () -> Unit, onReject: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pending.username, modifier = Modifier.weight(1f))
        TextButton(onClick = onReject) { Text("Rechazar") }
        Spacer(Modifier.width(4.dp))
        Button(onClick = onApprove) { Text("Aceptar") }
    }
}

@Composable
private fun SuggestionRow(suggestion: RoomSuggestion, onApprove: () -> Unit, onReject: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(suggestion.track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                "sugerida por ${suggestion.fromUsername}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onReject) { Icon(Icons.Default.Close, contentDescription = "Rechazar") }
        IconButton(onClick = onApprove) { Icon(Icons.Default.Check, contentDescription = "Aceptar") }
    }
}

@Composable
private fun SongPickRow(song: Song, actionLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl.artworkAtSize(192),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun RoomTrackRow(track: RoomTrack) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun UserRow(user: RoomUser, isSelf: Boolean, canManage: Boolean, onKick: () -> Unit, onMakeHost: () -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            user.username + if (isSelf) " (tú)" else "",
            modifier = Modifier.weight(1f),
            fontWeight = if (user.isHost) FontWeight.Bold else FontWeight.Normal,
        )
        if (user.isHost) {
            Icon(Icons.Default.Star, contentDescription = "Anfitrión", tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
        }
        if (!user.isConnected) {
            Spacer(Modifier.width(6.dp))
            Text("desconectado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (canManage) {
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opciones")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("Hacer anfitrión") }, onClick = { showMenu = false; onMakeHost() })
                    DropdownMenuItem(text = { Text("Expulsar") }, onClick = { showMenu = false; onKick() })
                }
            }
        }
    }
}

@Composable
private fun ChatTab(state: RoomState, viewModel: RoomViewModel) {
    var message by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            reverseLayout = true,
        ) {
            items(state.chat.asReversed()) { chatMessage ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = if (chatMessage.isMine) Alignment.End else Alignment.Start,
                ) {
                    if (!chatMessage.isMine) {
                        Text(chatMessage.username, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        color = if (chatMessage.isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(chatMessage.message, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                placeholder = { Text("Escribe algo…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                if (message.isNotBlank()) {
                    viewModel.sendChat(message)
                    message = ""
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
            }
        }
    }
}
