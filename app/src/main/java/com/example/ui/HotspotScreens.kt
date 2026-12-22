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
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.DiceMode
import com.example.game.GameMode
import com.example.game.HotspotConstants
import com.example.game.HotspotJson
import com.example.game.HotspotUiState
import com.example.game.PlayerColor
import com.example.game.QrUtils
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldDeep
import com.example.ui.theme.CreamText
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MahoganyMid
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

    var nameInput by remember(localName) { mutableStateOf(localName) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MahoganyDark, MahoganyMid, MahoganyDark)))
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
            HotspotHeader(title = "Hotspot Multiplayer", onBack = onBack)

            Spacer(Modifier.height(18.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(BrassGold.copy(alpha = 0.16f))
                    .border(1.5.dp, BrassGold, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = BrassGoldBright,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Offline Wi-Fi Play",
                style = MaterialTheme.typography.headlineSmall,
                color = BrassGoldBright,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Turn on one phone's Wi-Fi Hotspot and connect friends to the same hotspot. No internet required.",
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

            Spacer(Modifier.height(22.dp))

            HotspotActionCard(
                title = "Create Room (Host)",
                subtitle = "Generate a QR code for 2 or 4 players",
                icon = Icons.Rounded.QrCode2,
                highlight = true,
                testTag = "hotspot_create_room_button",
                onClick = {
                    onNameChange(nameInput)
                    onCreateRoom()
                },
            )
            Spacer(Modifier.height(14.dp))
            HotspotActionCard(
                title = "Join Room (Scan QR)",
                subtitle = "Scan Host QR code or enter Host IP",
                icon = Icons.Rounded.QrCodeScanner,
                highlight = false,
                testTag = "hotspot_join_room_button",
                onClick = {
                    onNameChange(nameInput)
                    onJoinRoom()
                },
            )

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WalnutSurface.copy(alpha = 0.72f))
                    .border(1.dp, WalnutBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Includes built-in offline hotspot Voice Chat with Mic & Speaker toggles during the match.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamText.copy(alpha = 0.88f),
                )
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
        if (state.qrPayloadJson.isNotBlank()) QrUtils.generateQrBitmap(state.qrPayloadJson, 512) else null
    }

    val hostModes = remember {
        listOf(GameMode.TWO_PLAYER, GameMode.FOUR_PLAYER_TEAM, GameMode.FOUR_PLAYER_SOLO)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MahoganyDark, MahoganyMid, MahoganyDark)))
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

            Spacer(Modifier.height(12.dp))

            // QR Code Card with white quiet-zone border for crisp camera scanning
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .border(2.5.dp, BrassGoldBright, RoundedCornerShape(20.dp))
                    .padding(14.dp),
            ) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Hotspot Room QR Code",
                        modifier = Modifier
                            .size(196.dp)
                            .testTag("hotspot_qr_image"),
                    )
                } else {
                    Box(Modifier.size(196.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MahoganyDark)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "${state.hostIp}:${state.port}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = BrassGoldBright,
                modifier = Modifier.testTag("hotspot_host_ip_text"),
            )
            Text(
                text = state.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSandText,
            )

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
                        color = if (selected) BrassGold else WalnutSurface,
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
                        color = if (selected) BrassGold.copy(alpha = 0.9f) else WalnutSurface,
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
                    .background(WalnutSurface)
                    .border(1.dp, WalnutBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "PLAYERS (${state.lobbyPlayers.size}/${state.maxPlayers})",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrassGold,
                )
                state.lobbyPlayers.forEach { lp ->
                    val color = runCatching { PlayerColor.valueOf(lp.color) }.getOrDefault(PlayerColor.RED)
                    val pal = color.palette()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WalnutElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            style = MaterialTheme.typography.titleSmall,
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
                    disabledContainerColor = WalnutSurface,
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

@Composable
fun HotspotJoinScreen(
    state: HotspotUiState,
    onConnect: (ip: String, port: Int, room: String) -> Unit,
    onClearError: () -> Unit,
    onLeave: () -> Unit,
) {
    BackHandler(onBack = onLeave)

    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scannedOnce by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf(state.hostIp.ifBlank { "192.168.43.1" }) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MahoganyDark, MahoganyMid, MahoganyDark)))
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
            HotspotHeader(title = "Join Hotspot Room", onBack = onLeave)

            Spacer(Modifier.height(14.dp))

            if (state.isConnected) {
                // Waiting lobby view once connected to Host
                Surface(
                    color = WalnutElevated,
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
                        Text("Connected to Room ${state.roomCode}", style = MaterialTheme.typography.titleLarge, color = BrassGoldBright)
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
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CreamText,
                                )
                            }
                        }
                    }
                }
            } else {
                // Live CameraX QR Scanner viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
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
                                    manualIp = payload.ip
                                    onClearError()
                                    onConnect(payload.ip, payload.port, payload.room)
                                }
                            },
                        )
                        // Viewfinder framing corners
                        Box(
                            modifier = Modifier
                                .size(190.dp)
                                .border(2.5.dp, BrassGoldBright.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Camera permission needed to scan the QR code.",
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

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Point at the Host's QR code, or enter IP manually below:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSandText,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    label = { Text("Host IP Address (port ${HotspotConstants.TCP_PORT})") },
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
                        .testTag("hotspot_manual_ip_input"),
                )

                state.errorMessage?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = StatusDanger, textAlign = TextAlign.Center)
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        scannedOnce = false
                        onClearError()
                        onConnect(manualIp, HotspotConstants.TCP_PORT, "")
                    },
                    enabled = !state.isConnecting,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("hotspot_connect_ip_button"),
                ) {
                    if (state.isConnecting) {
                        CircularProgressIndicator(color = MahoganyDark, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting…")
                    } else {
                        Text("Connect to Host", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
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
    val context = LocalContext.current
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
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            color = BrassGoldBright,
        )
    }
}

@Composable
private fun HotspotActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlight: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (highlight) WalnutElevated else WalnutSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, if (highlight) BrassGold else WalnutBorder, RoundedCornerShape(18.dp))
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
                    .background(if (highlight) BrassGold else BrassGold.copy(alpha = 0.18f)),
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
