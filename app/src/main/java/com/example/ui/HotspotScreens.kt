package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.DiceMode
import com.example.game.GameMode
import com.example.game.HotspotJson
import com.example.game.HotspotUiState
import com.example.game.NearbyRoom
import com.example.game.PlayerColor
import com.example.game.QrPayload
import com.example.game.QrUtils
import com.example.game.hasNearbyPermissions
import com.example.game.requiredNearbyPermissions
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CreamText
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MutedSandText
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.WalnutBorder
import com.example.ui.theme.WalnutElevated
import com.example.ui.theme.WalnutSurface
import java.util.concurrent.Executors

@Composable
fun HotspotHomeScreen(
    localName: String,
    onNameChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var nameInput by remember(localName) { mutableStateOf(localName) }
    var pendingAction by remember { mutableStateOf<String?>(null) } // "CREATE" or "JOIN"
    var permissionHint by remember { mutableStateOf<String?>(null) }

    val nearbyPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            permissionHint = null
            when (pendingAction) {
                "CREATE" -> onCreateRoom()
                "JOIN" -> onJoinRoom()
            }
        } else {
            permissionHint = "Nearby Wi-Fi & Location permissions are required to discover and connect phones offline."
        }
        pendingAction = null
    }

    fun launchWithPermissions(action: String, block: () -> Unit) {
        onNameChange(nameInput)
        if (hasNearbyPermissions(context)) {
            permissionHint = null
            block()
        } else {
            pendingAction = action
            nearbyPermLauncher.launch(requiredNearbyPermissions())
        }
    }

    RoyalVelvetBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HotspotHeader(title = "Nearby Multiplayer", onBack = onBack)

                Spacer(Modifier.height(18.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(BrassGold.copy(alpha = 0.18f))
                        .border(2.dp, BrassGoldBright, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = BrassGoldBright,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Offline Peer-to-Peer Play",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = BrassGoldBright,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "No router, no internet, and no manual IP needed. Just create a room and friends tap your name or scan the QR code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSandText,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(22.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        val v = it.take(16)
                        nameInput = v
                        onNameChange(v)
                    },
                    label = { Text("Your Player Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrassGoldBright,
                        unfocusedBorderColor = WalnutBorder,
                        focusedLabelColor = BrassGoldBright,
                        unfocusedLabelColor = MutedSandText,
                        focusedTextColor = CreamText,
                        unfocusedTextColor = CreamText,
                        cursorColor = BrassGoldBright,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hotspot_player_name_input"),
                )

                Spacer(Modifier.height(20.dp))

                HotspotActionCard(
                    title = "Create Room (Host)",
                    subtitle = "Auto-starts offline Wi-Fi Direct group & QR code",
                    icon = Icons.Rounded.QrCode2,
                    highlight = true,
                    testTag = "hotspot_create_room_button",
                    onClick = { launchWithPermissions("CREATE", onCreateRoom) },
                )
                Spacer(Modifier.height(14.dp))
                HotspotActionCard(
                    title = "Join Room (Nearby / QR)",
                    subtitle = "Tap a nearby Host or scan their QR code",
                    icon = Icons.Rounded.Radar,
                    highlight = false,
                    testTag = "hotspot_join_room_button",
                    onClick = { launchWithPermissions("JOIN", onJoinRoom) },
                )

                permissionHint?.let { msg ->
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = StatusDanger.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StatusDanger.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = CreamText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WalnutSurface.copy(alpha = 0.78f))
                        .border(1.dp, WalnutBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Built-in offline UDP Voice Chat works automatically over the same Wi-Fi Direct link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamText.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}

@Composable
fun HotspotHostLobbyScreen(
    state: HotspotUiState,
    onSettingsChanged: (GameMode, DiceMode) -> Unit,
    onStartMatch: () -> Unit,
    onLeave: () -> Unit,
) {
    BackHandler(onBack = onLeave)

    val qrBitmap = remember(state.qrPayloadJson) {
        if (state.qrPayloadJson.isNotBlank()) QrUtils.generateQrBitmap(state.qrPayloadJson, 560) else null
    }

    val hostModes = remember {
        listOf(GameMode.TWO_PLAYER, GameMode.FOUR_PLAYER_TEAM, GameMode.FOUR_PLAYER_SOLO)
    }

    val transportLabel = if (state.transport == "LOHS") "Local Hotspot" else "Wi-Fi Direct"

    RoyalVelvetBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HotspotHeader(title = "Host Lobby · Room ${state.roomCode}", onBack = onLeave)

                Spacer(Modifier.height(10.dp))

                // Transport pill badge
                Surface(
                    color = WalnutElevated.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(50)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiTethering,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$transportLabel · Auto-Ready",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = BrassGoldBright,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // QR Code Card with white quiet-zone border for instant camera scanning
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 10.dp,
                    modifier = Modifier
                        .border(2.5.dp, BrassGoldBright, RoundedCornerShape(22.dp))
                        .padding(14.dp),
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Offline Room QR Code",
                            modifier = Modifier
                                .size(204.dp)
                                .testTag("hotspot_qr_image"),
                        )
                    } else {
                        Box(Modifier.size(204.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MahoganyDark)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = state.statusMessage.ifBlank { "Waiting for players to join…" },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CreamText,
                    textAlign = TextAlign.Center,
                )

                // Compact credential pills for instant transparency
                if (state.ssid.isNotBlank() || state.hostIp.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = WalnutSurface.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, WalnutBorder, RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (state.ssid.isNotBlank()) {
                                CredentialRow(label = "Group", value = state.ssid)
                            }
                            if (state.password.isNotBlank()) {
                                CredentialRow(label = "Key", value = state.password)
                            }
                            CredentialRow(
                                label = "Host IP",
                                value = "${state.hostIp.ifBlank { "192.168.49.1" }}:${state.port}",
                                valueTag = "hotspot_host_ip_text",
                            )
                        }
                    }
                }

                state.errorMessage?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = StatusDanger, textAlign = TextAlign.Center)
                }

                Spacer(Modifier.height(14.dp))

                // Match Mode Selector (2P / 4P Team / 4P Solo)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hostModes.forEach { mode ->
                        val selected = state.selectedMode == mode
                        val label = when (mode) {
                            GameMode.TWO_PLAYER -> "2P"
                            GameMode.FOUR_PLAYER_TEAM -> "4P Team"
                            else -> "4P Solo"
                        }
                        Surface(
                            onClick = { onSettingsChanged(mode, state.selectedDiceMode) },
                            color = if (selected) BrassGold else WalnutSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(
                                    1.dp,
                                    if (selected) BrassGoldBright else WalnutBorder,
                                    RoundedCornerShape(12.dp),
                                ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MahoganyDark else CreamText,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // 1 Dice / 2 Dice toggle
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiceMode.entries.forEach { dm ->
                        val selected = state.selectedDiceMode == dm
                        Surface(
                            onClick = { onSettingsChanged(state.selectedMode, dm) },
                            color = if (selected) BrassGold.copy(alpha = 0.92f) else WalnutSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(
                                    1.dp,
                                    if (selected) BrassGoldBright else WalnutBorder,
                                    RoundedCornerShape(12.dp),
                                ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = dm.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MahoganyDark else CreamText,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Connected players list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WalnutSurface.copy(alpha = 0.86f))
                        .border(1.dp, WalnutBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "PLAYERS (${state.lobbyPlayers.size}/${state.maxPlayers})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = BrassGoldBright,
                    )
                    state.lobbyPlayers.forEach { lp ->
                        val color = runCatching { PlayerColor.valueOf(lp.color) }.getOrDefault(PlayerColor.RED)
                        val pal = color.palette()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalnutElevated.copy(alpha = 0.9f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(pal.primary)
                                    .border(1.5.dp, BrassGoldBright, CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = lp.name + if (lp.isHost) " (Host)" else "",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CreamText,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = color.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = pal.light,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onStartMatch,
                    enabled = state.canStartMatch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrassGold,
                        contentColor = MahoganyDark,
                        disabledContainerColor = WalnutSurface.copy(alpha = 0.7f),
                        disabledContentColor = MutedSandText,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("hotspot_start_match_button"),
                ) {
                    Text(
                        text = if (state.canStartMatch) "Start Match" else "Waiting for at least 2 players…",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun CredentialRow(label: String, value: String, valueTag: String? = null) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MutedSandText)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = BrassGoldBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier,
        )
    }
}

@Composable
fun HotspotJoinScreen(
    state: HotspotUiState,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onJoinNearbyRoom: (NearbyRoom) -> Unit,
    onJoinFromQr: (QrPayload) -> Unit,
    onClearError: () -> Unit,
    onLeave: () -> Unit,
) {
    BackHandler(onBack = onLeave)

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Nearby Rooms, 1 = Scan QR
    var hasNearbyPerm by remember { mutableStateOf(hasNearbyPermissions(context)) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var scannedOnce by remember { mutableStateOf(false) }

    val nearbyPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.all { it }
        hasNearbyPerm = granted
        if (granted && !state.isConnected) {
            onStartDiscovery()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(hasNearbyPerm, state.isConnected) {
        if (!hasNearbyPerm) {
            nearbyPermLauncher.launch(requiredNearbyPermissions())
        } else if (!state.isConnected && !state.isConnecting) {
            onStartDiscovery()
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            scannedOnce = false
            if (!hasCameraPermission) {
                cameraLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopDiscovery() }
    }

    RoyalVelvetBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HotspotHeader(title = "Join Room", onBack = onLeave)

                Spacer(Modifier.height(12.dp))

                when {
                    state.isConnected -> {
                        ConnectedLobbyCard(state = state)
                    }
                    state.isConnecting -> {
                        ConnectingCard(statusMessage = state.statusMessage, roomCode = state.roomCode)
                    }
                    else -> {
                        // Two-tab Zapya-style switcher: Nearby Rooms | Scan QR
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(WalnutSurface.copy(alpha = 0.85f))
                                .border(1.dp, WalnutBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            JoinTabButton(
                                label = "Nearby Rooms",
                                icon = Icons.Rounded.Radar,
                                selected = selectedTab == 0,
                                testTag = "join_tab_nearby",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedTab = 0
                                    onClearError()
                                    if (hasNearbyPerm) onStartDiscovery()
                                },
                            )
                            JoinTabButton(
                                label = "Scan QR",
                                icon = Icons.Rounded.QrCodeScanner,
                                selected = selectedTab == 1,
                                testTag = "join_tab_qr",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedTab = 1
                                    scannedOnce = false
                                    onClearError()
                                },
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        if (selectedTab == 0) {
                            NearbyRoomsSection(
                                rooms = state.nearbyRooms,
                                isScanning = state.isScanningRooms,
                                statusMessage = state.statusMessage,
                                hasPermission = hasNearbyPerm,
                                onRequestPermission = { nearbyPermLauncher.launch(requiredNearbyPermissions()) },
                                onRefresh = {
                                    onClearError()
                                    if (hasNearbyPerm) onStartDiscovery()
                                    else nearbyPermLauncher.launch(requiredNearbyPermissions())
                                },
                                onTapRoom = { room ->
                                    onClearError()
                                    onJoinNearbyRoom(room)
                                },
                            )
                        } else {
                            // Live CameraX QR Scanner viewport
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.Black)
                                    .border(2.dp, BrassGoldBright, RoundedCornerShape(22.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (hasCameraPermission) {
                                    QrCameraPreview(
                                        enabled = !scannedOnce && !state.isConnecting,
                                        onQrDecoded = { raw ->
                                            val payload = HotspotJson.decodeQr(raw)
                                            if (payload != null) {
                                                scannedOnce = true
                                                onClearError()
                                                onJoinFromQr(payload)
                                            }
                                        },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(196.dp)
                                            .border(2.5.dp, BrassGoldBright.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(20.dp),
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Camera permission needed to scan the Host's QR code.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CreamText,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        OutlinedButton(
                                            onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text("Allow Camera", color = BrassGoldBright)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Point at the Host's QR code to auto-connect directly — zero Wi-Fi password typing or manual IP needed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSandText,
                                textAlign = TextAlign.Center,
                            )
                        }

                        state.errorMessage?.let { err ->
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = StatusDanger.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StatusDanger.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CreamText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JoinTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (selected) BrassGold else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MahoganyDark else BrassGoldBright,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MahoganyDark else CreamText,
            )
        }
    }
}

@Composable
private fun NearbyRoomsSection(
    rooms: List<NearbyRoom>,
    isScanning: Boolean,
    statusMessage: String,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onTapRoom: (NearbyRoom) -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "radar_spin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_deg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(WalnutSurface.copy(alpha = 0.85f))
            .border(1.5.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Radar,
                contentDescription = null,
                tint = BrassGoldBright,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(if (isScanning) spin else 0f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "NEARBY HOSTS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = BrassGoldBright,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("nearby_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh nearby rooms",
                    tint = BrassGoldBright,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (!hasPermission) {
            Text(
                text = "Allow Nearby Wi-Fi & Location permissions to discover friends automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSandText,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Allow Nearby Wi-Fi", fontWeight = FontWeight.Bold)
            }
            return@Column
        }

        if (rooms.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                color = BrassGoldBright,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusMessage.ifBlank { "Scanning for nearby Royal Ludo rooms…" },
                style = MaterialTheme.typography.bodyMedium,
                color = CreamText,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Ask the Host to tap Create Room, or switch to Scan QR above.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSandText,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
        } else {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rooms.forEach { room ->
                    Surface(
                        onClick = { onTapRoom(room) },
                        color = WalnutElevated.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BrassGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .testTag("nearby_room_${room.roomCode}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(BrassGold.copy(alpha = 0.2f))
                                    .border(1.5.dp, BrassGoldBright, CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiTethering,
                                    contentDescription = null,
                                    tint = BrassGoldBright,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.hostName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CreamText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append("Room ${room.roomCode}")
                                        if (room.modeLabel.isNotBlank()) append(" · ${room.modeLabel}")
                                        append(if (room.transport == "NSD") " · Local" else " · Wi-Fi Direct")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSandText,
                                )
                            }
                            Surface(
                                color = BrassGold,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "JOIN",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MahoganyDark,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectingCard(statusMessage: String, roomCode: String) {
    Surface(
        color = WalnutElevated.copy(alpha = 0.92f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, BrassGoldBright, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = BrassGoldBright, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (roomCode.isNotBlank()) "Joining Room $roomCode…" else "Connecting…",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = BrassGoldBright,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = statusMessage.ifBlank { "Linking offline via Wi-Fi Direct…" },
                style = MaterialTheme.typography.bodyMedium,
                color = CreamText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ConnectedLobbyCard(state: HotspotUiState) {
    Surface(
        color = WalnutElevated.copy(alpha = 0.92f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, StatusSuccess, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Connected to Room ${state.roomCode}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = BrassGoldBright,
            )
            Spacer(Modifier.height(4.dp))
            Text(state.statusMessage, style = MaterialTheme.typography.bodyMedium, color = CreamText)
            Spacer(Modifier.height(14.dp))
            state.lobbyPlayers.forEach { lp ->
                val c = runCatching { PlayerColor.valueOf(lp.color) }.getOrDefault(PlayerColor.RED)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(c.palette().primary)
                            .border(1.dp, BrassGoldBright, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = lp.name + if (lp.isHost) " (Host)" else "",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CreamText,
                    )
                }
            }
        }
    }
}

@Composable
private fun QrCameraPreview(
    enabled: Boolean,
    onQrDecoded: (String) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { ia ->
                            ia.setAnalyzer(analysisExecutor) { imageProxy ->
                                try {
                                    if (enabled) {
                                        val decoded = QrUtils.decodeQrFromImageProxy(imageProxy)
                                        if (!decoded.isNullOrBlank()) {
                                            previewView.post { onQrDecoded(decoded) }
                                        }
                                    }
                                } finally {
                                    imageProxy.close()
                                }
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun HotspotHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("hotspot_back_button")) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = BrassGoldBright,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = BrassGoldBright,
        )
    }
}

@Composable
private fun HotspotActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlight: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (highlight) WalnutElevated.copy(alpha = 0.92f) else WalnutSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, if (highlight) BrassGoldBright else WalnutBorder, RoundedCornerShape(18.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (highlight) BrassGold else BrassGold.copy(alpha = 0.2f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) MahoganyDark else BrassGoldBright,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = CreamText)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSandText)
            }
        }
    }
}
