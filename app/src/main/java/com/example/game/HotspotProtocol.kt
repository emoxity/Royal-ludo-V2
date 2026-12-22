package com.example.game

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.Inet4Address
import java.net.NetworkInterface

object HotspotConstants {
    const val APP_SIGNATURE = "ROYAL_LUDO"
    const val TCP_PORT = 8888
    const val UDP_VOICE_PORT = 8889
    const val P2P_DEFAULT_HOST_IP = "192.168.49.1"
    const val LOHS_DEFAULT_HOST_IP = "192.168.43.1"
    const val SERVICE_TYPE_NSD = "_royalludo._tcp."
    const val SERVICE_TYPE_P2P = "_royalludo._tcp"
    const val SERVICE_INSTANCE_PREFIX = "RoyalLudo-"
}

data class QrPayload(
    val app: String = HotspotConstants.APP_SIGNATURE,
    val ip: String,
    val port: Int = HotspotConstants.TCP_PORT,
    val room: String,
    val ssid: String = "",
    val password: String = "",
    val transport: String = "P2P", // "P2P" (Wi-Fi Direct) or "LOHS" (LocalOnlyHotspot)
    val hostName: String = "",
)

data class NearbyRoom(
    val id: String,
    val hostName: String,
    val roomCode: String,
    val modeLabel: String = "",
    val deviceAddress: String = "",
    val ip: String = HotspotConstants.P2P_DEFAULT_HOST_IP,
    val port: Int = HotspotConstants.TCP_PORT,
    val transport: String = "P2P", // "P2P" or "NSD"
    val ssid: String = "",
    val password: String = "",
)

fun requiredNearbyPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.NEARBY_WIFI_DEVICES,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

fun hasNearbyPermissions(context: Context): Boolean =
    requiredNearbyPermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

data class LobbyPlayer(
    val id: String,
    val name: String,
    val color: String,
    val isHost: Boolean,
)

data class WireDieSlot(
    val value: Int,
    val isUsed: Boolean = false,
)

data class WireToken(
    val id: String,
    val owner: String,
    val index: Int,
    val zone: String,
    val progress: Int,
    val trackIndex: Int,
    val capturedBy: String? = null,
    val joriId: String? = null,
    val justSplit: Boolean = false,
)

data class WirePlayer(
    val color: String,
    val isAi: Boolean,
    val hasKilled: Boolean,
    val canTransferRolls: Boolean,
    val finishedCount: Int,
    val tokens: List<WireToken>,
    val hostagesHeldIds: List<String>,
    val playerName: String? = null,
)

data class WireMoveOption(
    val kind: String, // "MOVE" or "RESCUE"
    val actingColor: String,
    val tokenId: String? = null,
    val stepsToAdvance: Int = 0,
    val targetZone: String? = null,
    val targetTrackIndex: Int = -1,
    val targetProgress: Int = -1,
    val willLoopAround: Boolean = false,
    val willCaptureIds: List<String> = emptyList(),
    val willFormJori: Boolean = false,
    val isJoriMove: Boolean = false,
    val pairedTokenId: String? = null,
    val hostageTokenId: String? = null,
    val captorColor: String? = null,
    val landsOnBaseFallback: Boolean = false,
)

data class WireToast(
    val id: Long,
    val message: String,
    val accent: String? = null,
    val iconType: String = "INFO",
)

data class WireStepAnim(
    val tokenIds: List<String>,
    val owner: String,
    val isJori: Boolean,
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val hopFraction: Float,
)

data class WireJoriOffer(
    val owner: String,
    val trackIndex: Int,
    val tokenIds: List<String>,
)

data class WireGameState(
    val mode: String,
    val diceMode: String,
    val players: List<WirePlayer>,
    val turnOrder: List<String>,
    val currentTurnColor: String,
    val phase: String,
    val diceValue: Int,
    val diceSlots: List<WireDieSlot>,
    val selectedDieIndex: Int,
    val pendingBonusRoll: Boolean,
    val consecutiveSixes: Int,
    val turnSixCount: Int,
    val killedThisTurnTokenId: String? = null,
    val legalMoves: List<WireMoveOption>,
    val splittableJoriIds: List<String>,
    val formableJoriOffers: List<WireJoriOffer> = emptyList(),
    val pendingJoriChoice: WireJoriOffer? = null,
    val showRescuePicker: Boolean,
    val winnerColors: List<String>,
    val winnerLabel: String,
    val toast: WireToast? = null,
    val toastCounter: Long,
    val lastSoundId: Long? = null,
    val lastSoundCue: String? = null,
    val soundCounter: Long,
    val lastMoveDescription: String,
    val activeMoveTokenOwner: String,
)

data class HotspotPacket(
    val type: String,
    val senderId: String? = null,
    val name: String? = null,
    val room: String? = null,
    val mode: String? = null,
    val diceMode: String? = null,
    val assignedColor: String? = null,
    val lobbyPlayers: List<LobbyPlayer>? = null,
    val peerIps: List<String>? = null,
    val state: WireGameState? = null,
    val stepAnim: WireStepAnim? = null,
    val dieIndex: Int? = null,
    val tokenId: String? = null,
    val hostageTokenId: String? = null,
    val captorColor: String? = null,
    val joriId: String? = null,
    val joriOffer: WireJoriOffer? = null,
    val message: String? = null,
    val error: String? = null,
)

object HotspotJson {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val packetAdapter = moshi.adapter(HotspotPacket::class.java)
    val qrAdapter = moshi.adapter(QrPayload::class.java)

    fun encodePacket(packet: HotspotPacket): String = packetAdapter.toJson(packet)
    fun decodePacket(json: String): HotspotPacket? = runCatching { packetAdapter.fromJson(json) }.getOrNull()

    fun encodeQr(payload: QrPayload): String = qrAdapter.toJson(payload)
    fun decodeQr(json: String): QrPayload? {
        val parsed = runCatching { qrAdapter.fromJson(json) }.getOrNull() ?: return null
        return if (parsed.app == HotspotConstants.APP_SIGNATURE && parsed.ip.isNotBlank()) parsed else null
    }
}

fun GameState.toWire(): WireGameState = WireGameState(
    mode = mode.name,
    diceMode = diceMode.name,
    players = players.values.map { p ->
        WirePlayer(
            color = p.color.name,
            isAi = p.isAi,
            hasKilled = p.hasKilled,
            canTransferRolls = p.canTransferRolls,
            finishedCount = p.finishedCount,
            tokens = p.tokens.map { t ->
                WireToken(
                    id = t.id,
                    owner = t.owner.name,
                    index = t.index,
                    zone = t.zone.name,
                    progress = t.progress,
                    trackIndex = t.trackIndex,
                    capturedBy = t.capturedBy?.name,
                    joriId = t.joriId,
                    justSplit = t.justSplit,
                )
            },
            hostagesHeldIds = p.hostagesHeldIds,
            playerName = p.playerName,
        )
    },
    turnOrder = turnOrder.map { it.name },
    currentTurnColor = currentTurnColor.name,
    phase = phase.name,
    diceValue = diceValue,
    diceSlots = diceSlots.map { WireDieSlot(it.value, it.isUsed) },
    selectedDieIndex = selectedDieIndex,
    pendingBonusRoll = pendingBonusRoll,
    consecutiveSixes = consecutiveSixes,
    turnSixCount = turnSixCount,
    killedThisTurnTokenId = killedThisTurnTokenId,
    legalMoves = legalMoves.map { m ->
        when (m) {
            is MoveOption.MoveToken -> WireMoveOption(
                kind = "MOVE",
                actingColor = m.actingColor.name,
                tokenId = m.tokenId,
                stepsToAdvance = m.stepsToAdvance,
                targetZone = m.targetZone.name,
                targetTrackIndex = m.targetTrackIndex,
                targetProgress = m.targetProgress,
                willLoopAround = m.willLoopAround,
                willCaptureIds = m.willCaptureIds,
                willFormJori = m.willFormJori,
                isJoriMove = m.isJoriMove,
                pairedTokenId = m.pairedTokenId,
            )
            is MoveOption.RescueHostage -> WireMoveOption(
                kind = "RESCUE",
                actingColor = m.actingColor.name,
                hostageTokenId = m.hostageTokenId,
                captorColor = m.captorColor.name,
                landsOnBaseFallback = m.landsOnBaseFallback,
            )
        }
    },
    splittableJoriIds = splittableJoriIds,
    formableJoriOffers = formableJoriOffers.map { WireJoriOffer(it.owner.name, it.trackIndex, it.tokenIds) },
    pendingJoriChoice = pendingJoriChoice?.let { WireJoriOffer(it.owner.name, it.trackIndex, it.tokenIds) },
    showRescuePicker = showRescuePicker,
    winnerColors = winnerColors.map { it.name },
    winnerLabel = winnerLabel,
    toast = toast?.let { WireToast(it.id, it.message, it.accent?.name, it.iconType.name) },
    toastCounter = toastCounter,
    lastSoundId = lastSound?.first,
    lastSoundCue = lastSound?.second?.name,
    soundCounter = soundCounter,
    lastMoveDescription = lastMoveDescription,
    activeMoveTokenOwner = activeMoveTokenOwner.name,
)

fun WireGameState.toGameState(): GameState = GameState(
    mode = runCatching { GameMode.valueOf(mode) }.getOrDefault(GameMode.TWO_PLAYER),
    diceMode = runCatching { DiceMode.valueOf(diceMode) }.getOrDefault(DiceMode.ONE_DIE),
    players = players.associate { wp ->
        val c = PlayerColor.valueOf(wp.color)
        c to PlayerState(
            color = c,
            isAi = wp.isAi,
            hasKilled = wp.hasKilled,
            canTransferRolls = wp.canTransferRolls,
            finishedCount = wp.finishedCount,
            tokens = wp.tokens.map { wt ->
                Token(
                    id = wt.id,
                    owner = PlayerColor.valueOf(wt.owner),
                    index = wt.index,
                    zone = TokenZone.valueOf(wt.zone),
                    progress = wt.progress,
                    trackIndex = wt.trackIndex,
                    capturedBy = wt.capturedBy?.let { PlayerColor.valueOf(it) },
                    joriId = wt.joriId,
                    justSplit = wt.justSplit,
                )
            },
            hostagesHeldIds = wp.hostagesHeldIds,
            playerName = wp.playerName,
        )
    },
    turnOrder = turnOrder.map { PlayerColor.valueOf(it) },
    currentTurnColor = PlayerColor.valueOf(currentTurnColor),
    phase = runCatching { TurnPhase.valueOf(phase) }.getOrDefault(TurnPhase.ROLL),
    diceValue = diceValue,
    diceSlots = diceSlots.map { DieSlot(it.value, it.isUsed) },
    selectedDieIndex = selectedDieIndex,
    pendingBonusRoll = pendingBonusRoll,
    consecutiveSixes = consecutiveSixes,
    turnSixCount = turnSixCount,
    killedThisTurnTokenId = killedThisTurnTokenId,
    legalMoves = legalMoves.mapNotNull { wm ->
        val actor = runCatching { PlayerColor.valueOf(wm.actingColor) }.getOrNull() ?: return@mapNotNull null
        if (wm.kind == "RESCUE" && wm.hostageTokenId != null && wm.captorColor != null) {
            MoveOption.RescueHostage(
                actingColor = actor,
                hostageTokenId = wm.hostageTokenId,
                captorColor = PlayerColor.valueOf(wm.captorColor),
                landsOnBaseFallback = wm.landsOnBaseFallback,
            )
        } else if (wm.kind == "MOVE" && wm.tokenId != null && wm.targetZone != null) {
            MoveOption.MoveToken(
                actingColor = actor,
                tokenId = wm.tokenId,
                stepsToAdvance = wm.stepsToAdvance,
                targetZone = TokenZone.valueOf(wm.targetZone),
                targetTrackIndex = wm.targetTrackIndex,
                targetProgress = wm.targetProgress,
                willLoopAround = wm.willLoopAround,
                willCaptureIds = wm.willCaptureIds,
                willFormJori = wm.willFormJori,
                isJoriMove = wm.isJoriMove,
                pairedTokenId = wm.pairedTokenId,
            )
        } else null
    },
    splittableJoriIds = splittableJoriIds,
    formableJoriOffers = formableJoriOffers.mapNotNull { w ->
        runCatching { JoriOffer(PlayerColor.valueOf(w.owner), w.trackIndex, w.tokenIds) }.getOrNull()
    },
    pendingJoriChoice = pendingJoriChoice?.let { w ->
        runCatching { JoriOffer(PlayerColor.valueOf(w.owner), w.trackIndex, w.tokenIds) }.getOrNull()
    },
    showRescuePicker = showRescuePicker,
    winnerColors = winnerColors.map { PlayerColor.valueOf(it) },
    winnerLabel = winnerLabel,
    toast = toast?.let {
        ToastEvent(
            id = it.id,
            message = it.message,
            accent = it.accent?.let { c -> runCatching { PlayerColor.valueOf(c) }.getOrNull() },
            iconType = runCatching { ToastIconType.valueOf(it.iconType) }.getOrDefault(ToastIconType.INFO),
        )
    },
    toastCounter = toastCounter,
    lastSound = let {
        val id = lastSoundId
        val cue = lastSoundCue
        if (id != null && cue != null) {
            runCatching { Pair(id, SoundCue.valueOf(cue)) }.getOrNull()
        } else null
    },
    soundCounter = soundCounter,
    lastMoveDescription = lastMoveDescription,
    activeMoveTokenOwner = PlayerColor.valueOf(activeMoveTokenOwner),
)

fun StepAnimationState.toWire(): WireStepAnim = WireStepAnim(
    tokenIds = tokenIds.toList(),
    owner = owner.name,
    isJori = isJori,
    fromX = fromGrid.first,
    fromY = fromGrid.second,
    toX = toGrid.first,
    toY = toGrid.second,
    hopFraction = hopFraction,
)

fun WireStepAnim.toDomain(): StepAnimationState = StepAnimationState(
    tokenIds = tokenIds.toSet(),
    owner = PlayerColor.valueOf(owner),
    isJori = isJori,
    fromGrid = Pair(fromX, fromY),
    toGrid = Pair(toX, toY),
    hopFraction = hopFraction,
)

/**
 * Finds the best local IPv4 address for hosting on an Android Wi-Fi Hotspot or LAN.
 * Ignores cellular interfaces (rmnet, ccmni, pdp), prioritizes hotspot/Wi-Fi interfaces
 * (ap0, swlan0, wlan0, tether) and 192.168./172. subnets, and falls back to 192.168.43.1.
 */
fun getLocalIpAddress(): String {
    val candidates = mutableListOf<Pair<Int, String>>()
    runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            if (!nif.isUp || nif.isLoopback) continue
            val name = nif.name.lowercase()
            // 1. Ignore cellular data interfaces
            if (name.contains("rmnet") || name.contains("ccmni") || name.contains("pdp")) continue

            val isHotspotIface = name.contains("ap0") ||
                name.contains("softap") ||
                name.contains("swlan") ||
                name.contains("tether") ||
                name.startsWith("ap")
            val isWifiIface = name.contains("wlan")

            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr !is Inet4Address || addr.isLoopbackAddress) continue
                val ip = addr.hostAddress ?: continue
                // 2. Prioritize hotspot/Wi-Fi interfaces and 192.168. / 172. private IPv4 ranges
                val is192 = ip.startsWith("192.168.")
                val is172 = ip.startsWith("172.")
                val score = when {
                    ip.startsWith("192.168.43.") -> 110
                    isHotspotIface && is192 -> 100
                    isHotspotIface && is172 -> 90
                    isWifiIface && is192 -> 85
                    isWifiIface && is172 -> 75
                    is192 -> 65
                    is172 -> 55
                    isHotspotIface || isWifiIface -> 45
                    else -> continue // Ignore unrelated non-hotspot/cellular ranges such as 10.x.x.x
                }
                candidates.add(score to ip)
            }
        }
    }
    // 3. Fallback to default Android hotspot IP if no valid local hotspot IPv4 is found
    return candidates.maxByOrNull { it.first }?.second ?: "192.168.43.1"
}

fun findLocalHotspotIp(): String = getLocalIpAddress()
