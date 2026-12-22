package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.MatchRoomDoc
import com.example.data.firebase.RoomPlayerDoc
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutFromGoogle
import com.example.game.model.GameMode
import com.example.game.model.MapId
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalChip
import com.example.ui.components.TacticalPrimaryButton
import com.example.ui.theme.AllyCyan
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnlineLobbyScreen(
    currentUser: FirebaseUser?,
    waitingRooms: List<MatchRoomDoc>,
    activeRoom: MatchRoomDoc?,
    roomPlayers: List<RoomPlayerDoc>,
    statusMessage: String?,
    onClearMessage: () -> Unit,
    onCreateRoom: (name: String, map: MapId, mode: GameMode, scoreLimit: Int, botsEnabled: Boolean) -> Unit,
    onJoinRoom: (code: String) -> Unit,
    onStartRoomMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
    onPlayOfflineInstead: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // Silent auto sign-in when opening Online Hub
    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authError = null },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    var roomCodeInput by remember { mutableStateOf("") }
    var newRoomName by remember { mutableStateOf("TACTICAL SQUAD") }
    var newRoomMap by remember { mutableStateOf(MapId.KILLHOUSE) }
    var newRoomMode by remember { mutableStateOf(GameMode.TDM) }
    var newRoomBots by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CharcoalSurface, ObsidianBg)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("online_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("ONLINE MULTIPLAYER", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Spacer(Modifier.width(10.dp))
                    if (currentUser != null) {
                        Surface(
                            shape = CutCornerShape(4.dp),
                            color = StatGreen.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, StatGreen.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = StatGreen, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(currentUser.displayName ?: "CONNECTED", style = MaterialTheme.typography.labelSmall, color = StatGreen)
                            }
                        }
                    }
                }

                if (currentUser != null) {
                    TacticalChip(
                        text = "SIGN OUT",
                        selected = false,
                        onClick = {
                            signOutFromGoogle(credentialManager, scope)
                        },
                        accentColor = EnemyCrimson,
                        testTag = "sign_out_button"
                    )
                }
            }

            if (statusMessage != null) {
                Surface(
                    shape = CutCornerShape(5.dp),
                    color = TacticalAmber.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, TacticalAmber),
                    modifier = Modifier.fillMaxWidth().clickable { onClearMessage() }
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = TacticalAmberBright,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (currentUser == null) {
                // Google Sign-In Gate (Mandatory CredentialManager + GetSignInWithGoogleOption)
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    TacticalCard(
                        accentColor = AllyCyan,
                        modifier = Modifier.width(460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AllyCyan, modifier = Modifier.size(38.dp))
                            Text("CONNECT TO ONLINE SERVERS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                            Text(
                                text = "Sign in with Google to host or join live multiplayer rooms and cloud-sync your Gunsmith loadouts & career stats.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            if (authError != null) {
                                Text(authError!!, style = MaterialTheme.typography.labelSmall, color = EnemyCrimson)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (authLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(32.dp), color = AllyCyan)
                                } else {
                                    TacticalPrimaryButton(
                                        text = "SIGN IN WITH GOOGLE",
                                        onClick = {
                                            authLoading = true
                                            authError = null
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = { authLoading = false },
                                                onAuthError = { msg ->
                                                    authLoading = false
                                                    authError = msg
                                                },
                                                scope = scope,
                                                onAuthCancelled = { authLoading = false }
                                            )
                                        },
                                        accent = AllyCyan,
                                        accentEnd = Color(0xFF64E1FF),
                                        testTag = "google_sign_in_button"
                                    )
                                }
                                TacticalChip(
                                    text = "PLAY OFFLINE",
                                    selected = false,
                                    onClick = onPlayOfflineInstead,
                                    accentColor = TacticalAmber,
                                    testTag = "fallback_offline_button"
                                )
                            }
                        }
                    }
                }
            } else if (activeRoom != null) {
                // ACTIVE ROOM STAGING LOBBY
                val isHost = activeRoom.hostUserId == currentUser.uid
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TacticalCard(modifier = Modifier.weight(1f).fillMaxHeight(), accentColor = AllyCyan) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(activeRoom.name, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                    Text("${activeRoom.mapId}  •  ${activeRoom.mode}  •  SCORE ${activeRoom.scoreLimit}", style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                }
                                Surface(
                                    shape = CutCornerShape(6.dp),
                                    color = TacticalAmber.copy(alpha = 0.22f),
                                    border = BorderStroke(1.5.dp, TacticalAmber)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text(activeRoom.roomCode, style = MaterialTheme.typography.headlineMedium, color = TacticalAmberBright)
                                    }
                                }
                            }

                            Text("DEPLOYED SQUAD (${roomPlayers.size} / ${activeRoom.maxPlayers})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(roomPlayers, key = { it.userId }) { player ->
                                    Surface(
                                        shape = CutCornerShape(5.dp),
                                        color = ObsidianBg.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, if (player.team == "ALPHA") AllyCyan else EnemyCrimson),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Group, contentDescription = null, tint = if (player.team == "ALPHA") AllyCyan else EnemyCrimson, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(player.callsign, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                            }
                                            Text(
                                                text = "${player.team}  •  ${if (player.userId == activeRoom.hostUserId) "HOST" else "READY"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (player.team == "ALPHA") AllyCyan else EnemyCrimson
                                            )
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                TacticalChip(
                                    text = "LEAVE ROOM",
                                    selected = false,
                                    onClick = onLeaveRoom,
                                    accentColor = EnemyCrimson,
                                    modifier = Modifier.weight(0.4f),
                                    testTag = "leave_room_button"
                                )
                                TacticalPrimaryButton(
                                    text = if (isHost) "START MATCH" else "WAITING FOR HOST...",
                                    onClick = onStartRoomMatch,
                                    enabled = isHost,
                                    modifier = Modifier.weight(0.6f),
                                    testTag = "start_online_match_button"
                                )
                            }
                        }
                    }
                }
            } else {
                // ROOM BROWSER + CREATE ROOM
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT: Join by Code + Waiting Rooms Browser
                    TacticalCard(modifier = Modifier.weight(1.25f).fillMaxHeight()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { if (it.length <= 8) roomCodeInput = it.uppercase() },
                                    placeholder = { Text("ENTER 6-CHAR CODE", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("room_code_input")
                                )
                                TacticalPrimaryButton(
                                    text = "JOIN",
                                    onClick = { onJoinRoom(roomCodeInput) },
                                    enabled = roomCodeInput.length >= 4,
                                    accent = AllyCyan,
                                    accentEnd = Color(0xFF64E1FF),
                                    modifier = Modifier.height(52.dp),
                                    testTag = "join_room_button"
                                )
                            }

                            Text("OPEN ONLINE ROOMS (${waitingRooms.size})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            if (waitingRooms.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                    Text("No open rooms right now. Create one to invite friends!", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                            } else {
                                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(waitingRooms, key = { it.id }) { room ->
                                        Surface(
                                            shape = CutCornerShape(6.dp),
                                            color = ObsidianBg.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, SteelBorder),
                                            modifier = Modifier.fillMaxWidth().clickable { onJoinRoom(room.roomCode) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(room.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                                    Text("${room.mapId} • ${room.mode} • CODE: ${room.roomCode}", style = MaterialTheme.typography.labelSmall, color = AllyCyan)
                                                }
                                                Text("${room.memberUids.size}/${room.maxPlayers}", style = MaterialTheme.typography.labelMedium, color = TacticalAmberBright)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // RIGHT: Create New Multiplayer Room
                    TacticalCard(modifier = Modifier.weight(0.9f).fillMaxHeight()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("CREATE ONLINE ROOM", style = MaterialTheme.typography.titleLarge, color = TacticalAmberBright)
                                OutlinedTextField(
                                    value = newRoomName,
                                    onValueChange = { if (it.length <= 28) newRoomName = it.uppercase() },
                                    label = { Text("Room Name", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("MAP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    MapId.entries.forEach { m ->
                                        TacticalChip(
                                            text = m.name.take(5),
                                            selected = newRoomMap == m,
                                            onClick = { newRoomMap = m },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Text("MODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    GameMode.entries.forEach { mode ->
                                        TacticalChip(
                                            text = mode.shortLabel,
                                            selected = newRoomMode == mode,
                                            onClick = { newRoomMode = mode },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("BACKFILL WITH AI BOTS", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    Switch(
                                        checked = newRoomBots,
                                        onCheckedChange = { newRoomBots = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = TacticalAmber)
                                    )
                                }
                            }

                            TacticalPrimaryButton(
                                text = "CREATE & HOST ROOM",
                                onClick = {
                                    onCreateRoom(newRoomName, newRoomMap, newRoomMode, newRoomMode.defaultScoreLimit, newRoomBots)
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                testTag = "create_room_button"
                            )
                        }
                    }
                }
            }
        }
    }
}
