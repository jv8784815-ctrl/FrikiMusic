package com.frikimusic.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.frikimusic.ui.components.avatarShapeBounce
import com.frikimusic.ui.components.avatarShapeFor
import com.frikimusic.ui.components.AvatarShapePicker
import androidx.compose.ui.graphics.Shape
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.social.FrikiSocialProfile
import com.frikimusic.data.social.SocialFriendRequest
import com.frikimusic.data.social.SocialPerson
import com.frikimusic.data.social.SocialPlaylist
import com.frikimusic.data.social.SocialPlaylistTrack
import com.frikimusic.data.social.SocialProfileTrack
import com.frikimusic.ui.components.LocalBottomBarInset
import com.frikimusic.ui.viewmodel.FrikiSocialUiState
import com.frikimusic.ui.viewmodel.FrikiSocialViewModel
import com.frikimusic.ui.viewmodel.SocialTab
import kotlinx.coroutines.delay

private val LiveGreen = Color(0xFF3DDC84)

private fun Color.onColor(): Color = if (luminance() > 0.5f) Color.Black else Color.White

// ───────────────────────────── Pantalla principal ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrikiSocialScreen(
    accentColor: Color,
    viewModel: FrikiSocialViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.frikimusic.util.CrashReporter.markSocialOpen(appContext, true)
        onDispose { com.frikimusic.util.CrashReporter.markSocialOpen(appContext, false) }
    }
    var search by remember { mutableStateOf("") }
    var showShareDialog by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var selectedLocalPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    val invitedFriends = remember { mutableStateListOf<String>() }

    LaunchedEffect(search, state.session) {
        if (state.session == null) return@LaunchedEffect
        delay(280)
        viewModel.searchProfiles(search)
    }
    LaunchedEffect(state.activeConversationId) {
        if (state.activeConversationId == null) return@LaunchedEffect
        viewModel.refreshMessages()
        while (true) {
            delay(3_000)
            viewModel.refreshMessages()
        }
    }

    val inDetail = state.session != null &&
        (state.activeChatFriend != null || state.viewingPlaylist != null || state.viewingProfile != null)

    Column(Modifier.fillMaxSize().background(settingsBackgroundBrush(accentColor))) {
        if (!inDetail) {
            SocialHeader(onSignOut = if (state.session != null) ({ showSignOutConfirm = true }) else null)
        }

        state.error?.let { InlineNotice(it, isError = true) }
        state.notice?.let { InlineNotice(it, isError = false) }

        if (state.session == null) {
            FrikiSocialAccessGate(
                state = state,
                busy = state.busy,
                accentColor = accentColor,
                onCreate = viewModel::createAccount,
                onSignIn = viewModel::signIn,
            )
        } else {
            val viewingProfile = state.viewingProfile
            val viewingPlaylist = state.viewingPlaylist
            if (state.activeChatFriend != null) {
                DirectChatView(
                    state = state,
                    onBack = viewModel::closeChat,
                    onSend = viewModel::sendMessage,
                    accentColor = accentColor,
                )
            } else if (viewingPlaylist != null) {
                SocialPlaylistDetailView(
                    playlist = viewingPlaylist,
                    tracks = state.playlistTracks,
                    localPlaylists = state.localPlaylists,
                    onBack = viewModel::closePlaylist,
                    onAddTracks = { showAddTracksDialog = true },
                    accentColor = accentColor,
                )
            } else if (viewingProfile != null) {
                val friend = state.friends.firstOrNull { it.userId == viewingProfile.userId }
                SocialProfileDetailView(
                    profile = viewingProfile,
                    friend = friend,
                    isCreator = state.session?.profile?.accountTitle == "creator",
                    onBack = viewModel::closeProfile,
                    onMessage = friend?.let { f -> { viewModel.openChat(f); Unit } },
                    onSetOwnerTitle = viewModel::setOwnerTitle,
                    accentColor = accentColor,
                )
            } else {
                SocialTabBar(
                    selected = state.selectedTab,
                    onSelect = viewModel::selectTab,
                    accentColor = accentColor,
                    pendingRequests = state.requests.count { it.direction == "incoming" },
                )
                when (state.selectedTab) {
                    SocialTab.ACTIVITY -> ActivityTab(state, viewModel, accentColor) { showProfileEditor = true }
                    SocialTab.FRIENDS -> FriendsTab(
                        state = state,
                        query = search,
                        onQueryChange = { search = it },
                        viewModel = viewModel,
                        accentColor = accentColor,
                        isCreator = state.session?.profile?.accountTitle == "creator",
                    )
                    SocialTab.CHATS -> ChatsTab(state, viewModel, accentColor)
                    SocialTab.PLAYLISTS -> PlaylistsTab(
                        state = state,
                        viewModel = viewModel,
                        onSharePlaylist = { showShareDialog = true },
                        accentColor = accentColor,
                    )
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Cerrar sesión") },
            text = { Text("Tendrás que volver a escribir tu contraseña de Friki Auth para entrar de nuevo.") },
            confirmButton = {
                TextButton(onClick = { showSignOutConfirm = false; viewModel.signOut() }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancelar") } },
        )
    }

    if (showShareDialog && state.session != null) {
        ShareLocalPlaylistDialog(
            playlists = state.localPlaylists,
            friends = state.friends,
            selectedPlaylist = selectedLocalPlaylist,
            invitedFriends = invitedFriends,
            busy = state.busy,
            accentColor = accentColor,
            onSelectPlaylist = { selectedLocalPlaylist = it; invitedFriends.clear() },
            onResetSelection = { selectedLocalPlaylist = null; invitedFriends.clear() },
            onToggleFriend = { id -> if (id in invitedFriends) invitedFriends.remove(id) else invitedFriends.add(id) },
            onShare = {
                selectedLocalPlaylist?.let { playlist ->
                    viewModel.shareLocalPlaylist(playlist.id, invitedFriends.toList())
                    showShareDialog = false
                    selectedLocalPlaylist = null
                }
            },
            onDismiss = { showShareDialog = false; selectedLocalPlaylist = null; invitedFriends.clear() },
        )
    }

    val addTarget = state.viewingPlaylist
    if (showAddTracksDialog && addTarget != null) {
        AddLocalTracksDialog(
            playlists = state.localPlaylists,
            accentColor = accentColor,
            onSelect = { localId ->
                viewModel.addLocalPlaylistToShared(addTarget.playlistId, localId)
                showAddTracksDialog = false
            },
            onDismiss = { showAddTracksDialog = false },
        )
    }

    if (showProfileEditor && state.session != null) {
        ProfileEditDialog(
            state = state,
            viewModel = viewModel,
            accentColor = accentColor,
            onDismiss = { showProfileEditor = false },
        )
    }
}

@Composable
private fun SocialHeader(onSignOut: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Social", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Amistades, actividad y música compartida",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onSignOut != null) {
            IconButton(onClick = onSignOut) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión social")
            }
        }
    }
}

@Composable
private fun SocialTabBar(
    selected: SocialTab,
    onSelect: (SocialTab) -> Unit,
    accentColor: Color,
    pendingRequests: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SocialTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val container by animateColorAsState(
                if (isSelected) accentColor.copy(alpha = 0.2f) else Color.Transparent,
                label = "socialTabBg",
            )
            val content by animateColorAsState(
                if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "socialTabFg",
            )
            val icon: ImageVector = when (tab) {
                SocialTab.ACTIVITY -> Icons.Default.GraphicEq
                SocialTab.FRIENDS -> Icons.Default.People
                SocialTab.CHATS -> Icons.Default.ChatBubble
                SocialTab.PLAYLISTS -> Icons.AutoMirrored.Filled.QueueMusic
            }
            val label = when (tab) {
                SocialTab.ACTIVITY -> "Actividad"
                SocialTab.FRIENDS -> "Amigos"
                SocialTab.CHATS -> "Chats"
                SocialTab.PLAYLISTS -> "Playlists"
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(container)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (tab == SocialTab.FRIENDS && pendingRequests > 0) {
                    BadgedBox(badge = { Badge { Text(pendingRequests.toString()) } }) {
                        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                    }
                } else {
                    Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = content,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

// ───────────────────────────── Acceso (crear cuenta / entrar) ─────────────────────────────

@Composable
private fun FrikiSocialAccessGate(
    state: FrikiSocialUiState,
    busy: Boolean,
    accentColor: Color,
    onCreate: (String, String) -> Unit,
    onSignIn: (String) -> Unit,
) {
    var createMode by remember(state.hasFrikiAccount) { mutableStateOf(!state.hasFrikiAccount) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp + LocalBottomBarInset.current),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .shadow(16.dp, CircleShape, ambientColor = accentColor, spotColor = accentColor)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accentColor, accentColor.copy(alpha = 0.55f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = accentColor.onColor(), modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                if (createMode) "Activa Friki Auth" else "Entra a Friki Auth",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.localName.isBlank()) "No encontramos el nombre guardado en este dispositivo." else "Tu perfil será «${state.localName}». No tienes que escribirlo de nuevo.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            if (createMode) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GateFeature(Icons.Default.Headphones, "Mira qué escuchan tus amistades", accentColor)
                    GateFeature(Icons.Default.ChatBubble, "Chatea en privado con ellas", accentColor)
                    GateFeature(Icons.AutoMirrored.Filled.QueueMusic, "Crea playlists colaborativas", accentColor)
                }
            }
            Spacer(Modifier.height(22.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                label = { Text(if (createMode) "Crea una contraseña" else "Contraseña") },
                supportingText = if (createMode) ({ Text("10 caracteres o más. No se guarda ni se puede ver después.") }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Mostrar mientras escribes",
                        )
                    }
                },
            )
            if (createMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    label = { Text("Repite la contraseña") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (createMode) onCreate(password, confirmation) else onSignIn(password) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                enabled = !busy && state.localName.isNotBlank() && password.length >= 10 && (!createMode || confirmation.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (createMode) "Crear cuenta social" else "Entrar", fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = { createMode = !createMode; password = ""; confirmation = "" }) {
                Text(if (createMode) "Ya tengo una cuenta" else "Primera vez en Social")
            }
            Text(
                "Sin correo de recuperación, si olvidas la contraseña no podrás recuperar esta cuenta en otro dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun GateFeature(icon: ImageVector, text: String, accentColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

// ───────────────────────────── Pestaña Actividad (mi perfil) ─────────────────────────────

@Composable
private fun ActivityTab(
    state: FrikiSocialUiState,
    viewModel: FrikiSocialViewModel,
    accentColor: Color,
    onEditProfile: () -> Unit,
) {
    val own = state.session?.profile
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        if (own != null) {
            item {
                ProfileHero(
                    displayName = own.displayName,
                    username = own.username,
                    avatarUrl = own.avatarUrl,
                    accountTitle = own.accountTitle,
                    bio = own.bio.ifBlank { "Añade una descripción para que tus amistades te conozcan." },
                    accentColor = accentColor,
                    avatarShape = avatarShapeFor(state.avatarShape),
                    avatarBounceKey = state.avatarShape,
                    stats = listOf(
                        state.friends.size.toString() to "Amistades",
                        state.playlists.size.toString() to "Playlists",
                        own.favoriteTracks.size.toString() to "Favoritas",
                    ),
                ) {
                    FilledTonalButton(
                        onClick = onEditProfile,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Editar perfil", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Compartir mi actividad", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Tus amistades verán lo que escuchas ahora.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = own.shareActivity,
                            onCheckedChange = viewModel::setActivityPrivacy,
                            enabled = !state.busy,
                        )
                    }
                }
            }
            item { TopTracksSection("Tus 3 más escuchadas", own.topTracks, accentColor, "Se actualizan automáticamente con tus estadísticas.") }
            item { FavoriteTracksSection("Tus canciones favoritas", own.favoriteTracks, accentColor, "Elige canciones de tu lista Me gusta desde Editar perfil.") }
        }
        val listening = state.friends.filter { !it.title.isNullOrBlank() }
        item { SectionHeader("Lo que escuchan") }
        if (listening.isEmpty()) {
            item {
                EmptySocialState(
                    "Todavía no hay actividad",
                    "Cuando tus amistades compartan lo que escuchan, aparecerá aquí.",
                    Icons.Default.MusicNote,
                    accentColor,
                )
            }
        } else {
            items(listening, key = { it.userId }) { friend ->
                FriendActivityCard(friend = friend, accentColor = accentColor)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = horizontalPadding), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

// ───────────────────────────── Cabecera de perfil (foto en el centro) ─────────────────────────────

@Composable
private fun ProfileHero(
    displayName: String,
    username: String?,
    avatarUrl: String?,
    accountTitle: String,
    bio: String,
    accentColor: Color,
    stats: List<Pair<String, String>> = emptyList(),
    onBack: (() -> Unit)? = null,
    avatarShape: Shape = CircleShape,
    avatarBounceKey: String = "",
    actions: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val background = MaterialTheme.colorScheme.background
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth()) {
            // Portada: la propia foto desenfocada (Android 12+) o un degradado del color de acento.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.55f), accentColor.copy(alpha = 0.2f)))),
            ) {
                if (!avatarUrl.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().blur(32.dp).alpha(0.75f),
                        contentScale = ContentScale.Crop,
                    )
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, background))))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 100.dp)
                    .avatarShapeBounce(avatarBounceKey)
                    .shadow(14.dp, avatarShape, clip = false, ambientColor = accentColor, spotColor = accentColor)
                    .clip(avatarShape)
                    .background(background)
                    .padding(5.dp),
            ) {
                ProfileAvatar(displayName, avatarUrl, accentColor, 108.dp, shape = avatarShape)
            }
            if (onBack != null) {
                FilledTonalIconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = background.copy(alpha = 0.6f)),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            displayName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (accountTitle == "creator" || accountTitle == "owner") {
            Spacer(Modifier.height(6.dp))
            ProfileTitleBadge(accountTitle)
        }
        username?.let {
            Spacer(Modifier.height(4.dp))
            Text("@$it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (bio.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                bio,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        if (stats.isNotEmpty()) {
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                stats.forEach { (value, label) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (actions != null) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { actions() }
        }
    }
}

@Composable
private fun ProfileTitleBadge(title: String, compact: Boolean = false) {
    if (compact && title != "creator" && title != "owner") return
    val label = when (title) {
        "creator" -> "👑 Creador 👑"
        "owner" -> "👑 Owner 👑"
        else -> "Usuario"
    }
    val tint = when (title) {
        "creator" -> Color(0xFFFFC857)
        "owner" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = tint.copy(alpha = 0.14f), shape = RoundedCornerShape(20.dp)) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

// ───────────────────────────── Canciones del perfil ─────────────────────────────

@Composable
private fun TopTracksSection(
    title: String,
    tracks: List<SocialProfileTrack>,
    accentColor: Color,
    emptyMessage: String,
    inset: Dp = 16.dp,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title, horizontalPadding = inset)
        if (tracks.isEmpty()) {
            EmptyHint(emptyMessage, inset)
        } else {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = inset),
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    tracks.forEachIndexed { index, track ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (index == 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(28.dp),
                            )
                            ProfileArtwork(track.artworkUrl, accentColor, 48.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            track.playCount?.let { count ->
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(count.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accentColor)
                                    Text("reprod.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteTracksSection(title: String, tracks: List<SocialProfileTrack>, accentColor: Color, emptyMessage: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title)
        if (tracks.isEmpty()) {
            EmptyHint(emptyMessage)
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(tracks, key = { it.songId }) { track -> ProfileTrackTile(track, accentColor) }
            }
        }
    }
}

@Composable
private fun ProfileTrackTile(track: SocialProfileTrack, accentColor: Color, onRemove: (() -> Unit)? = null) {
    Column(Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box {
            ProfileArtwork(track.artworkUrl, accentColor, 132.dp, corner = 16.dp)
            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Close, contentDescription = "Quitar", tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        Text(
            track.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun AddFavoriteTile(accentColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = 0.10f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
            Text("Añadir", style = MaterialTheme.typography.labelMedium, color = accentColor)
        }
    }
}

@Composable
private fun EmptyHint(text: String, inset: Dp = 16.dp) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = inset),
    ) {
        Text(
            text,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ───────────────────────────── Editar perfil ─────────────────────────────

@Composable
private fun ProfileEditDialog(
    state: FrikiSocialUiState,
    viewModel: FrikiSocialViewModel,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val profile = state.session?.profile ?: return
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    val favoriteIds = remember(profile.favoriteTracks) {
        mutableStateListOf<String>().apply { addAll(profile.favoriteTracks.map { it.songId }) }
    }
    var showFavoritePicker by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.updateProfileAvatar(uri)
    }
    val pickPhoto = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val onlineLiked = state.likedSongs.filter { it.localUri == null && it.thumbnailUrl.startsWith("https://") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                    Text("Editar perfil", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item {
                        state.error?.let { InlineNotice(it, true) }
                        state.notice?.let { InlineNotice(it, false) }
                    }
                    item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            val editorShape = avatarShapeFor(state.avatarShape)
                            Box(Modifier.avatarShapeBounce(state.avatarShape).size(128.dp)) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clip(editorShape)
                                        .clickable(enabled = !state.busy) { pickPhoto() },
                                ) {
                                    ProfileAvatar(profile.displayName, profile.avatarUrl, accentColor, 128.dp, shape = editorShape)
                                    if (state.busy) {
                                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Color.White)
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = accentColor,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !state.busy) { pickPhoto() },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.PhotoCamera, contentDescription = "Cambiar foto", tint = accentColor.onColor(), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Tu foto será visible para tus amistades.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item {
                        AvatarShapePicker(
                            selectedId = state.avatarShape,
                            accentColor = accentColor,
                            onSelect = viewModel::setAvatarShape,
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { if (it.length <= 240) bio = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            label = { Text("Descripción") },
                            placeholder = { Text("Cuéntales algo sobre ti") },
                            supportingText = { Text("${bio.length}/240") },
                            minLines = 3,
                            maxLines = 5,
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column {
                                Text("Canciones favoritas · ${favoriteIds.size}/6", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Elige canciones de tu lista Me gusta.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val savedTracks = profile.favoriteTracks.associateBy { it.songId }
                            val localTracks = onlineLiked.associateBy { it.id }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(favoriteIds.toList(), key = { it }) { songId ->
                                    val track = savedTracks[songId] ?: localTracks[songId]?.toSocialProfileTrack()
                                    if (track != null) ProfileTrackTile(track, accentColor) { favoriteIds.remove(songId) }
                                }
                                if (favoriteIds.size < 6) {
                                    item { AddFavoriteTile(accentColor) { showFavoritePicker = true } }
                                }
                            }
                        }
                    }
                    item {
                        TopTracksSection(
                            "Tus 3 más escuchadas",
                            profile.topTracks,
                            accentColor,
                            "Se actualizan automáticamente cuando FrikiMusic registra reproducciones.",
                            inset = 0.dp,
                        )
                    }
                }
                Button(
                    onClick = { viewModel.updateProfile(bio, favoriteIds.toList(), onSuccess = onDismiss) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp).height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
                ) { Text(if (state.busy) "Guardando…" else "Guardar perfil", fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    if (showFavoritePicker) {
        FavoriteSongsPickerDialog(
            songs = onlineLiked,
            selectedIds = favoriteIds,
            accentColor = accentColor,
            onDismiss = { showFavoritePicker = false },
        )
    }
}

@Composable
private fun FavoriteSongsPickerDialog(
    songs: List<com.frikimusic.data.model.Song>,
    selectedIds: MutableList<String>,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Elige tus favoritas · ${selectedIds.size}/6") },
        text = {
            if (songs.isEmpty()) {
                Text("Primero añade canciones a Me gusta. Solo se muestran canciones con portada en línea.")
            } else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(songs.distinctBy { it.id }, key = { it.id }) { song ->
                    val checked = song.id in selectedIds
                    ListItem(
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                            if (checked) selectedIds.remove(song.id)
                            else if (selectedIds.size < 6) selectedIds.add(song.id)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { ProfileArtwork(song.thumbnailUrl, accentColor, 46.dp) },
                        trailingContent = {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { value ->
                                    if (!value) selectedIds.remove(song.id)
                                    else if (selectedIds.size < 6) selectedIds.add(song.id)
                                },
                                enabled = checked || selectedIds.size < 6,
                            )
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } },
    )
}

private fun com.frikimusic.data.model.Song.toSocialProfileTrack() = SocialProfileTrack(
    songId = id,
    title = title,
    artist = artist,
    album = album,
    artworkUrl = thumbnailUrl,
    durationMs = durationSeconds.coerceAtLeast(0).toLong() * 1000L,
)

// ───────────────────────────── Perfil de otra persona ─────────────────────────────

@Composable
private fun SocialProfileDetailView(
    profile: FrikiSocialProfile,
    friend: SocialPerson?,
    isCreator: Boolean,
    onBack: () -> Unit,
    onMessage: (() -> Unit)?,
    onSetOwnerTitle: (String, Boolean) -> Unit,
    accentColor: Color,
) {
    var showOwnerConfirm by remember(profile.accountTitle) { mutableStateOf(false) }
    val assigningOwner = profile.accountTitle != "owner"
    val showOwnerAction = isCreator && profile.accountTitle != "creator"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            ProfileHero(
                displayName = profile.displayName,
                username = profile.username,
                avatarUrl = profile.avatarUrl,
                accountTitle = profile.accountTitle,
                bio = profile.bio.ifBlank { "Todavía no añadió una descripción." },
                accentColor = accentColor,
                avatarShape = avatarShapeFor(profile.avatarShape.orEmpty()),
                stats = buildList {
                    add(profile.friendCount.toString() to "Amistades")
                    add(profile.playlistCount.toString() to "Playlists")
                    add(profile.favoriteTracks.size.toString() to "Favoritas")
                    if (profile.mutualFriends > 0) add(profile.mutualFriends.toString() to "En común")
                },
                onBack = onBack,
                actions = if (onMessage != null || showOwnerAction) {
                    {
                        if (onMessage != null) {
                            Button(
                                onClick = onMessage,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
                            ) {
                                Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Enviar mensaje", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (showOwnerAction) {
                            OutlinedButton(
                                onClick = { showOwnerConfirm = true },
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) { Text(if (assigningOwner) "Asignar título Owner" else "Devolver título Usuario") }
                        }
                    }
                } else null,
            )
        }
        if (friend != null && !friend.title.isNullOrBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(if (friend.isPlaying) "Escuchando ahora" else "Última canción")
                    FriendActivityCard(friend = friend, accentColor = accentColor, showOwner = false)
                }
            }
        }
        item { TopTracksSection("3 más escuchadas", profile.topTracks, accentColor, "Todavía no hay estadísticas de reproducción.") }
        item { FavoriteTracksSection("Canciones favoritas", profile.favoriteTracks, accentColor, "Todavía no añadió canciones favoritas.") }
    }

    if (showOwnerConfirm) {
        OwnerTitleDialog(
            name = profile.displayName,
            assigning = assigningOwner,
            onConfirm = { showOwnerConfirm = false; onSetOwnerTitle(profile.userId, assigningOwner) },
            onDismiss = { showOwnerConfirm = false },
        )
    }
}

@Composable
private fun OwnerTitleDialog(name: String, assigning: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (assigning) "Asignar Owner" else "Quitar Owner") },
        text = {
            Text(
                if (assigning) "$name aparecerá con el título 👑 Owner 👑."
                else "$name volverá a tener el título Usuario.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(if (assigning) "Asignar título" else "Quitar título") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ───────────────────────────── Amigos ─────────────────────────────

@Composable
private fun FriendsTab(
    state: FrikiSocialUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    viewModel: FrikiSocialViewModel,
    accentColor: Color,
    isCreator: Boolean,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Buscar personas por nombre") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) ({
                    IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda") }
                }) else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
        }
        if (state.requests.isNotEmpty()) {
            item { FriendsSectionLabel("Solicitudes · ${state.requests.size}") }
            items(state.requests, key = { it.requestId }) { request ->
                FriendRequestRow(request, viewModel, accentColor)
            }
        }
        if (state.searchResults.isNotEmpty()) {
            item { FriendsSectionLabel("Resultados") }
            items(state.searchResults, key = { it.userId }) { person ->
                SearchPersonRow(person, viewModel, accentColor, isCreator)
            }
        }
        item { FriendsSectionLabel("Tus amistades · ${state.friends.size}") }
        if (state.friends.isEmpty()) {
            item {
                EmptySocialState(
                    "Tu lista está vacía",
                    "Busca personas por su nombre para enviarles una solicitud.",
                    Icons.Default.PersonAdd,
                    accentColor,
                )
            }
        } else {
            items(state.friends, key = { it.userId }) { friend ->
                FriendRow(friend, state.busy, viewModel, accentColor)
            }
        }
    }
}

@Composable
private fun FriendsSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun PersonRow(
    name: String,
    subtitle: String,
    accountTitle: String,
    avatarUrl: String?,
    accentColor: Color,
    avatarShape: String? = null,
    live: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ProfileAvatar(name, avatarUrl, accentColor, 52.dp, shapeId = avatarShape)
            if (live) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(LiveGreen),
                )
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                ProfileTitleBadge(accountTitle, compact = true)
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (live) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

private fun SocialPerson.presenceLine(): String =
    if (isPlaying && !title.isNullOrBlank()) "♪ $title" + (artist?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
    else username?.let { "@$it" } ?: "Amistad de FrikiMusic"

@Composable
private fun FriendRow(friend: SocialPerson, busy: Boolean, viewModel: FrikiSocialViewModel, accentColor: Color) {
    var confirmRemove by remember(friend.userId) { mutableStateOf(false) }
    var menuOpen by remember(friend.userId) { mutableStateOf(false) }
    PersonRow(
        name = friend.displayName,
        subtitle = friend.presenceLine(),
        accountTitle = friend.accountTitle,
        avatarUrl = friend.avatarUrl,
        avatarShape = friend.avatarShape,
        accentColor = accentColor,
        live = friend.isPlaying,
        onClick = if (busy) null else ({ viewModel.openProfile(friend.userId) }),
    ) {
        IconButton(onClick = { viewModel.openChat(friend) }, enabled = !busy) {
            Icon(Icons.Default.ChatBubble, contentDescription = "Abrir chat", tint = accentColor, modifier = Modifier.size(22.dp))
        }
        Box {
            IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                Icon(Icons.Default.MoreVert, contentDescription = "Más opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Ver perfil") },
                    onClick = { menuOpen = false; viewModel.openProfile(friend.userId) },
                )
                DropdownMenuItem(
                    text = { Text("Eliminar amistad", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; confirmRemove = true },
                )
            }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Eliminar amistad") },
            text = { Text("¿Quieres eliminar a ${friend.displayName} de tus amistades?") },
            confirmButton = {
                TextButton(
                    onClick = { confirmRemove = false; viewModel.removeFriend(friend.userId) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun FriendRequestRow(request: SocialFriendRequest, viewModel: FrikiSocialViewModel, accentColor: Color) {
    val incoming = request.direction == "incoming"
    PersonRow(
        name = request.displayName,
        subtitle = if (incoming) "Te envió una solicitud" else "Solicitud enviada",
        accountTitle = request.accountTitle,
        avatarUrl = request.avatarUrl,
        avatarShape = request.avatarShape,
        accentColor = accentColor,
    ) {
        if (incoming) {
            FilledTonalButton(
                onClick = { viewModel.respondToRequest(request.requestId, true) },
                contentPadding = PaddingValues(horizontal = 14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Aceptar")
            }
            IconButton(onClick = { viewModel.respondToRequest(request.requestId, false) }) {
                Icon(Icons.Default.Close, contentDescription = "Rechazar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text("Pendiente", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

@Composable
private fun SearchPersonRow(person: SocialPerson, viewModel: FrikiSocialViewModel, accentColor: Color, isCreator: Boolean) {
    var showOwnerConfirm by remember(person.accountTitle) { mutableStateOf(false) }
    val assigningOwner = person.accountTitle != "owner"
    PersonRow(
        name = person.displayName,
        subtitle = person.username?.let { "@$it" } ?: "Usuario de FrikiMusic",
        accountTitle = person.accountTitle,
        avatarUrl = person.avatarUrl,
        avatarShape = person.avatarShape,
        accentColor = accentColor,
    ) {
        if (isCreator && person.accountTitle != "creator") {
            TextButton(onClick = { showOwnerConfirm = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(if (assigningOwner) "Dar Owner" else "Quitar", style = MaterialTheme.typography.labelMedium)
            }
        }
        when {
            person.isFriend -> Text("Amistad", color = accentColor, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
            person.requestStatus == "pending" -> Text("Pendiente", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
            else -> FilledTonalIconButton(
                onClick = { viewModel.sendFriendRequest(person.userId) },
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = accentColor.copy(alpha = 0.18f), contentColor = accentColor),
            ) { Icon(Icons.Default.PersonAdd, contentDescription = "Enviar solicitud") }
        }
    }
    if (showOwnerConfirm) {
        OwnerTitleDialog(
            name = person.displayName,
            assigning = assigningOwner,
            onConfirm = { showOwnerConfirm = false; viewModel.setOwnerTitle(person.userId, assigningOwner) },
            onDismiss = { showOwnerConfirm = false },
        )
    }
}

// ───────────────────────────── Chats ─────────────────────────────

@Composable
private fun ChatsTab(state: FrikiSocialUiState, viewModel: FrikiSocialViewModel, accentColor: Color) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Mensajes privados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Conversaciones con tus amistades de FrikiMusic.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (state.friends.isEmpty()) {
            item {
                EmptySocialState(
                    "Aún no tienes chats",
                    "Agrega amistades para comenzar una conversación.",
                    Icons.Default.Groups,
                    accentColor,
                )
            }
        } else {
            items(state.friends, key = { it.userId }) { friend ->
                PersonRow(
                    name = friend.displayName,
                    subtitle = friend.presenceLine(),
                    accountTitle = friend.accountTitle,
                    avatarUrl = friend.avatarUrl,
                    avatarShape = friend.avatarShape,
                    accentColor = accentColor,
                    live = friend.isPlaying,
                    onClick = { viewModel.openChat(friend) },
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Abrir chat",
                        tint = accentColor,
                        modifier = Modifier.padding(end = 10.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

private fun formatMessageTime(iso: String): String = runCatching {
    java.time.OffsetDateTime.parse(iso)
        .atZoneSameInstant(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
}.getOrElse { iso.substringAfter('T').take(5) }

@Composable
private fun DirectChatView(
    state: FrikiSocialUiState,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    accentColor: Color,
) {
    val friend = state.activeChatFriend ?: return
    val myUserId = state.session?.profile?.userId
    var message by remember(state.activeConversationId) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val onAccent = accentColor.onColor()
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bottomInset = if (imeVisible) 0.dp else LocalBottomBarInset.current

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                Box {
                    ProfileAvatar(friend.displayName, friend.avatarUrl, accentColor, 42.dp, shapeId = friend.avatarShape)
                    if (friend.isPlaying) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(LiveGreen),
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(friend.displayName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (friend.isPlaying && !friend.title.isNullOrBlank()) "Escuchando ${friend.title}" else "Chat privado",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (friend.isPlaying) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.messages.isEmpty()) {
                item {
                    EmptySocialState(
                        "Inicia la conversación",
                        "Los mensajes solo los ven tú y ${friend.displayName}.",
                        Icons.AutoMirrored.Filled.Send,
                        accentColor,
                    )
                }
            }
            items(state.messages, key = { it.id }) { item ->
                val mine = item.senderId == myUserId
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Surface(
                        color = if (mine) accentColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (mine) 20.dp else 6.dp,
                            bottomEnd = if (mine) 6.dp else 20.dp,
                        ),
                    ) {
                        Column(Modifier.widthIn(max = 300.dp).padding(horizontal = 14.dp, vertical = 9.dp)) {
                            val deleted = item.deletedAt != null
                            Text(
                                if (deleted) "Mensaje eliminado" else item.body,
                                color = if (mine) onAccent else MaterialTheme.colorScheme.onSurface,
                                fontStyle = if (deleted) androidx.compose.ui.text.font.FontStyle.Italic else null,
                            )
                            Text(
                                formatMessageTime(item.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mine) onAccent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.End),
                            )
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = bottomInset).imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = message,
                onValueChange = { if (it.length <= 2000) message = it },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(26.dp),
                placeholder = { Text("Escribe un mensaje") },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
            FilledIconButton(
                onClick = { if (message.isNotBlank()) { onSend(message); message = "" } },
                enabled = message.isNotBlank() && !state.busy,
                modifier = Modifier.size(52.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor, contentColor = onAccent),
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar") }
        }
    }
}

// ───────────────────────────── Playlists colaborativas ─────────────────────────────

private fun roleLabel(role: String): String = when (role) {
    "owner" -> "Tuya"
    "editor" -> "Editor"
    else -> "Lectura"
}

@Composable
private fun PlaylistsTab(
    state: FrikiSocialUiState,
    viewModel: FrikiSocialViewModel,
    onSharePlaylist: () -> Unit,
    accentColor: Color,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Playlists compartidas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Colabora con las personas que agregaste.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onSharePlaylist,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = accentColor.copy(alpha = 0.18f), contentColor = accentColor),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Compartir")
                }
            }
        }
        if (state.playlists.isEmpty()) {
            item {
                EmptySocialState(
                    "Todavía no hay playlists",
                    "Comparte una playlist local para invitar a tus amistades.",
                    Icons.AutoMirrored.Filled.QueueMusic,
                    accentColor,
                )
            }
        } else {
            items(state.playlists, key = { it.playlistId }) { playlist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { viewModel.openPlaylist(playlist) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileArtwork(playlist.artworkUrl, accentColor, 60.dp, corner = 14.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(playlist.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${playlist.trackCount} canciones · ${playlist.ownerName ?: "FrikiMusic"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    RoleChip(playlist.role, accentColor)
                }
            }
        }
    }
}

@Composable
private fun RoleChip(role: String, accentColor: Color) {
    val highlighted = role == "owner"
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlighted) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            roleLabel(role),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SocialPlaylistDetailView(
    playlist: SocialPlaylist,
    tracks: List<SocialPlaylistTrack>,
    localPlaylists: List<LocalPlaylist>,
    onBack: () -> Unit,
    onAddTracks: () -> Unit,
    accentColor: Color,
) {
    val background = MaterialTheme.colorScheme.background
    val canEdit = playlist.role in setOf("owner", "editor")
    val totalMs = tracks.sumOf { it.durationMs ?: 0L }
    val summary = buildString {
        append("${tracks.size} canciones")
        if (totalMs > 0) append(" · ${formatTotalDuration(totalMs)}")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarInset.current),
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 56.dp, start = 24.dp, end = 24.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.shadow(20.dp, RoundedCornerShape(24.dp), ambientColor = accentColor, spotColor = accentColor)) {
                        ProfileArtwork(playlist.artworkUrl ?: tracks.firstOrNull()?.artworkUrl, accentColor, 190.dp, corner = 24.dp)
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        playlist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Por ${playlist.ownerName ?: "FrikiMusic"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoleChip(playlist.role, accentColor)
                        Text(summary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!playlist.description.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            playlist.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (canEdit) {
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onAddTracks,
                            enabled = localPlaylists.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Añadir canciones", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = background.copy(alpha = 0.6f)),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            }
        }
        if (tracks.isEmpty()) {
            item {
                EmptySocialState(
                    "Playlist vacía",
                    "Añade canciones de una playlist local.",
                    Icons.Default.MusicNote,
                    accentColor,
                )
            }
        } else {
            itemsIndexed(tracks, key = { _, track -> track.trackId }) { index, track ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(28.dp),
                    )
                    ProfileArtwork(track.artworkUrl, accentColor, 48.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    track.durationMs?.let {
                        Text(formatTrackDuration(it), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareLocalPlaylistDialog(
    playlists: List<LocalPlaylist>,
    friends: List<SocialPerson>,
    selectedPlaylist: LocalPlaylist?,
    invitedFriends: List<String>,
    busy: Boolean,
    accentColor: Color,
    onSelectPlaylist: (LocalPlaylist) -> Unit,
    onResetSelection: () -> Unit,
    onToggleFriend: (String) -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (selectedPlaylist == null) "Elige una playlist" else "Invita a tus amistades") },
        text = {
            Column(Modifier.heightIn(max = 440.dp)) {
                if (selectedPlaylist == null) {
                    if (playlists.isEmpty()) Text("No hay playlists locales para compartir.")
                    else LazyColumn {
                        items(playlists, key = { it.id }) { playlist ->
                            ListItem(
                                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onSelectPlaylist(playlist) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text("${playlist.songs.size} canciones") },
                                leadingContent = { ProfileArtwork(playlist.songs.firstOrNull()?.thumbnailUrl, accentColor, 46.dp) },
                            )
                        }
                    }
                } else {
                    Text("${selectedPlaylist.name} se guardará como playlist colaborativa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (friends.isEmpty()) Text("Agrega amistades primero para compartir playlists.")
                    else LazyColumn {
                        items(friends, key = { it.userId }) { friend ->
                            val checked = friend.userId in invitedFriends
                            ListItem(
                                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onToggleFriend(friend.userId) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(friend.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(friend.username?.let { "@$it" } ?: "Amistad") },
                                leadingContent = { ProfileAvatar(friend.displayName, friend.avatarUrl, accentColor, 44.dp, shapeId = friend.avatarShape) },
                                trailingContent = { Checkbox(checked = checked, onCheckedChange = { onToggleFriend(friend.userId) }) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedPlaylist != null) TextButton(onClick = onShare, enabled = invitedFriends.isNotEmpty() && !busy) {
                Text(if (busy) "Compartiendo…" else "Compartir")
            }
        },
        dismissButton = {
            Row {
                if (selectedPlaylist != null) TextButton(onClick = onResetSelection) { Text("Cambiar playlist") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

@Composable
private fun AddLocalTracksDialog(
    playlists: List<LocalPlaylist>,
    accentColor: Color,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Añadir canciones") },
        text = {
            if (playlists.isEmpty()) Text("No hay playlists locales.")
            else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(playlists, key = { it.id }) { playlist ->
                    ListItem(
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onSelect(playlist.id) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("${playlist.songs.size} canciones") },
                        leadingContent = { ProfileArtwork(playlist.songs.firstOrNull()?.thumbnailUrl, accentColor, 46.dp) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ───────────────────────────── Actividad de amistades ─────────────────────────────

@Composable
private fun FriendActivityCard(friend: SocialPerson, accentColor: Color, showOwner: Boolean = true) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ProfileArtwork(friend.artworkUrl, accentColor, 64.dp, corner = 14.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showOwner) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileAvatar(friend.displayName, friend.avatarUrl, accentColor, 20.dp, shapeId = friend.avatarShape)
                        Text(
                            friend.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ProfileTitleBadge(friend.accountTitle, compact = true)
                    }
                }
                Text(friend.title.orEmpty(), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    friend.artist.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (friend.isPlaying) {
                EqualizerBars(LiveGreen, Modifier.padding(end = 6.dp))
            } else {
                Text("Hace poco", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EqualizerBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val first by transition.animateFloat(
        initialValue = 0.2f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "bar1",
    )
    val second by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(430, easing = LinearEasing), RepeatMode.Reverse), label = "bar2",
    )
    val third by transition.animateFloat(
        initialValue = 0.2f, targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(610, easing = LinearEasing), RepeatMode.Reverse), label = "bar3",
    )
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(first, second, third).forEach { fraction ->
            Box(Modifier.width(4.dp).fillMaxHeight(fraction).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

// ───────────────────────────── Piezas compartidas ─────────────────────────────

@Composable
private fun ProfileAvatar(
    name: String,
    imageUrl: String?,
    accentColor: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    shapeId: String? = null,
) {
    val clipShape = if (shapeId != null) avatarShapeFor(shapeId) else shape
    Box(
        modifier = modifier
            .size(size)
            .clip(clipShape)
            .background(Brush.linearGradient(listOf(accentColor.copy(alpha = 0.45f), accentColor.copy(alpha = 0.15f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(model = imageUrl, contentDescription = name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(
                name.trim().take(1).uppercase().ifBlank { "F" },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}

@Composable
private fun ProfileArtwork(url: String?, accentColor: Color, size: Dp = 44.dp, corner: Dp = 10.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(corner)).background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = accentColor, modifier = Modifier.size(size * 0.45f))
        }
    }
}

@Composable
private fun EmptySocialState(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.height(14.dp))
        Text(title, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InlineNotice(text: String, isError: Boolean) {
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isError) Icons.Default.ErrorOutline else Icons.Default.Info,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(text, color = content, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatTrackDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000L).coerceAtLeast(0L)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

private fun formatTotalDuration(durationMs: Long): String {
    val minutes = (durationMs / 60_000L).coerceAtLeast(0L)
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}

// ───────────────────────────── Ajustes de Friki Auth ─────────────────────────────

@Composable
private fun SecurePasswordField(value: String, onValueChange: (String) -> Unit, label: String) {
    var showValue by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (showValue) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showValue = !showValue }) {
                Icon(
                    if (showValue) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (showValue) "Ocultar contraseña" else "Mostrar contraseña escrita",
                )
            }
        },
    )
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrikiAuthSettingsScreen(
    onBack: () -> Unit,
    accentColor: Color,
    viewModel: FrikiSocialViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val profile = state.session?.profile
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var deletePassword by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.fillMaxSize().background(settingsBackgroundBrush(accentColor)),
        containerColor = Color.Transparent,
        topBar = { SettingsLargeTopBar("Friki Auth", onBack, settingsScrollBehavior()) },
    ) { padding ->
        if (profile == null) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Lock, contentDescription = null, tint = accentColor, modifier = Modifier.size(36.dp)) }
                Spacer(Modifier.height(16.dp))
                Text("Inicia sesión en Social", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Después podrás gestionar aquí tu nombre, contraseña y cuenta.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp + LocalBottomBarInset.current),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    state.error?.let { InlineNotice(it, true) }
                    state.notice?.let { InlineNotice(it, false) }
                }
                item {
                    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            val ownShape = avatarShapeFor(state.avatarShape)
                            Box(
                                Modifier
                                    .avatarShapeBounce(state.avatarShape)
                                    .shadow(12.dp, ownShape, clip = false, ambientColor = accentColor, spotColor = accentColor)
                                    .clip(ownShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(4.dp),
                            ) { ProfileAvatar(profile.displayName, profile.avatarUrl, accentColor, 96.dp, shape = ownShape) }
                            Spacer(Modifier.height(12.dp))
                            Text(profile.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                profile.username?.let { "@$it" } ?: "Cuenta Friki Auth",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (profile.accountTitle == "creator" || profile.accountTitle == "owner") {
                                Spacer(Modifier.height(6.dp))
                                ProfileTitleBadge(profile.accountTitle)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                profile.bio.ifBlank { "Añade una descripción, foto y canciones favoritas." },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(14.dp))
                            FilledTonalButton(
                                onClick = { showProfileEditor = true },
                                enabled = !state.busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Editar perfil", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                item {
                    SettingsGroupCard("Nombre de perfil") {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (it.length <= 40) name = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            label = { Text("Nombre de perfil") },
                            singleLine = true,
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.updateName(name) },
                            enabled = !state.busy && name.trim().length >= 2 && name.trim() != profile.displayName,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentColor.onColor()),
                        ) { Text("Guardar nombre") }
                    }
                }
                item {
                    SettingsGroupCard("Seguridad") {
                        Text("Contraseña", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text("••••••••••  ·  Protegida por Supabase Auth", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "No es posible ver la contraseña guardada. Puedes cambiarla con la actual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { showPasswordDialog = true }, shape = RoundedCornerShape(14.dp)) { Text("Cambiar contraseña") }
                        HorizontalDivider(Modifier.padding(vertical = 16.dp))
                        Text("Recuperación", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Esta cuenta se creó sin correo ni teléfono. Si olvidas la contraseña o pierdes este dispositivo, no podrás recuperarla.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                item {
                    OutlinedButton(
                        onClick = viewModel::signOut,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        enabled = !state.busy,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Cerrar sesión de Friki Auth")
                    }
                }
                item {
                    TextButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Eliminar cuenta Friki Auth")
                    }
                }
            }
        }
    }

    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false; currentPassword = ""; newPassword = ""; confirmPassword = "" },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Cambiar contraseña") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecurePasswordField(currentPassword, { currentPassword = it }, "Contraseña actual")
                    SecurePasswordField(newPassword, { newPassword = it }, "Nueva contraseña")
                    SecurePasswordField(confirmPassword, { confirmPassword = it }, "Repite la nueva contraseña")
                    Text(
                        "Mínimo 10 caracteres. La contraseña actual no se puede mostrar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.changePassword(currentPassword, newPassword, confirmPassword)
                        showPasswordDialog = false
                        currentPassword = ""; newPassword = ""; confirmPassword = ""
                    },
                    enabled = !state.busy && currentPassword.length >= 10 && newPassword.length >= 10 && confirmPassword.isNotBlank(),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showProfileEditor && profile != null) {
        ProfileEditDialog(
            state = state,
            viewModel = viewModel,
            accentColor = accentColor,
            onDismiss = { showProfileEditor = false },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false; deletePassword = "" },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Eliminar cuenta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Se eliminarán tu perfil social, amistades, actividad, mensajes y playlists colaborativas. Esta acción no se puede deshacer.")
                    SecurePasswordField(deletePassword, { deletePassword = it }, "Confirma tu contraseña")
                    Text(
                        "Las playlists locales y tus descargas de este dispositivo no se borran.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAccount(deletePassword)
                        showDeleteDialog = false
                        deletePassword = ""
                    },
                    enabled = !state.busy && deletePassword.length >= 10,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Eliminar definitivamente") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false; deletePassword = "" }) { Text("Cancelar") } },
        )
    }
}
