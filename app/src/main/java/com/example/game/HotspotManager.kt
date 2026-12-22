package com.example.game

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

enum class HotspotRole {
    NONE,
    HOST,
    CLIENT,
}

data class HotspotUiState(
    val role: HotspotRole = HotspotRole.NONE,
    val roomCode: String = "",
    val hostIp: String = "",
    val port: Int = HotspotConstants.TCP_PORT,
    val qrPayloadJson: String = "",
    val localName: String = "Player",
    val localColor: PlayerColor? = null,
    val selectedMode: GameMode = GameMode.TWO_PLAYER,
    val selectedDiceMode: DiceMode = DiceMode.ONE_DIE,
    val lobbyPlayers: List<LobbyPlayer> = emptyList(),
    val peerIps: List<String> = emptyList(),
    val isHosting: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String? = null,
) {
    val maxPlayers: Int get() = selectedMode.activeColors.size
    val canStartMatch: Boolean
        get() = role == HotspotRole.HOST && lobbyPlayers.size >= 2
}

interface HotspotListener {
    fun onClientAction(senderColor: PlayerColor, packet: HotspotPacket)
    fun onRemoteMatchStarted(state: GameState, localColor: PlayerColor?, peerIps: List<String>)
    fun onRemoteState(state: GameState)
    fun onRemoteStepAnim(anim: StepAnimationState?)
    fun onHostDisconnected(reason: String)
    fun onPeerIpsChanged(ips: List<String>)
}

/**
 * Manages offline local Wi-Fi Hotspot multiplayer via TCP sockets on port 8888.
 * Host acts as the single authoritative source of truth.
 */
class HotspotManager(
    private val listener: HotspotListener,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(HotspotUiState())
    val uiState: StateFlow<HotspotUiState> = _uiState.asStateFlow()

    private val localId = UUID.randomUUID().toString().take(8)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null

    private data class ClientConn(
        val id: String,
        val ip: String,
        val socket: Socket,
        val writer: BufferedWriter,
        var name: String,
        var color: PlayerColor,
    )

    private val connectedClients = ConcurrentHashMap<String, ClientConn>()

    fun setLocalName(name: String) {
        val cleaned = name.trim().take(16).ifBlank { "Player" }
        _uiState.update { it.copy(localName = cleaned) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun startHosting(mode: GameMode, diceMode: DiceMode) {
        stopAll()
        val safeMode = if (mode == GameMode.VS_AI) GameMode.TWO_PLAYER else mode
        val hostIp = findLocalHotspotIp()
        val roomCode = (1..4).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[Random.nextInt(32)] }.joinToString("")
        val qrJson = HotspotJson.encodeQr(QrPayload(ip = hostIp, port = HotspotConstants.TCP_PORT, room = roomCode))
        val hostColor = safeMode.activeColors.first()
        val hostName = _uiState.value.localName.ifBlank { "Host" }
        val hostLobby = LobbyPlayer(id = localId, name = hostName, color = hostColor.name, isHost = true)

        _uiState.value = HotspotUiState(
            role = HotspotRole.HOST,
            roomCode = roomCode,
            hostIp = hostIp,
            port = HotspotConstants.TCP_PORT,
            qrPayloadJson = qrJson,
            localName = hostName,
            localColor = hostColor,
            selectedMode = safeMode,
            selectedDiceMode = diceMode,
            lobbyPlayers = listOf(hostLobby),
            isHosting = true,
            isConnected = true,
            statusMessage = "Waiting for players to join room $roomCode…",
        )

        acceptJob = scope.launch {
            runCatching {
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", HotspotConstants.TCP_PORT))
                }
                serverSocket = ss
                while (isActive && !ss.isClosed) {
                    val sock = runCatching { ss.accept() }.getOrNull() ?: break
                    handleIncomingClient(sock)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isHosting = false,
                        errorMessage = "Could not start room on port ${HotspotConstants.TCP_PORT}: ${err.message ?: "port busy"}",
                    )
                }
            }
        }
    }

    fun updateHostSettings(mode: GameMode, diceMode: DiceMode) {
        val current = _uiState.value
        if (current.role != HotspotRole.HOST) return
        val safeMode = if (mode == GameMode.VS_AI) GameMode.TWO_PLAYER else mode
        val seats = safeMode.activeColors
        val hostColor = seats.first()

        // Reassign existing connected clients to remaining seats; drop excess if shrinking 4P -> 2P
        val remainingSeats = seats.drop(1).toMutableList()
        val clientsSnapshot = connectedClients.values.sortedBy { it.color.ordinal }
        clientsSnapshot.forEach { conn ->
            val seat = remainingSeats.removeFirstOrNull()
            if (seat == null) {
                sendLineToClient(conn, HotspotPacket(type = "ERROR", error = "Room resized to ${seats.size} players."))
                closeClient(conn)
            } else {
                conn.color = seat
            }
        }

        _uiState.update {
            it.copy(
                selectedMode = safeMode,
                selectedDiceMode = diceMode,
                localColor = hostColor,
            )
        }
        rebuildAndBroadcastLobby()
    }

    private fun handleIncomingClient(sock: Socket) {
        scope.launch {
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
            val remoteIp = sock.inetAddress?.hostAddress ?: ""
            var conn: ClientConn? = null

            try {
                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val packet = HotspotJson.decodePacket(line) ?: continue
                    when (packet.type) {
                        "JOIN" -> {
                            val mode = _uiState.value.selectedMode
                            val usedColors = buildSet {
                                _uiState.value.localColor?.let { add(it) }
                                connectedClients.values.forEach { add(it.color) }
                            }
                            val nextColor = mode.activeColors.firstOrNull { it !in usedColors }
                            if (nextColor == null) {
                                writeLine(
                                    writer,
                                    HotspotPacket(type = "ERROR", error = "Room is full (${mode.activeColors.size} players max)."),
                                )
                                sock.close()
                                return@launch
                            }
                            val cid = packet.senderId ?: UUID.randomUUID().toString().take(8)
                            val cname = packet.name?.trim()?.take(16)?.ifBlank { nextColor.displayName } ?: nextColor.displayName
                            val newConn = ClientConn(
                                id = cid,
                                ip = remoteIp,
                                socket = sock,
                                writer = writer,
                                name = cname,
                                color = nextColor,
                            )
                            conn = newConn
                            connectedClients[cid] = newConn
                            rebuildAndBroadcastLobby()
                        }
                        "BYE" -> break
                        else -> {
                            val active = conn ?: continue
                            listener.onClientAction(active.color, packet)
                        }
                    }
                }
            } catch (_: Exception) {
                // Socket disconnected
            } finally {
                conn?.let {
                    connectedClients.remove(it.id)
                    rebuildAndBroadcastLobby()
                }
                runCatching { sock.close() }
            }
        }
    }

    private fun rebuildAndBroadcastLobby() {
        val st = _uiState.value
        val hostColor = st.localColor ?: st.selectedMode.activeColors.first()
        val list = buildList {
            add(LobbyPlayer(id = localId, name = st.localName, color = hostColor.name, isHost = true))
            connectedClients.values
                .sortedBy { st.selectedMode.activeColors.indexOf(it.color) }
                .forEach { c ->
                    add(LobbyPlayer(id = c.id, name = c.name, color = c.color.name, isHost = false))
                }
        }
        val peers = connectedClients.values.map { it.ip }.filter { it.isNotBlank() }.distinct()
        _uiState.update {
            it.copy(
                lobbyPlayers = list,
                peerIps = peers,
                statusMessage = "${list.size}/${st.selectedMode.activeColors.size} players ready",
            )
        }
        listener.onPeerIpsChanged(peers)

        connectedClients.values.forEach { conn ->
            sendLineToClient(
                conn,
                HotspotPacket(
                    type = "LOBBY",
                    room = st.roomCode,
                    mode = st.selectedMode.name,
                    diceMode = st.selectedDiceMode.name,
                    assignedColor = conn.color.name,
                    lobbyPlayers = list,
                    peerIps = peers,
                ),
            )
        }
    }

    fun buildPlayerNamesMap(): Map<PlayerColor, String> =
        _uiState.value.lobbyPlayers.associate { lp ->
            PlayerColor.valueOf(lp.color) to lp.name
        }

    fun broadcastStartMatch(initialState: GameState) {
        if (_uiState.value.role != HotspotRole.HOST) return
        val wire = initialState.toWire()
        val peers = _uiState.value.peerIps
        connectedClients.values.forEach { conn ->
            sendLineToClient(
                conn,
                HotspotPacket(
                    type = "START",
                    assignedColor = conn.color.name,
                    state = wire,
                    peerIps = peers,
                ),
            )
        }
    }

    fun broadcastState(state: GameState) {
        if (_uiState.value.role != HotspotRole.HOST) return
        val wire = state.toWire()
        val packet = HotspotPacket(type = "STATE", state = wire)
        val encoded = HotspotJson.encodePacket(packet)
        scope.launch {
            connectedClients.values.forEach { conn ->
                writeRawLine(conn.writer, encoded)
            }
        }
    }

    fun broadcastStepAnim(anim: StepAnimationState?) {
        if (_uiState.value.role != HotspotRole.HOST) return
        val packet = HotspotPacket(type = "STEP_ANIM", stepAnim = anim?.toWire())
        val encoded = HotspotJson.encodePacket(packet)
        scope.launch {
            connectedClients.values.forEach { conn ->
                writeRawLine(conn.writer, encoded)
            }
        }
    }

    fun joinRoom(hostIpRaw: String, port: Int = HotspotConstants.TCP_PORT, roomCode: String = "") {
        val hostIp = hostIpRaw.trim()
        if (hostIp.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter the Host IP address.") }
            return
        }
        stopAll()
        val playerName = _uiState.value.localName.ifBlank { "Player" }
        _uiState.value = HotspotUiState(
            role = HotspotRole.CLIENT,
            roomCode = roomCode,
            hostIp = hostIp,
            port = port,
            localName = playerName,
            isConnecting = true,
            statusMessage = "Connecting to $hostIp:$port…",
        )

        clientReadJob = scope.launch {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(hostIp, port), 6500)
                sock.tcpNoDelay = true
                clientSocket = sock
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                clientWriter = writer

                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = true,
                        statusMessage = "Connected! Waiting for Host to start…",
                    )
                }

                writeLine(writer, HotspotPacket(type = "JOIN", senderId = localId, name = playerName))

                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val packet = HotspotJson.decodePacket(line) ?: continue
                    when (packet.type) {
                        "LOBBY" -> {
                            val assigned = packet.assignedColor?.let { runCatching { PlayerColor.valueOf(it) }.getOrNull() }
                            val mode = packet.mode?.let { runCatching { GameMode.valueOf(it) }.getOrNull() } ?: _uiState.value.selectedMode
                            val diceMode = packet.diceMode?.let { runCatching { DiceMode.valueOf(it) }.getOrNull() } ?: _uiState.value.selectedDiceMode
                            val peers = packet.peerIps.orEmpty()
                            _uiState.update {
                                it.copy(
                                    roomCode = packet.room ?: it.roomCode,
                                    selectedMode = mode,
                                    selectedDiceMode = diceMode,
                                    localColor = assigned ?: it.localColor,
                                    lobbyPlayers = packet.lobbyPlayers.orEmpty(),
                                    peerIps = peers,
                                    statusMessage = "Joined as ${assigned?.displayName ?: "Player"} · waiting for Host…",
                                )
                            }
                            listener.onPeerIpsChanged(peers)
                        }
                        "START" -> {
                            val assigned = packet.assignedColor?.let { runCatching { PlayerColor.valueOf(it) }.getOrNull() }
                                ?: _uiState.value.localColor
                            val state = packet.state?.toGameState() ?: continue
                            val peers = packet.peerIps.orEmpty()
                            _uiState.update { it.copy(localColor = assigned, peerIps = peers) }
                            listener.onRemoteMatchStarted(state, assigned, peers)
                        }
                        "STATE" -> {
                            packet.state?.toGameState()?.let { listener.onRemoteState(it) }
                        }
                        "STEP_ANIM" -> {
                            listener.onRemoteStepAnim(packet.stepAnim?.toDomain())
                        }
                        "ERROR" -> {
                            val msg = packet.error ?: "Host rejected connection."
                            _uiState.update { it.copy(errorMessage = msg, isConnected = false, isConnecting = false) }
                            break
                        }
                    }
                }
            } catch (err: Exception) {
                if (_uiState.value.role == HotspotRole.CLIENT) {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            errorMessage = "Could not connect to $hostIp:$port. Make sure you're on the Host's hotspot.",
                        )
                    }
                    listener.onHostDisconnected("Disconnected from Host.")
                }
            } finally {
                if (_uiState.value.isConnected) {
                    _uiState.update { it.copy(isConnected = false, isConnecting = false) }
                    listener.onHostDisconnected("Host closed the room.")
                }
                runCatching { clientSocket?.close() }
                clientSocket = null
                clientWriter = null
            }
        }
    }

    fun sendClientAction(packet: HotspotPacket) {
        val writer = clientWriter ?: return
        scope.launch { writeLine(writer, packet) }
    }

    fun stopAll() {
        val prevName = _uiState.value.localName
        val prevMode = _uiState.value.selectedMode
        val prevDice = _uiState.value.selectedDiceMode

        acceptJob?.cancel()
        acceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null

        // Notify peers before closing
        runCatching {
            if (_uiState.value.role == HotspotRole.CLIENT) {
                clientWriter?.let { writeLine(it, HotspotPacket(type = "BYE", senderId = localId)) }
            }
        }

        connectedClients.values.forEach { closeClient(it) }
        connectedClients.clear()

        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null

        _uiState.value = HotspotUiState(
            localName = prevName,
            selectedMode = prevMode,
            selectedDiceMode = prevDice,
        )
    }

    private fun closeClient(conn: ClientConn) {
        runCatching { conn.socket.close() }
        connectedClients.remove(conn.id)
    }

    private fun sendLineToClient(conn: ClientConn, packet: HotspotPacket) {
        scope.launch {
            writeLine(conn.writer, packet)
        }
    }

    private fun writeLine(writer: BufferedWriter, packet: HotspotPacket) {
        writeRawLine(writer, HotspotJson.encodePacket(packet))
    }

    private fun writeRawLine(writer: BufferedWriter, raw: String) {
        synchronized(writer) {
            runCatching {
                writer.write(raw)
                writer.newLine()
                writer.flush()
            }
        }
    }

    fun release() {
        stopAll()
        scope.cancel()
    }
}
