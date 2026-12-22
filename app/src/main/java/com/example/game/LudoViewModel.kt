package com.example.game

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AppRoute {
    MENU,
    HISTORY,
    HOTSPOT_HOME,
    HOTSPOT_HOST,
    HOTSPOT_JOIN,
    GAME,
}

class LudoViewModel : ViewModel(), HotspotListener {

    private val soundEffects = SoundEffects()
    private val rng = Random(System.currentTimeMillis())

    private val _route = MutableStateFlow(AppRoute.MENU)
    val route: StateFlow<AppRoute> = _route.asStateFlow()

    private val _selectedDiceMode = MutableStateFlow(DiceMode.ONE_DIE)
    val selectedDiceMode: StateFlow<DiceMode> = _selectedDiceMode.asStateFlow()

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _showRulesDialog = MutableStateFlow(false)
    val showRulesDialog: StateFlow<Boolean> = _showRulesDialog.asStateFlow()

    private val _showAboutDialog = MutableStateFlow(false)
    val showAboutDialog: StateFlow<Boolean> = _showAboutDialog.asStateFlow()

    private val _playerNames = MutableStateFlow(PlayerColor.entries.associateWith { it.displayName })
    val playerNames: StateFlow<Map<PlayerColor, String>> = _playerNames.asStateFlow()

    private val _matchHistory = MutableStateFlow<List<MatchHistoryEntry>>(emptyList())
    val matchHistory: StateFlow<List<MatchHistoryEntry>> = _matchHistory.asStateFlow()

    private var royalPrefs: RoyalPrefs? = null
    private var recordedHistoryForCurrentMatch = false

    private val _gameState = MutableStateFlow(LudoEngine.createInitialState(GameMode.VS_AI, DiceMode.ONE_DIE))
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _stepAnimation = MutableStateFlow<StepAnimationState?>(null)
    val stepAnimation: StateFlow<StepAnimationState?> = _stepAnimation.asStateFlow()

    private val _isHotspotMatch = MutableStateFlow(false)
    val isHotspotMatch: StateFlow<Boolean> = _isHotspotMatch.asStateFlow()

    private val _hotspotLocalColor = MutableStateFlow<PlayerColor?>(null)
    val hotspotLocalColor: StateFlow<PlayerColor?> = _hotspotLocalColor.asStateFlow()

    private val hotspotManager = HotspotManager(this)
    val hotspotState: StateFlow<HotspotUiState> = hotspotManager.uiState

    private val voiceChatManager = VoiceChatManager()
    val voiceMuted: StateFlow<Boolean> = voiceChatManager.isMuted
    val voiceSpeakerOn: StateFlow<Boolean> = voiceChatManager.isSpeakerOn
    val voiceActive: StateFlow<Boolean> = voiceChatManager.isActive

    fun attachContext(context: Context) {
        hotspotManager.attachContext(context)
    }

    fun attachPrefs(prefs: RoyalPrefs) {
        if (royalPrefs != null) return
        royalPrefs = prefs
        _playerNames.value = prefs.loadPlayerNames()
        _matchHistory.value = prefs.loadMatchHistory()
        hotspotManager.setLocalName(prefs.loadHotspotPlayerName())
    }

    fun updatePlayerName(color: PlayerColor, name: String) {
        val cleaned = name.take(16)
        val effective = cleaned.trim().ifBlank { color.displayName }
        _playerNames.update { it + (color to effective) }
        royalPrefs?.savePlayerName(color, effective)
        if (color == PlayerColor.RED) {
            royalPrefs?.saveHotspotPlayerName(effective)
            hotspotManager.setLocalName(effective)
        }
    }

    fun openHistory() {
        royalPrefs?.let { _matchHistory.value = it.loadMatchHistory() }
        _route.value = AppRoute.HISTORY
    }

    fun clearMatchHistory() {
        royalPrefs?.clearMatchHistory()
        _matchHistory.value = emptyList()
    }

    fun openAbout(show: Boolean) {
        _showAboutDialog.value = show
    }

    private var turnJob: Job? = null
    private var lastPlayedSoundId: Long = 0L

    fun selectDiceMode(diceMode: DiceMode) {
        _selectedDiceMode.value = diceMode
    }

    fun startGame(mode: GameMode) {
        turnJob?.cancel()
        hotspotManager.stopAll()
        voiceChatManager.stop()
        _isHotspotMatch.value = false
        _hotspotLocalColor.value = null
        _stepAnimation.value = null
        recordedHistoryForCurrentMatch = false
        lastPlayedSoundId = 0L

        val initial = LudoEngine.createInitialState(mode, _selectedDiceMode.value, _playerNames.value)
        _gameState.value = initial
        _route.value = AppRoute.GAME
        _showRulesDialog.value = false
        maybeScheduleAiStep(initial)
    }

    fun openHotspotHome() {
        _route.value = AppRoute.HOTSPOT_HOME
    }

    fun setPlayerName(name: String) {
        val cleaned = name.trim().take(16).ifBlank { "Player" }
        hotspotManager.setLocalName(cleaned)
        royalPrefs?.saveHotspotPlayerName(cleaned)
    }

    fun openCreateHotspotRoom() {
        hotspotManager.startHosting(GameMode.TWO_PLAYER, _selectedDiceMode.value)
        _route.value = AppRoute.HOTSPOT_HOST
    }

    fun openJoinHotspotRoom() {
        hotspotManager.clearError()
        _route.value = AppRoute.HOTSPOT_JOIN
    }

    fun updateHostLobbySettings(mode: GameMode, diceMode: DiceMode) {
        _selectedDiceMode.value = diceMode
        hotspotManager.updateHostSettings(mode, diceMode)
    }

    fun startHotspotDiscovery() {
        hotspotManager.startDiscovery()
    }

    fun stopHotspotDiscovery() {
        hotspotManager.stopDiscovery()
    }

    fun joinNearbyRoom(room: NearbyRoom) {
        hotspotManager.joinNearbyRoom(room)
    }

    fun joinHotspotFromQr(payload: QrPayload) {
        hotspotManager.joinFromQr(payload)
    }

    fun joinHotspotRoom(ip: String, port: Int = HotspotConstants.TCP_PORT, roomCode: String = "") {
        hotspotManager.joinRoom(ip, port, roomCode)
    }

    fun startHotspotMatch() {
        val hs = hotspotManager.uiState.value
        if (hs.role != HotspotRole.HOST || !hs.canStartMatch) return

        turnJob?.cancel()
        _stepAnimation.value = null
        recordedHistoryForCurrentMatch = false
        lastPlayedSoundId = 0L

        val names = hotspotManager.buildPlayerNamesMap()
        val initial = LudoEngine.createInitialState(hs.selectedMode, hs.selectedDiceMode, names)
        _isHotspotMatch.value = true
        _hotspotLocalColor.value = hs.localColor
        _gameState.value = initial
        _route.value = AppRoute.GAME
        _showRulesDialog.value = false

        hotspotManager.broadcastStartMatch(initial)
        voiceChatManager.updatePeerIps(hs.peerIps)
        voiceChatManager.start(isHost = true, targetHostIp = hs.hostIp)
    }

    fun clearHotspotError() {
        hotspotManager.clearError()
    }

    fun leaveHotspotToMenu() {
        turnJob?.cancel()
        hotspotManager.stopAll()
        voiceChatManager.stop()
        _isHotspotMatch.value = false
        _hotspotLocalColor.value = null
        _stepAnimation.value = null
        _route.value = AppRoute.MENU
    }

    fun returnToMenu() {
        turnJob?.cancel()
        if (_isHotspotMatch.value) {
            hotspotManager.stopAll()
            voiceChatManager.stop()
            _isHotspotMatch.value = false
            _hotspotLocalColor.value = null
        }
        _stepAnimation.value = null
        _route.value = AppRoute.MENU
    }

    fun restartMatch() {
        if (!_isHotspotMatch.value) {
            startGame(_gameState.value.mode)
            return
        }
        val hs = hotspotManager.uiState.value
        if (hs.role == HotspotRole.HOST) {
            startHotspotMatch()
        } else {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_RESTART"))
        }
    }

    fun toggleSound() {
        val next = !_soundEnabled.value
        _soundEnabled.value = next
        soundEffects.enabled = next
    }

    fun openRules(show: Boolean) {
        _showRulesDialog.value = show
    }

    fun dismissToast() {
        _gameState.update { it.copy(toast = null) }
    }

    fun openRescuePicker(show: Boolean) {
        _gameState.update { it.copy(showRescuePicker = show) }
    }

    // --- Voice Chat controls ---

    fun updateMicPermission(granted: Boolean) {
        voiceChatManager.updateMicPermission(granted)
    }

    /** Returns false if RECORD_AUDIO permission must be requested first. */
    fun toggleVoiceMute(): Boolean = voiceChatManager.toggleMute()

    fun toggleVoiceSpeaker() {
        voiceChatManager.toggleSpeaker()
    }

    // --- Turn Ownership Helpers ---

    private fun canLocalActNow(state: GameState): Boolean {
        if (state.currentPlayer?.isAi == true) return false
        if (_isHotspotMatch.value) {
            val localColor = _hotspotLocalColor.value ?: return false
            return state.currentTurnColor == localColor
        }
        return true
    }

    private fun commitState(next: GameState, broadcast: Boolean = true) {
        _gameState.value = next
        playNewSound(next)
        if (next.phase == TurnPhase.GAME_OVER && !recordedHistoryForCurrentMatch) {
            recordedHistoryForCurrentMatch = true
            recordCompletedMatch(next)
        }
        if (broadcast && _isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.HOST) {
            hotspotManager.broadcastState(next)
        }
    }

    private fun recordCompletedMatch(state: GameState) {
        val prefs = royalPrefs ?: return
        val names = state.turnOrder.map { state.players[it]?.displayLabel ?: it.displayName }
        val entry = MatchHistoryEntry(
            modeTitle = if (_isHotspotMatch.value) "Hotspot · ${state.mode.title}" else state.mode.title,
            diceModeLabel = state.diceMode.label,
            playerNames = names,
            winnerLabel = state.winnerLabel.ifBlank { "Match Finished" },
            isHotspot = _isHotspotMatch.value,
        )
        _matchHistory.value = prefs.addMatchHistoryEntry(entry)
    }

    // --- Player Actions ---

    fun onDieSelected(dieIndex: Int) {
        val current = _gameState.value
        if (!canLocalActNow(current)) return
        if (current.phase == TurnPhase.ROLL) {
            rollDice()
            return
        }
        if (current.phase == TurnPhase.MOVING) {
            if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
                hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_SELECT_DIE", dieIndex = dieIndex))
                return
            }
            val updated = LudoEngine.selectDie(current, dieIndex)
            commitState(updated)
        }
    }

    fun rollDice() {
        val current = _gameState.value
        if (current.phase != TurnPhase.ROLL) return
        if (!canLocalActNow(current)) return

        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_ROLL"))
            return
        }
        performDiceRoll()
    }

    private fun performDiceRoll() {
        val startState = _gameState.value
        if (startState.phase != TurnPhase.ROLL) return
        val dieCount = startState.diceMode.dieCount

        turnJob?.cancel()
        soundEffects.play(SoundCue.DICE_ROLL)
        commitState(startState.copy(phase = TurnPhase.ROLLING))

        turnJob = viewModelScope.launch {
            // Smooth ~785ms dice rolling flicker
            repeat(10) { frame ->
                val flickerSlots = List(dieCount) { DieSlot(rng.nextInt(1, 7), isUsed = false) }
                val rollingState = _gameState.value.copy(
                    diceValue = flickerSlots.first().value,
                    diceSlots = flickerSlots,
                )
                commitState(rollingState, broadcast = frame % 2 == 0)
                delay(65L + frame * 3L)
            }
            // Final landed dice shown clearly with a ~450ms pause before moving/advancing
            val finalRolls = List(dieCount) { rng.nextInt(1, 7) }
            val landedSlots = finalRolls.map { DieSlot(it, isUsed = false) }
            commitState(
                _gameState.value.copy(
                    diceValue = finalRolls.first(),
                    diceSlots = landedSlots,
                ),
            )
            delay(450L)

            val afterRoll = LudoEngine.applyDiceRollValues(_gameState.value, finalRolls)
            commitState(afterRoll)
            maybeScheduleAiStep(afterRoll)
        }
    }

    fun onTokenTapped(tokenId: String) {
        val current = _gameState.value
        if (current.phase != TurnPhase.MOVING) return
        if (!canLocalActNow(current)) return

        val match = current.legalMoves.filterIsInstance<MoveOption.MoveToken>().firstOrNull {
            it.tokenId == tokenId || it.pairedTokenId == tokenId
        } ?: return

        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_MOVE", tokenId = tokenId))
            return
        }
        executeMove(match)
    }

    fun onRescueSelected(option: MoveOption.RescueHostage) {
        val current = _gameState.value
        if (current.phase != TurnPhase.MOVING) return
        if (!canLocalActNow(current)) return

        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(
                HotspotPacket(
                    type = "ACTION_RESCUE",
                    hostageTokenId = option.hostageTokenId,
                    captorColor = option.captorColor.name,
                )
            )
            return
        }
        executeMove(option)
    }

    fun onSplitJoriClicked(joriId: String) {
        val current = _gameState.value
        if (!canLocalActNow(current)) return
        if (current.phase != TurnPhase.ROLL && current.phase != TurnPhase.MOVING) return

        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_SPLIT", joriId = joriId))
            return
        }
        val afterSplit = LudoEngine.splitJori(current, joriId)
        commitState(afterSplit)
    }

    fun onMakeJoriChosen(offer: JoriOffer) {
        val current = _gameState.value
        if (!canLocalActNow(current)) return
        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(
                HotspotPacket(
                    type = "ACTION_FORM_JORI",
                    joriOffer = WireJoriOffer(offer.owner.name, offer.trackIndex, offer.tokenIds),
                )
            )
            return
        }
        val after = LudoEngine.formJori(current, offer)
        commitState(after)
        maybeScheduleAiStep(after)
    }

    fun onKeepSeparateChosen() {
        val current = _gameState.value
        if (!canLocalActNow(current)) return
        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_KEEP_SEPARATE"))
            return
        }
        val after = LudoEngine.declineJoriChoice(current)
        commitState(after)
        maybeScheduleAiStep(after)
    }

    fun onPassBlockedTurn() {
        val current = _gameState.value
        if (current.phase != TurnPhase.MOVING) return
        if (!canLocalActNow(current)) return
        if (current.legalMoves.isNotEmpty()) return

        if (_isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.CLIENT) {
            hotspotManager.sendClientAction(HotspotPacket(type = "ACTION_PASS"))
            return
        }
        val after = LudoEngine.passTurnIfNoMoves(current)
        commitState(after)
        maybeScheduleAiStep(after)
    }

    private fun executeMove(option: MoveOption) {
        val preState = _gameState.value
        if (option !is MoveOption.MoveToken) {
            val after = LudoEngine.applyMove(preState, option)
            commitState(after)
            maybeScheduleAiStep(after)
            return
        }

        val hopPath = LudoEngine.computeHopPath(preState, option)
        if (hopPath.size < 2) {
            val after = LudoEngine.applyMove(preState, option)
            commitState(after)
            maybeScheduleAiStep(after)
            return
        }

        turnJob?.cancel()
        val animatingIds = buildSet {
            add(option.tokenId)
            option.pairedTokenId?.let { add(it) }
        }
        val animState = preState.copy(phase = TurnPhase.ANIMATING)
        commitState(animState)

        turnJob = viewModelScope.launch {
            val isHostBroadcast = _isHotspotMatch.value && hotspotManager.uiState.value.role == HotspotRole.HOST
            // Hop smoothly step-by-step (~280ms per tile)
            for (seg in 0 until hopPath.size - 1) {
                val from = hopPath[seg]
                val to = hopPath[seg + 1]
                soundEffects.play(SoundCue.MOVE_STEP)
                val ticks = 10
                for (tick in 0..ticks) {
                    val fraction = tick.toFloat() / ticks.toFloat()
                    val stepAnim = StepAnimationState(
                        tokenIds = animatingIds,
                        owner = option.actingColor,
                        isJori = option.isJoriMove,
                        fromGrid = from,
                        toGrid = to,
                        hopFraction = fraction,
                    )
                    _stepAnimation.value = stepAnim
                    if (isHostBroadcast && tick % 2 == 0) {
                        hotspotManager.broadcastStepAnim(stepAnim)
                    }
                    delay(28L)
                }
            }
            _stepAnimation.value = null
            if (isHostBroadcast) {
                hotspotManager.broadcastStepAnim(null)
            }

            val after = LudoEngine.applyMove(preState, option)
            commitState(after)
            maybeScheduleAiStep(after)
        }
    }

    private fun executeAiDecision() {
        val state = _gameState.value
        if (state.phase != TurnPhase.MOVING) return
        if (state.currentPlayer?.isAi != true) return

        val actor = state.activeMoveTokenOwner
        val splitJoriId = LudoAi.shouldSplitJori(state, actor)
        if (splitJoriId != null) {
            val splitState = LudoEngine.splitJori(state, splitJoriId)
            commitState(splitState)
            turnJob = viewModelScope.launch {
                delay(860L)
                val updated = _gameState.value
                val best = LudoAi.chooseBestAction(updated)
                if (best != null) {
                    val selected = LudoEngine.selectDie(updated, best.dieIndex)
                    commitState(selected)
                    executeMove(best.move)
                } else {
                    val passed = LudoEngine.passTurnIfNoMoves(updated)
                    commitState(passed)
                    maybeScheduleAiStep(passed)
                }
            }
            return
        }

        val best = LudoAi.chooseBestAction(state)
        if (best != null) {
            val selected = LudoEngine.selectDie(state, best.dieIndex)
            commitState(selected)
            executeMove(best.move)
        } else {
            val passed = LudoEngine.passTurnIfNoMoves(state)
            commitState(passed)
            maybeScheduleAiStep(passed)
        }
    }

    private fun maybeScheduleAiStep(state: GameState) {
        if (state.phase == TurnPhase.GAME_OVER) return
        if (state.currentPlayer?.isAi != true) return

        // If AI lands on a Safe Stop with a friendly token, let AI choose cleanly (keep separate by default so it stays nimble)
        if (state.pendingJoriChoice != null) {
            turnJob?.cancel()
            turnJob = viewModelScope.launch {
                delay(420L)
                val updated = LudoEngine.declineJoriChoice(_gameState.value)
                commitState(updated)
                maybeScheduleAiStep(updated)
            }
            return
        }

        turnJob?.cancel()
        when (state.phase) {
            TurnPhase.ROLL -> {
                turnJob = viewModelScope.launch {
                    delay(920L)
                    performDiceRoll()
                }
            }
            TurnPhase.MOVING -> {
                turnJob = viewModelScope.launch {
                    delay(880L)
                    executeAiDecision()
                }
            }
            else -> Unit
        }
    }

    private fun playNewSound(state: GameState) {
        val pair = state.lastSound ?: return
        if (pair.first > lastPlayedSoundId) {
            lastPlayedSoundId = pair.first
            soundEffects.play(pair.second)
        }
    }

    // --- HotspotListener callbacks (Host & Client) ---

    override fun onClientAction(senderColor: PlayerColor, packet: HotspotPacket) {
        viewModelScope.launch {
            val current = _gameState.value
            if (current.currentTurnColor != senderColor) return@launch

            when (packet.type) {
                "ACTION_ROLL" -> {
                    if (current.phase == TurnPhase.ROLL) performDiceRoll()
                }
                "ACTION_SELECT_DIE" -> {
                    val idx = packet.dieIndex ?: return@launch
                    if (current.phase == TurnPhase.MOVING) {
                        commitState(LudoEngine.selectDie(current, idx))
                    }
                }
                "ACTION_MOVE" -> {
                    val tid = packet.tokenId ?: return@launch
                    if (current.phase != TurnPhase.MOVING) return@launch
                    val move = current.legalMoves.filterIsInstance<MoveOption.MoveToken>().firstOrNull {
                        it.tokenId == tid || it.pairedTokenId == tid
                    } ?: return@launch
                    executeMove(move)
                }
                "ACTION_RESCUE" -> {
                    val hid = packet.hostageTokenId ?: return@launch
                    if (current.phase != TurnPhase.MOVING) return@launch
                    val rescue = current.legalMoves.filterIsInstance<MoveOption.RescueHostage>().firstOrNull {
                        it.hostageTokenId == hid
                    } ?: return@launch
                    executeMove(rescue)
                }
                "ACTION_SPLIT" -> {
                    val jid = packet.joriId ?: return@launch
                    if (current.phase == TurnPhase.ROLL || current.phase == TurnPhase.MOVING) {
                        commitState(LudoEngine.splitJori(current, jid))
                    }
                }
                "ACTION_FORM_JORI" -> {
                    val w = packet.joriOffer ?: return@launch
                    val offer = runCatching {
                        JoriOffer(PlayerColor.valueOf(w.owner), w.trackIndex, w.tokenIds)
                    }.getOrNull() ?: return@launch
                    commitState(LudoEngine.formJori(current, offer))
                }
                "ACTION_KEEP_SEPARATE" -> {
                    commitState(LudoEngine.declineJoriChoice(current))
                }
                "ACTION_PASS" -> {
                    if (current.phase == TurnPhase.MOVING && current.legalMoves.isEmpty()) {
                        commitState(LudoEngine.passTurnIfNoMoves(current))
                    }
                }
                "ACTION_RESTART" -> {
                    startHotspotMatch()
                }
            }
        }
    }

    override fun onRemoteMatchStarted(state: GameState, localColor: PlayerColor?, peerIps: List<String>) {
        viewModelScope.launch {
            turnJob?.cancel()
            lastPlayedSoundId = 0L
            recordedHistoryForCurrentMatch = false
            _stepAnimation.value = null
            _isHotspotMatch.value = true
            _hotspotLocalColor.value = localColor
            _gameState.value = state
            _route.value = AppRoute.GAME
            _showRulesDialog.value = false

            val hostIp = hotspotManager.uiState.value.hostIp
            if (hostIp.isNotBlank()) {
                voiceChatManager.start(
                    isHost = false,
                    targetHostIp = hostIp,
                    boundNetwork = hotspotManager.activeBoundNetwork,
                )
            }
        }
    }

    override fun onRemoteState(state: GameState) {
        viewModelScope.launch {
            _gameState.value = state
            playNewSound(state)
            if (state.phase == TurnPhase.GAME_OVER && !recordedHistoryForCurrentMatch) {
                recordedHistoryForCurrentMatch = true
                recordCompletedMatch(state)
            }
        }
    }

    override fun onRemoteStepAnim(anim: StepAnimationState?) {
        viewModelScope.launch {
            val prev = _stepAnimation.value
            _stepAnimation.value = anim
            if (anim != null && (prev == null || prev.fromGrid != anim.fromGrid || prev.toGrid != anim.toGrid)) {
                soundEffects.play(SoundCue.MOVE_STEP)
            }
        }
    }

    override fun onHostDisconnected(reason: String) {
        viewModelScope.launch {
            if (_route.value == AppRoute.GAME && _isHotspotMatch.value) {
                val updated = LudoEngine.pushToast(_gameState.value, reason, null, ToastIconType.INFO)
                _gameState.value = updated
            }
            voiceChatManager.stop()
        }
    }

    override fun onPeerIpsChanged(ips: List<String>) {
        voiceChatManager.updatePeerIps(ips)
    }

    override fun onCleared() {
        super.onCleared()
        hotspotManager.release()
        voiceChatManager.release()
    }
}
