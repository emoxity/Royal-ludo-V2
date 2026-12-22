package com.example.game

object LudoEngine {

    fun createInitialState(
        mode: GameMode,
        diceMode: DiceMode = DiceMode.ONE_DIE,
        playerNames: Map<PlayerColor, String> = emptyMap(),
    ): GameState {
        val players = mode.activeColors.associateWith { color ->
            PlayerState(
                color = color,
                isAi = color in mode.aiColors,
                playerName = playerNames[color],
                tokens = List(4) { idx ->
                    Token(
                        id = "${color.name}_$idx",
                        owner = color,
                        index = idx,
                        zone = TokenZone.BASE,
                    )
                },
            )
        }
        val first = mode.activeColors.first()
        val initialSlots = List(diceMode.dieCount) { DieSlot(6, isUsed = false) }
        return GameState(
            mode = mode,
            diceMode = diceMode,
            players = players,
            turnOrder = mode.activeColors,
            currentTurnColor = first,
            activeMoveTokenOwner = first,
            phase = TurnPhase.ROLL,
            diceValue = 6,
            diceSlots = initialSlots,
            selectedDieIndex = 0,
            pendingBonusRoll = false,
            lastMoveDescription = "${players[first]?.displayLabel ?: first.displayName}'s turn — tap dice to roll",
        )
    }

    fun playerLabel(state: GameState, color: PlayerColor): String =
        state.players[color]?.displayLabel ?: color.displayName

    fun isTeammate(mode: GameMode, a: PlayerColor, b: PlayerColor): Boolean =
        a == b || (mode.isTeamMode && a.partner == b)

    fun allTokens(state: GameState): List<Token> =
        state.players.values.flatMap { it.tokens }

    fun findToken(state: GameState, tokenId: String): Token? =
        state.players.values.asSequence().flatMap { it.tokens.asSequence() }.firstOrNull { it.id == tokenId }

    /** Track squares blocked by an opponent's Jori (strictly 2 paired tokens) */
    fun opponentJoriTrackSquares(state: GameState, actor: PlayerColor): Set<Int> {
        val blocked = mutableSetOf<Int>()
        for (player in state.players.values) {
            if (isTeammate(state.mode, actor, player.color)) continue
            player.tokens
                .filter { it.zone == TokenZone.TRACK && it.isJori }
                .groupBy { it.joriId }
                .values
                .filter { it.size == 2 }
                .forEach { pair -> blocked.add(pair.first().trackIndex) }
        }
        return blocked
    }

    /** Returns joriIds owned by `owner` that currently sit on a Safe Square (can be split) */
    fun getSplittableJoriIds(state: GameState, owner: PlayerColor): List<String> {
        val player = state.players[owner] ?: return emptyList()
        return player.tokens
            .filter {
                it.zone == TokenZone.TRACK &&
                    it.joriId != null &&
                    BoardGeometry.isSafeSquare(it.trackIndex)
            }
            .groupBy { it.joriId!! }
            .filter { it.value.size == 2 }
            .keys
            .toList()
    }

    /** Returns safe-stop tiles (the 8 Star/Start stops) where `owner` has 2+ single tokens that may optionally form a Jori. */
    fun findFormableJoriOffers(state: GameState, owner: PlayerColor): List<JoriOffer> {
        val player = state.players[owner] ?: return emptyList()
        return player.tokens
            .filter {
                it.zone == TokenZone.TRACK &&
                    !it.isJori &&
                    BoardGeometry.isSafeSquare(it.trackIndex)
            }
            .groupBy { it.trackIndex }
            .values
            .filter { it.size >= 2 }
            .map { list ->
                val pair = list.sortedBy { it.index }.take(2)
                JoriOffer(
                    owner = owner,
                    trackIndex = pair.first().trackIndex,
                    tokenIds = pair.map { it.id },
                )
            }
    }

    /** Pairs two single tokens on a Safe Stop into a Jori (player chose "Make Jori"). */
    fun formJori(state: GameState, offer: JoriOffer): GameState {
        val player = state.players[offer.owner] ?: return state.copy(pendingJoriChoice = null)
        if (!BoardGeometry.isSafeSquare(offer.trackIndex)) return state.copy(pendingJoriChoice = null)
        val targets = player.tokens.filter {
            it.id in offer.tokenIds &&
                it.zone == TokenZone.TRACK &&
                it.trackIndex == offer.trackIndex &&
                !it.isJori
        }
        if (targets.size != 2) return state.copy(pendingJoriChoice = null)
        val ids = targets.map { it.id }.toSet()
        val joriKey = "JORI_${offer.owner.name}_${targets[0].index}_${targets[1].index}"
        val updatedTokens = player.tokens.map { tok ->
            if (tok.id in ids) tok.copy(joriId = joriKey, justSplit = false) else tok
        }
        val updatedPlayers = state.players + (offer.owner to player.copy(tokens = updatedTokens))
        var next = state.copy(
            players = updatedPlayers,
            pendingJoriChoice = null,
            lastSound = Pair(state.soundCounter + 1, SoundCue.JORI_FORM),
            soundCounter = state.soundCounter + 1,
        )
        next = pushToast(next, "Jori formed! Moves on even rolls (2, 4, 6).", offer.owner, ToastIconType.JORI)
        val newSplittable = getSplittableJoriIds(next, next.activeMoveTokenOwner)
        val newFormable = findFormableJoriOffers(next, next.activeMoveTokenOwner)
        return if (next.phase == TurnPhase.MOVING) {
            val remaining = next.remainingDieIndices
            if (remaining.isEmpty()) {
                return finishTurnOrBonus(next.copy(splittableJoriIds = newSplittable, formableJoriOffers = newFormable), next.pendingBonusRoll)
            }
            val movesByDie = remaining.associateWith { idx ->
                computeLegalMoves(next, next.activeMoveTokenOwner, next.diceSlots[idx].value)
            }
            val chosenIdx = remaining.firstOrNull { it == next.selectedDieIndex && movesByDie[it]?.isNotEmpty() == true }
                ?: remaining.firstOrNull { movesByDie[it]?.isNotEmpty() == true }
                ?: next.selectedDieIndex
            val chosenVal = next.diceSlots.getOrNull(chosenIdx)?.value ?: next.diceValue
            next.copy(
                selectedDieIndex = chosenIdx,
                diceValue = chosenVal,
                legalMoves = movesByDie[chosenIdx].orEmpty(),
                splittableJoriIds = newSplittable,
                formableJoriOffers = newFormable,
            )
        } else {
            next.copy(splittableJoriIds = newSplittable, formableJoriOffers = newFormable)
        }
    }

    /** Dismisses the optional Jori prompt while keeping both tokens separate. */
    fun declineJoriChoice(state: GameState): GameState {
        val owner = state.pendingJoriChoice?.owner ?: state.activeMoveTokenOwner
        val cleared = pushToast(state.copy(pendingJoriChoice = null), "Tokens kept separate!", owner, ToastIconType.INFO)
        return if (cleared.phase == TurnPhase.MOVING && cleared.remainingDieIndices.isEmpty()) {
            finishTurnOrBonus(cleared, cleared.pendingBonusRoll)
        } else {
            cleared
        }
    }

    /** Determines who owns the tokens to be moved on `currentTurnColor`'s turn (Partner Assist Rule 4). */
    fun resolveTokenOwnerForTurn(state: GameState): PlayerColor {
        val current = state.players[state.currentTurnColor] ?: return state.currentTurnColor
        if (state.mode.isTeamMode && current.allFinished && current.canTransferRolls) {
            return current.color.partner
        }
        return current.color
    }

    /** Compute all legal moves (including RescueHostage on roll 1 and MoveToken options) */
    fun computeLegalMoves(state: GameState, actor: PlayerColor, dice: Int): List<MoveOption> {
        val player = state.players[actor] ?: return emptyList()
        val options = mutableListOf<MoveOption>()
        val blockedByOpponentJori = opponentJoriTrackSquares(state, actor)

        // RULE 2: Rolling a 1 allows rescuing 1 hostage token back to owner's HOME BASE yard
        if (dice == 1) {
            val hostages = player.tokens.filter { it.zone == TokenZone.HOSTAGE }
            for (h in hostages) {
                val captor = h.capturedBy ?: continue
                options.add(
                    MoveOption.RescueHostage(
                        actingColor = actor,
                        hostageTokenId = h.id,
                        captorColor = captor,
                        landsOnBaseFallback = true,
                    )
                )
            }
        }

        val processedJoris = mutableSetOf<String>()
        val all = allTokens(state)

        for (token in player.tokens) {
            when (token.zone) {
                TokenZone.HOSTAGE, TokenZone.FINISHED -> continue

                TokenZone.BASE -> {
                    if (dice == 6) {
                        val startIdx = actor.startIndex
                        if (startIdx !in blockedByOpponentJori) {
                            options.add(
                                MoveOption.MoveToken(
                                    actingColor = actor,
                                    tokenId = token.id,
                                    stepsToAdvance = 0,
                                    targetZone = TokenZone.TRACK,
                                    targetTrackIndex = startIdx,
                                    targetProgress = 0,
                                    willFormJori = false,
                                    isJoriMove = false,
                                )
                            )
                        }
                    }
                }

                TokenZone.TRACK, TokenZone.HOME_STRETCH -> {
                    if (token.isJori) {
                        val jId = token.joriId!!
                        if (!processedJoris.add(jId)) continue
                        // RULE 3: Jori can ONLY move on EVEN rolls (2, 4, 6), moving dice / 2 steps together
                        if (dice % 2 != 0) continue
                        val partnerToken = player.tokens.firstOrNull { it.joriId == jId && it.id != token.id }
                            ?: continue
                        val move = evaluateStepMove(
                            state = state,
                            player = player,
                            token = token,
                            steps = dice / 2,
                            isJori = true,
                            pairedTokenId = partnerToken.id,
                            blockedByOpponentJori = blockedByOpponentJori,
                            allTokens = all,
                        )
                        if (move != null) options.add(move)
                    } else {
                        val move = evaluateStepMove(
                            state = state,
                            player = player,
                            token = token,
                            steps = dice,
                            isJori = false,
                            pairedTokenId = null,
                            blockedByOpponentJori = blockedByOpponentJori,
                            allTokens = all,
                        )
                        if (move != null) options.add(move)
                    }
                }
            }
        }

        // RULE: Post-Kill Token Lock — exclude killer token if any other legal move exists
        val lockedId = state.killedThisTurnTokenId
        if (lockedId != null) {
            val nonKillerMoves = options.filter { opt ->
                when (opt) {
                    is MoveOption.RescueHostage -> true
                    is MoveOption.MoveToken -> opt.tokenId != lockedId && opt.pairedTokenId != lockedId
                }
            }
            if (nonKillerMoves.isNotEmpty()) {
                return nonKillerMoves
            }
        }

        return options
    }

    private fun evaluateStepMove(
        state: GameState,
        player: PlayerState,
        token: Token,
        steps: Int,
        isJori: Boolean,
        pairedTokenId: String?,
        blockedByOpponentJori: Set<Int>,
        allTokens: List<Token>,
    ): MoveOption.MoveToken? {
        val actor = player.color
        if (steps <= 0) return null

        if (token.zone == TokenZone.HOME_STRETCH) {
            val newProg = token.progress + steps
            if (newProg > 6) return null
            val targetZone = if (newProg == 6) TokenZone.FINISHED else TokenZone.HOME_STRETCH
            return MoveOption.MoveToken(
                actingColor = actor,
                tokenId = token.id,
                stepsToAdvance = steps,
                targetZone = targetZone,
                targetTrackIndex = -1,
                targetProgress = newProg,
                willFormJori = false,
                isJoriMove = isJori,
                pairedTokenId = pairedTokenId,
            )
        }

        // Token is on TRACK
        var willLoop = false
        val pathTrackIndices = mutableListOf<Int>()
        var targetZone = TokenZone.TRACK
        var targetTrack = token.trackIndex
        var targetProg = token.progress

        for (step in 1..steps) {
            val nextProg = token.progress + step
            if (nextProg <= 50) {
                val nextTrack = (actor.startIndex + nextProg) % 52
                pathTrackIndices.add(nextTrack)
                targetTrack = nextTrack
                targetProg = nextProg
            } else {
                if (player.hasKilled) {
                    // RULE 1 unlocked: enter colored home stretch
                    val homeProg = nextProg - 50
                    if (homeProg > 6) return null // Cannot overshoot center finish
                    targetZone = if (homeProg == 6) TokenZone.FINISHED else TokenZone.HOME_STRETCH
                    targetTrack = -1
                    targetProg = homeProg
                } else {
                    // RULE 1 locked: loop around the outer track instead of entering home
                    willLoop = true
                    val wrappedProg = nextProg % 52
                    val nextTrack = (actor.startIndex + wrappedProg) % 52
                    pathTrackIndices.add(nextTrack)
                    targetTrack = nextTrack
                    targetProg = wrappedProg
                }
            }
        }

        // RULE 3 blockade check along intermediate squares
        val intermediateCount = if (targetZone == TokenZone.TRACK) pathTrackIndices.size - 1 else pathTrackIndices.size
        for (i in 0 until intermediateCount.coerceAtLeast(0)) {
            if (pathTrackIndices[i] in blockedByOpponentJori) {
                // Neither single tokens nor Joris may jump over an opponent Jori blockade
                return null
            }
        }

        // Destination square checks (if landing on TRACK)
        val captureIds = mutableListOf<String>()
        var willFormJori = false
        if (targetZone == TokenZone.TRACK) {
            val isSafe = BoardGeometry.isSafeSquare(targetTrack)
            val opponentTokensHere = allTokens.filter {
                it.zone == TokenZone.TRACK &&
                    it.trackIndex == targetTrack &&
                    !isTeammate(state.mode, actor, it.owner)
            }
            val opponentJoriHere = opponentTokensHere
                .filter { it.isJori }
                .groupBy { it.joriId }
                .values
                .firstOrNull { it.size == 2 }

            if (opponentJoriHere != null) {
                if (!isJori) {
                    // Single token CANNOT land on or capture an opponent Jori!
                    return null
                } else if (!isSafe) {
                    // Jori CAN attack & capture opponent Jori on non-safe squares!
                    captureIds.addAll(opponentJoriHere.map { it.id })
                }
            }

            // Equal-vs-Equal Combat ONLY:
            // - Jori can ONLY capture opponent Jori (2v2) on non-safe squares.
            // - Jori CANNOT capture a single opponent token.
            // - Single token CANNOT capture or land on an opponent Jori.
            if (!isSafe) {
                val singleOpponents = opponentTokensHere.filter { !it.isJori }
                if (singleOpponents.isNotEmpty()) {
                    if (isJori) {
                        return null
                    }
                    captureIds.addAll(singleOpponents.map { it.id })
                }
            }
        }

        return MoveOption.MoveToken(
            actingColor = actor,
            tokenId = token.id,
            stepsToAdvance = steps,
            targetZone = targetZone,
            targetTrackIndex = targetTrack,
            targetProgress = targetProg,
            willLoopAround = willLoop,
            willCaptureIds = captureIds,
            willFormJori = willFormJori,
            isJoriMove = isJori,
            pairedTokenId = pairedTokenId,
        )
    }

    /** Single-die convenience wrapper around [applyDiceRollValues]. */
    fun applyDiceRoll(state: GameState, rolled: Int): GameState =
        applyDiceRollValues(state, listOf(rolled))

    /** Switches which unspent die is active in 2 Dice Mode and recomputes legal moves. */
    fun selectDie(state: GameState, dieIndex: Int): GameState {
        if (state.phase != TurnPhase.MOVING) return state
        val slot = state.diceSlots.getOrNull(dieIndex) ?: return state
        if (slot.isUsed) return state
        val actor = state.activeMoveTokenOwner
        val legal = computeLegalMoves(state, actor, slot.value)
        val splittable = getSplittableJoriIds(state, actor)
        val remainingText = formatRemainingDice(state.diceSlots)
        val desc = when {
            legal.isEmpty() && splittable.isNotEmpty() && slot.value % 2 != 0 ->
                "Jori locked on odd [${slot.value}] — split a Jori on a Star or switch die!"
            legal.isEmpty() ->
                "No moves for [${slot.value}] — pick the other die!"
            slot.value == 1 && legal.any { it is MoveOption.RescueHostage } ->
                "Using [${slot.value}] — rescue a hostage or move! ($remainingText)"
            else ->
                "Using [${slot.value}] — choose a token ($remainingText)"
        }
        return state.copy(
            selectedDieIndex = dieIndex,
            diceValue = slot.value,
            legalMoves = legal,
            splittableJoriIds = splittable,
            showRescuePicker = false,
            lastMoveDescription = desc,
        )
    }

    /** Handles rolling 1 or 2 dice together, applying Partner Assist (Rule 4), six-streak cancel rules, and legal move setup. */
    fun applyDiceRollValues(state: GameState, rolledValues: List<Int>): GameState {
        val current = state.players[state.currentTurnColor] ?: return state
        if (rolledValues.isEmpty()) return state

        val slots = rolledValues.map { DieSlot(it, isUsed = false) }
        val isTwoDice = state.diceMode == DiceMode.TWO_DICE
        val isDoubleSix = isTwoDice && rolledValues.size >= 2 && rolledValues.all { it == 6 }
        val isSingleSix = !isTwoDice && rolledValues.first() == 6
        val hasAnySix = rolledValues.any { it == 6 }
        val displayPrimary = rolledValues.first()

        // 1-Dice Mode: extra turn on 6; 3 consecutive sixes cancels turn.
        // 2-Dice Mode: extra turn ONLY on double-6 ([6] and [6]); each double-6 adds 2 to turnSixCount; >= 6 cancels turn.
        val grantsSixBonus = if (isTwoDice) isDoubleSix else isSingleSix
        val newConsecutiveSixes = if (isSingleSix) state.consecutiveSixes + 1 else 0
        val newTurnSixCount = if (isTwoDice) {
            if (isDoubleSix) state.turnSixCount + 2 else state.turnSixCount
        } else {
            newConsecutiveSixes
        }

        if (!isTwoDice && newConsecutiveSixes >= 3) {
            val withToast = pushToast(
                state.copy(
                    diceValue = displayPrimary,
                    diceSlots = slots,
                    selectedDieIndex = 0,
                    pendingBonusRoll = false,
                    consecutiveSixes = 0,
                    turnSixCount = 0,
                ),
                "3 Sixes! Turn canceled!",
                current.color,
                ToastIconType.INFO,
            )
            return advanceToNextTurn(withToast, SoundCue.BLOCKED)
        }

        if (isTwoDice && newTurnSixCount >= 6) {
            val withToast = pushToast(
                state.copy(
                    diceValue = displayPrimary,
                    diceSlots = slots,
                    selectedDieIndex = 0,
                    pendingBonusRoll = false,
                    consecutiveSixes = 0,
                    turnSixCount = 0,
                ),
                "6 Sixes! Turn canceled!",
                current.color,
                ToastIconType.INFO,
            )
            return advanceToNextTurn(withToast, SoundCue.BLOCKED)
        }

        // RULE 4: Partner Assist ('6' Unlock on EITHER die) for finished player in Team Mode
        if (state.mode.isTeamMode && current.allFinished) {
            val partnerColor = current.color.partner
            val partner = state.players[partnerColor]
            if (partner == null || partner.allFinished) {
                return checkVictory(state.copy(diceValue = displayPrimary, diceSlots = slots))
            }

            if (!current.canTransferRolls) {
                if (hasAnySix) {
                    val unlockedPlayer = current.copy(canTransferRolls = true)
                    val updated = state.copy(
                        players = state.players + (current.color to unlockedPlayer),
                        diceValue = displayPrimary,
                        diceSlots = slots,
                        selectedDieIndex = 0,
                        pendingBonusRoll = grantsSixBonus,
                        consecutiveSixes = newConsecutiveSixes,
                        turnSixCount = newTurnSixCount,
                        activeMoveTokenOwner = partnerColor,
                    )
                    val toasted = pushToast(
                        updated,
                        "Assist Mode UNLOCKED! Rolls help ${playerLabel(updated, partnerColor)}.",
                        current.color,
                        ToastIconType.ASSIST,
                    ).copy(
                        lastSound = nextSound(updated, SoundCue.ASSIST_UNLOCK),
                        soundCounter = updated.soundCounter + 1,
                    )
                    return finalizeMovesAfterRoll(toasted, partnerColor, assistingFor = partnerColor)
                } else {
                    val msg = pushToast(
                        state.copy(
                            diceValue = displayPrimary,
                            diceSlots = slots,
                            selectedDieIndex = 0,
                            pendingBonusRoll = false,
                            consecutiveSixes = 0,
                            turnSixCount = 0,
                        ),
                        if (isTwoDice) {
                            "Roll a 6 on either die to unlock Partner Assist!"
                        } else {
                            "Roll a 6 to unlock Partner Assist!"
                        },
                        current.color,
                        ToastIconType.ASSIST,
                    )
                    return advanceToNextTurn(msg, SoundCue.BLOCKED)
                }
            } else {
                val updated = state.copy(
                    diceValue = displayPrimary,
                    diceSlots = slots,
                    selectedDieIndex = 0,
                    pendingBonusRoll = grantsSixBonus,
                    consecutiveSixes = newConsecutiveSixes,
                    turnSixCount = newTurnSixCount,
                    activeMoveTokenOwner = partnerColor,
                )
                return finalizeMovesAfterRoll(updated, partnerColor, assistingFor = partnerColor)
            }
        }

        // Standard active player turn
        val updated = state.copy(
            diceValue = displayPrimary,
            diceSlots = slots,
            selectedDieIndex = 0,
            pendingBonusRoll = grantsSixBonus,
            consecutiveSixes = newConsecutiveSixes,
            turnSixCount = newTurnSixCount,
            activeMoveTokenOwner = current.color,
        )
        return finalizeMovesAfterRoll(updated, current.color, assistingFor = null)
    }

    private fun finalizeMovesAfterRoll(
        state: GameState,
        actorColor: PlayerColor,
        assistingFor: PlayerColor?,
    ): GameState {
        val actorPlayer = state.players[actorColor] ?: return state
        val splittable = getSplittableJoriIds(state, actorColor)
        val remaining = state.remainingDieIndices
        val movesByDie = remaining.associateWith { idx ->
            computeLegalMoves(state, actorColor, state.diceSlots[idx].value)
        }
        val firstUsableIdx = remaining.firstOrNull { movesByDie[it]?.isNotEmpty() == true }
        val hasSplittableOddTrap = firstUsableIdx == null &&
            splittable.isNotEmpty() &&
            remaining.any { state.diceSlots[it].value % 2 != 0 }

        if (firstUsableIdx == null && !hasSplittableOddTrap) {
            val blockedDie = state.diceSlots[remaining.firstOrNull() ?: 0].value
            val blockedReason = buildNoMoveReason(actorPlayer, blockedDie, state.diceSlots)
            val toasted = pushToast(state, blockedReason.first, actorColor, blockedReason.second)
            return if (state.pendingBonusRoll) {
                toasted.copy(
                    phase = TurnPhase.ROLL,
                    legalMoves = emptyList(),
                    splittableJoriIds = splittable,
                    pendingBonusRoll = false,
                    lastMoveDescription = "${actorColor.displayName} rolled 6 with no moves — bonus roll!",
                )
            } else {
                advanceToNextTurn(toasted, SoundCue.BLOCKED)
            }
        }

        val chosenIdx = firstUsableIdx
            ?: remaining.firstOrNull { state.diceSlots[it].value % 2 != 0 }
            ?: remaining.first()
        val chosenVal = state.diceSlots[chosenIdx].value
        val legal = movesByDie[chosenIdx].orEmpty()
        val diceSummary = formatRemainingDice(state.diceSlots)

        val formable = findFormableJoriOffers(state, actorColor)
        val desc = when {
            hasSplittableOddTrap ->
                "Jori locked on odd [$chosenVal] — split a Jori on a Star or pass!"
            assistingFor != null ->
                "${playerLabel(state, state.currentTurnColor)} assists ${playerLabel(state, assistingFor)} ($diceSummary)"
            legal.any { it is MoveOption.RescueHostage } ->
                if (state.diceSlots.count { !it.isUsed && it.value == 1 } >= 2) {
                    "Double 1s! Rescue up to 2 hostages or move! ($diceSummary)"
                } else {
                    "Rolled [$chosenVal]! Rescue a hostage or move. ($diceSummary)"
                }
            state.diceMode == DiceMode.TWO_DICE ->
                "${playerLabel(state, actorColor)} rolled $diceSummary — tap a die or token"
            else ->
                "${playerLabel(state, actorColor)} rolled $chosenVal — choose a highlighted token"
        }

        return state.copy(
            phase = TurnPhase.MOVING,
            selectedDieIndex = chosenIdx,
            diceValue = chosenVal,
            legalMoves = legal,
            splittableJoriIds = splittable,
            formableJoriOffers = formable,
            showRescuePicker = false,
            lastMoveDescription = desc,
        )
    }

    private fun formatRemainingDice(slots: List<DieSlot>): String =
        slots.joinToString(" & ") { s ->
            if (s.isUsed) "[${s.value}✓]" else "[${s.value}]"
        }

    private fun buildNoMoveReason(
        player: PlayerState,
        rolled: Int,
        slots: List<DieSlot>,
    ): Pair<String, ToastIconType> {
        val hasJoriOnlyOnBoard = player.tokens.any { it.isJori } &&
            player.tokens.none { !it.isJori && (it.zone == TokenZone.TRACK || it.zone == TokenZone.HOME_STRETCH) }
        val allOdd = slots.filter { !it.isUsed }.all { it.value % 2 != 0 }
        return when {
            allOdd && hasJoriOnlyOnBoard ->
                "Jori needs an even die (2, 4, 6)!" to ToastIconType.JORI
            player.tokens.any { it.zone == TokenZone.TRACK && it.progress >= 45 } && !player.hasKilled ->
                "Need a kill to enter Home!" to ToastIconType.LOCK
            player.tokens.all { it.zone == TokenZone.BASE || it.zone == TokenZone.HOSTAGE } && slots.none { it.value == 6 } ->
                "No moves available on ${formatRemainingDice(slots)}." to ToastIconType.INFO
            else ->
                "Blocked or no legal move on ${formatRemainingDice(slots)}!" to ToastIconType.JORI
        }
    }

    /** Manually split a Jori that is resting on a Safe Square (Star / Stop). */
    fun splitJori(state: GameState, joriId: String): GameState {
        val owner = state.activeMoveTokenOwner
        val player = state.players[owner] ?: return state
        val pair = player.tokens.filter { it.joriId == joriId }
        if (pair.size != 2) return state
        val sq = pair.first()
        if (sq.zone != TokenZone.TRACK || !BoardGeometry.isSafeSquare(sq.trackIndex)) {
            return pushToast(state, "Jori can only split on a Star / Safe tile!", owner, ToastIconType.JORI)
        }

        val updatedTokens = player.tokens.map { tok ->
            if (tok.joriId == joriId) tok.copy(joriId = null, justSplit = true) else tok
        }
        val updatedPlayers = state.players + (owner to player.copy(tokens = updatedTokens))
        var next = state.copy(
            players = updatedPlayers,
            lastSound = Pair(state.soundCounter + 1, SoundCue.JORI_SPLIT),
            soundCounter = state.soundCounter + 1,
        )
        next = pushToast(next, "Jori split on Safe tile! Tokens move separately now.", owner, ToastIconType.JORI)

        val newSplittable = getSplittableJoriIds(next, owner)
        return if (next.phase == TurnPhase.MOVING) {
            val remaining = next.remainingDieIndices
            val movesByDie = remaining.associateWith { idx ->
                computeLegalMoves(next, owner, next.diceSlots[idx].value)
            }
            val chosenIdx = remaining.firstOrNull { it == next.selectedDieIndex && movesByDie[it]?.isNotEmpty() == true }
                ?: remaining.firstOrNull { movesByDie[it]?.isNotEmpty() == true }
                ?: next.selectedDieIndex
            val newLegal = movesByDie[chosenIdx].orEmpty()
            val chosenVal = next.diceSlots.getOrNull(chosenIdx)?.value ?: next.diceValue
            next.copy(
                selectedDieIndex = chosenIdx,
                diceValue = chosenVal,
                legalMoves = newLegal,
                splittableJoriIds = newSplittable,
                lastMoveDescription = if (newLegal.isEmpty()) {
                    "Split complete — no moves on [$chosenVal]"
                } else {
                    "Jori split! Move a single token [$chosenVal]"
                },
            )
        } else {
            next.copy(splittableJoriIds = newSplittable)
        }
    }

    /** Execute a chosen MoveOption and return the updated GameState (including bonus rolls, captures, unlocks, and victory). */
    fun applyMove(state: GameState, option: MoveOption): GameState {
        var next = state.copy(showRescuePicker = false)
        val usedIdx = next.selectedDieIndex.coerceIn(0, (next.diceSlots.size - 1).coerceAtLeast(0))
        val usedVal = next.diceSlots.getOrNull(usedIdx)?.value ?: next.diceValue
        // Only grant six-based bonus if pendingBonusRoll was already set during applyDiceRollValues
        // (1-Dice: single 6; 2-Dice: ONLY double-6 [6, 6]!). Captures and finishes add bonus below.
        var earnedBonusThisMove = next.pendingBonusRoll
        var updatedKilledTokenId = next.killedThisTurnTokenId
        var soundCue = SoundCue.MOVE_STEP
        var toastMsg: String? = null
        var toastIcon = ToastIconType.INFO

        when (option) {
            is MoveOption.RescueHostage -> {
                val actorPlayer = next.players[option.actingColor] ?: return next
                val captorPlayer = next.players[option.captorColor]
                // RULE 2 FIX: Rescued hostage ALWAYS returns inside player's HOME BASE yard (requires rolling a 6 to enter)
                val updatedActorTokens = actorPlayer.tokens.map { tok ->
                    if (tok.id == option.hostageTokenId) {
                        tok.copy(
                            zone = TokenZone.BASE,
                            trackIndex = -1,
                            progress = -1,
                            capturedBy = null,
                            joriId = null,
                            justSplit = false,
                        )
                    } else tok
                }

                val updatedPlayers = next.players.toMutableMap()
                updatedPlayers[option.actingColor] = actorPlayer.copy(tokens = updatedActorTokens)
                if (captorPlayer != null) {
                    updatedPlayers[option.captorColor] = captorPlayer.copy(
                        hostagesHeldIds = captorPlayer.hostagesHeldIds.filterNot { it == option.hostageTokenId }
                    )
                }

                next = next.copy(players = updatedPlayers)
                soundCue = SoundCue.RESCUE
                toastMsg = "Hostage rescued to Home Base! Roll a 6 to enter."
                toastIcon = ToastIconType.RESCUE
                // Keep any bonus roll earned from a double-6 or previous capture in 2-Dice Mode
                earnedBonusThisMove = next.pendingBonusRoll
            }

            is MoveOption.MoveToken -> {
                val playersMap = next.players.toMutableMap()
                val actorPlayer = playersMap[option.actingColor] ?: return next
                val movingIds = buildSet {
                    add(option.tokenId)
                    option.pairedTokenId?.let { add(it) }
                }

                var newlyUnlockedHome = false
                var capturedCount = 0
                val newlyHeldIds = mutableListOf<String>()

                // Apply captures first (RULE 2: captured tokens go to attacker's prison tray as HOSTAGE)
                if (option.willCaptureIds.isNotEmpty()) {
                    for (capId in option.willCaptureIds) {
                        val victimOwner = playersMap.values.firstOrNull { p -> p.tokens.any { it.id == capId } }?.color
                            ?: continue
                        val victimPlayer = playersMap[victimOwner] ?: continue
                        val updatedVictimTokens = victimPlayer.tokens.map { tok ->
                            if (tok.id == capId) {
                                tok.copy(
                                    zone = TokenZone.HOSTAGE,
                                    trackIndex = -1,
                                    progress = -1,
                                    capturedBy = option.actingColor,
                                    joriId = null,
                                    justSplit = false,
                                )
                            } else tok
                        }
                        playersMap[victimOwner] = victimPlayer.copy(tokens = updatedVictimTokens)
                        newlyHeldIds.add(capId)
                        capturedCount++
                    }
                    if (!actorPlayer.hasKilled) {
                        newlyUnlockedHome = true
                    }
                    // Post-Kill Token Lock: lock killer token X for remainder of this same turn
                    updatedKilledTokenId = option.tokenId
                    earnedBonusThisMove = true
                }

                // Move the token(s)
                // Auto-split rule: when a Jori enters the 5 colored home-stretch boxes, split into 2 individual tokens!
                val autoSplitEnteringHome = option.isJoriMove && option.targetZone == TokenZone.HOME_STRETCH
                val updatedActorTokens = actorPlayer.tokens.map { tok ->
                    if (tok.id in movingIds) {
                        val keepJoriId = if (
                            option.isJoriMove &&
                            option.targetZone == TokenZone.TRACK
                        ) tok.joriId else null
                        tok.copy(
                            zone = option.targetZone,
                            trackIndex = option.targetTrackIndex,
                            progress = option.targetProgress,
                            joriId = keepJoriId,
                            justSplit = false,
                        )
                    } else {
                        if (tok.justSplit) tok.copy(justSplit = false) else tok
                    }
                }

                // Optional Jori on all 8 Safe Stops (Stars/Starts): DO NOT auto-form! Prompt user to choose.
                val offerAtLanding: JoriOffer? = if (
                    !option.isJoriMove &&
                    option.targetZone == TokenZone.TRACK &&
                    BoardGeometry.isSafeSquare(option.targetTrackIndex)
                ) {
                    val singlesHere = updatedActorTokens.filter {
                        it.zone == TokenZone.TRACK &&
                            it.trackIndex == option.targetTrackIndex &&
                            !it.isJori
                    }
                    if (singlesHere.size >= 2) {
                        val pair = singlesHere.sortedBy { it.index }.take(2)
                        JoriOffer(
                            owner = option.actingColor,
                            trackIndex = option.targetTrackIndex,
                            tokenIds = pair.map { it.id },
                        )
                    } else null
                } else null

                val newFinishedCount = updatedActorTokens.count { it.zone == TokenZone.FINISHED }
                val finishedNow = newFinishedCount > actorPlayer.finishedCount
                if (finishedNow) earnedBonusThisMove = true

                playersMap[option.actingColor] = actorPlayer.copy(
                    hasKilled = actorPlayer.hasKilled || capturedCount > 0,
                    finishedCount = newFinishedCount,
                    tokens = updatedActorTokens,
                    hostagesHeldIds = actorPlayer.hostagesHeldIds + newlyHeldIds,
                )

                next = next.copy(
                    players = playersMap,
                    pendingJoriChoice = offerAtLanding,
                )

                // Choose highest priority feedback sound + toast
                when {
                    finishedNow -> {
                        soundCue = SoundCue.FINISH_TOKEN
                        toastMsg = "Home reached! Bonus roll!"
                        toastIcon = ToastIconType.VICTORY
                    }
                    newlyUnlockedHome -> {
                        soundCue = SoundCue.UNLOCK_HOME
                        toastMsg = "Captured! Home unlocked & Bonus roll!"
                        toastIcon = ToastIconType.UNLOCK
                    }
                    capturedCount > 0 -> {
                        soundCue = SoundCue.CAPTURE
                        toastMsg = "Captured! Bonus roll!"
                        toastIcon = ToastIconType.HOSTAGE
                    }
                    autoSplitEnteringHome -> {
                        soundCue = SoundCue.JORI_SPLIT
                        toastMsg = "Jori entered Home Stretch — auto-split into 2 tokens!"
                        toastIcon = ToastIconType.JORI
                    }
                    option.willLoopAround -> {
                        soundCue = SoundCue.MOVE_STEP
                        toastMsg = "Need a kill to enter Home! Looping around."
                        toastIcon = ToastIconType.LOCK
                    }
                    option.isJoriMove -> {
                        soundCue = SoundCue.MOVE_STEP
                        toastMsg = "Jori advanced ${option.stepsToAdvance} ($usedVal÷2)!"
                        toastIcon = ToastIconType.JORI
                    }
                }
            }
        }

        // Mark ONLY the die used for this move as spent
        val updatedSlots = next.diceSlots.mapIndexed { idx, slot ->
            if (idx == usedIdx) slot.copy(isUsed = true) else slot
        }

        // Play feedback cue & optional toast
        next = next.copy(
            diceSlots = updatedSlots,
            pendingBonusRoll = earnedBonusThisMove,
            killedThisTurnTokenId = updatedKilledTokenId,
            lastSound = Pair(next.soundCounter + 1, soundCue),
            soundCounter = next.soundCounter + 1,
            legalMoves = emptyList(),
        )
        if (toastMsg != null) {
            next = pushToast(next, toastMsg, option.actingColor, toastIcon)
        }

        // Check victory first
        val checked = checkVictory(next)
        if (checked.phase == TurnPhase.GAME_OVER) return checked

        // Check if another unspent die remains in 2 Dice Mode!
        val remaining = checked.remainingDieIndices
        if (remaining.isNotEmpty()) {
            val actorColor = checked.activeMoveTokenOwner
            val splittable = getSplittableJoriIds(checked, actorColor)
            val movesByDie = remaining.associateWith { idx ->
                computeLegalMoves(checked, actorColor, checked.diceSlots[idx].value)
            }
            val nextUsableIdx = remaining.firstOrNull { movesByDie[it]?.isNotEmpty() == true }
            val hasSplittableOddTrap = nextUsableIdx == null &&
                splittable.isNotEmpty() &&
                remaining.any { checked.diceSlots[it].value % 2 != 0 }

            if (nextUsableIdx != null || hasSplittableOddTrap) {
                val chosenIdx = nextUsableIdx ?: remaining.first()
                val chosenVal = checked.diceSlots[chosenIdx].value
                val nextLegal = movesByDie[chosenIdx].orEmpty()
                val nextDesc = when {
                    hasSplittableOddTrap ->
                        "Remaining [$chosenVal] — split a Jori on a Star or pass!"
                    nextLegal.any { it is MoveOption.RescueHostage } ->
                        "Remaining [$chosenVal]! Rescue another hostage or move."
                    checked.killedThisTurnTokenId != null ->
                        "Killer token locked — use [$chosenVal] on another token!"
                    else ->
                        "Now use [$chosenVal] on any token (same or different)!"
                }
                return checked.copy(
                    phase = TurnPhase.MOVING,
                    selectedDieIndex = chosenIdx,
                    diceValue = chosenVal,
                    legalMoves = nextLegal,
                    splittableJoriIds = splittable,
                    formableJoriOffers = findFormableJoriOffers(checked, actorColor),
                    showRescuePicker = false,
                    lastMoveDescription = nextDesc,
                )
            }
            // Remaining die has no legal moves -> wait if Jori choice is open, else resolve turn end
            val unusedVal = checked.diceSlots[remaining.first()].value
            val noted = pushToast(
                checked,
                "No legal move left for [$unusedVal].",
                actorColor,
                ToastIconType.INFO,
            )
            return if (noted.pendingJoriChoice != null) {
                noted.copy(
                    phase = TurnPhase.MOVING,
                    legalMoves = emptyList(),
                    formableJoriOffers = findFormableJoriOffers(noted, actorColor),
                    lastMoveDescription = "Safe stop! Choose Make Jori or Keep Separate.",
                )
            } else {
                finishTurnOrBonus(noted, earnedBonusThisMove)
            }
        }

        // Wait for player's Make Jori / Keep Separate choice before advancing turn
        if (checked.pendingJoriChoice != null) {
            return checked.copy(
                phase = TurnPhase.MOVING,
                legalMoves = emptyList(),
                formableJoriOffers = findFormableJoriOffers(checked, checked.activeMoveTokenOwner),
                lastMoveDescription = "Safe stop! Choose Make Jori or Keep Separate.",
            )
        }

        return finishTurnOrBonus(checked, earnedBonusThisMove)
    }

    private fun finishTurnOrBonus(state: GameState, grantBonusRoll: Boolean): GameState {
        return if (grantBonusRoll) {
            val currentTurnPlayer = state.players[state.currentTurnColor]
            val ownerAfter = if (state.mode.isTeamMode && currentTurnPlayer?.allFinished == true) {
                if (currentTurnPlayer.canTransferRolls) state.currentTurnColor.partner else state.currentTurnColor
            } else {
                state.currentTurnColor
            }
            val splitList = getSplittableJoriIds(state, ownerAfter)
            val formList = findFormableJoriOffers(state, ownerAfter)
            state.copy(
                phase = TurnPhase.ROLL,
                pendingBonusRoll = false,
                activeMoveTokenOwner = ownerAfter,
                splittableJoriIds = splitList,
                formableJoriOffers = formList,
                lastMoveDescription = "Bonus roll for ${playerLabel(state, state.currentTurnColor)}!",
            )
        } else {
            advanceToNextTurn(state, soundCueOverride = null)
        }
    }

    fun passTurnIfNoMoves(state: GameState): GameState {
        return if (state.pendingBonusRoll) {
            finishTurnOrBonus(state.copy(lastSound = nextSound(state, SoundCue.BLOCKED), soundCounter = state.soundCounter + 1), true)
        } else {
            advanceToNextTurn(state, SoundCue.BLOCKED)
        }
    }

    private fun advanceToNextTurn(state: GameState, soundCueOverride: SoundCue?): GameState {
        val order = state.turnOrder
        val curIdx = order.indexOf(state.currentTurnColor).coerceAtLeast(0)
        var nextColor = order[(curIdx + 1) % order.size]

        // In solo / 2P modes, skip finished players (safety guard)
        if (!state.mode.isTeamMode) {
            var guard = 0
            while (state.players[nextColor]?.allFinished == true && guard < order.size) {
                nextColor = order[(order.indexOf(nextColor) + 1) % order.size]
                guard++
            }
        } else {
            // In Team Mode, keep finished player in rotation ONLY while their partner still has tokens in play
            var guard = 0
            while (guard < order.size) {
                val p = state.players[nextColor]
                val partner = state.players[nextColor.partner]
                if (p != null && p.allFinished && partner?.allFinished == true) {
                    nextColor = order[(order.indexOf(nextColor) + 1) % order.size]
                    guard++
                } else {
                    break
                }
            }
        }

        val nextPlayer = state.players[nextColor]
        val nextActorOwner = if (state.mode.isTeamMode && nextPlayer?.allFinished == true && nextPlayer.canTransferRolls) {
            nextColor.partner
        } else {
            nextColor
        }

        val nextSoundPair = if (soundCueOverride != null) {
            Pair(state.soundCounter + 1, soundCueOverride)
        } else state.lastSound

        val desc = when {
            state.mode.isTeamMode && nextPlayer?.allFinished == true && !nextPlayer.canTransferRolls ->
                "${playerLabel(state, nextColor)} finished — roll a 6 to unlock Assist!"
            state.mode.isTeamMode && nextPlayer?.allFinished == true && nextPlayer.canTransferRolls ->
                "${playerLabel(state, nextColor)} assists ${playerLabel(state, nextColor.partner)} — tap dice!"
            else -> "${playerLabel(state, nextColor)}'s turn — tap dice to roll"
        }

        return state.copy(
            currentTurnColor = nextColor,
            activeMoveTokenOwner = nextActorOwner,
            phase = TurnPhase.ROLL,
            pendingBonusRoll = false,
            consecutiveSixes = 0,
            turnSixCount = 0,
            killedThisTurnTokenId = null,
            legalMoves = emptyList(),
            splittableJoriIds = getSplittableJoriIds(state, nextActorOwner),
            formableJoriOffers = findFormableJoriOffers(state, nextActorOwner),
            pendingJoriChoice = null,
            showRescuePicker = false,
            lastSound = nextSoundPair,
            soundCounter = if (soundCueOverride != null) state.soundCounter + 1 else state.soundCounter,
            lastMoveDescription = desc,
        )
    }

    fun checkVictory(state: GameState): GameState {
        if (state.mode.isTeamMode) {
            val redTeamWon = state.players[PlayerColor.RED]?.allFinished == true &&
                state.players[PlayerColor.YELLOW]?.allFinished == true
            val greenTeamWon = state.players[PlayerColor.GREEN]?.allFinished == true &&
                state.players[PlayerColor.BLUE]?.allFinished == true
            return when {
                redTeamWon -> state.copy(
                    phase = TurnPhase.GAME_OVER,
                    winnerColors = listOf(PlayerColor.RED, PlayerColor.YELLOW),
                    winnerLabel = "${playerLabel(state, PlayerColor.RED)} & ${playerLabel(state, PlayerColor.YELLOW)} Win!",
                    pendingJoriChoice = null,
                    lastSound = Pair(state.soundCounter + 1, SoundCue.VICTORY),
                    soundCounter = state.soundCounter + 1,
                )
                greenTeamWon -> state.copy(
                    phase = TurnPhase.GAME_OVER,
                    winnerColors = listOf(PlayerColor.GREEN, PlayerColor.BLUE),
                    winnerLabel = "${playerLabel(state, PlayerColor.GREEN)} & ${playerLabel(state, PlayerColor.BLUE)} Win!",
                    pendingJoriChoice = null,
                    lastSound = Pair(state.soundCounter + 1, SoundCue.VICTORY),
                    soundCounter = state.soundCounter + 1,
                )
                else -> state
            }
        } else {
            val winner = state.players.values.firstOrNull { it.allFinished }
            return if (winner != null) {
                state.copy(
                    phase = TurnPhase.GAME_OVER,
                    winnerColors = listOf(winner.color),
                    winnerLabel = "${winner.displayLabel} Wins!",
                    pendingJoriChoice = null,
                    lastSound = Pair(state.soundCounter + 1, SoundCue.VICTORY),
                    soundCounter = state.soundCounter + 1,
                )
            } else state
        }
    }

    fun pushToast(
        state: GameState,
        message: String,
        accent: PlayerColor?,
        iconType: ToastIconType,
    ): GameState {
        val nextId = state.toastCounter + 1
        return state.copy(
            toastCounter = nextId,
            toast = ToastEvent(id = nextId, message = message, accent = accent, iconType = iconType),
        )
    }

    private fun nextSound(state: GameState, cue: SoundCue): Pair<Long, SoundCue> =
        Pair(state.soundCounter + 1, cue)

    /** Computes exact ordered board coordinates for smooth square-by-square token hopping animations. */
    fun computeHopPath(state: GameState, option: MoveOption.MoveToken): List<Pair<Float, Float>> {
        val player = state.players[option.actingColor] ?: return emptyList()
        val token = player.tokens.firstOrNull { it.id == option.tokenId } ?: return emptyList()
        val startPos = BoardGeometry.tokenGridPosition(token) ?: return emptyList()
        val actor = option.actingColor

        if (token.zone == TokenZone.BASE) {
            val destCoord = BoardGeometry.OUTER_TRACK.getOrNull(actor.startIndex) ?: return emptyList()
            return listOf(startPos, Pair(destCoord.col + 0.5f, destCoord.row + 0.5f))
        }

        val path = mutableListOf(startPos)
        if (token.zone == TokenZone.HOME_STRETCH) {
            for (step in 1..option.stepsToAdvance) {
                val p = token.progress + step
                if (p == 6) {
                    BoardGeometry.FINISH_SLOTS[actor]?.getOrNull(token.index)?.let { path.add(it) }
                } else {
                    BoardGeometry.HOME_STRETCH[actor]?.getOrNull(p - 1)?.let {
                        path.add(Pair(it.col + 0.5f, it.row + 0.5f))
                    }
                }
            }
            return path
        }

        // Token is on TRACK (may enter HOME_STRETCH if hasKilled, or loop around track otherwise)
        for (step in 1..option.stepsToAdvance) {
            val nextProg = token.progress + step
            if (nextProg <= 50) {
                val trackIdx = (actor.startIndex + nextProg) % 52
                BoardGeometry.OUTER_TRACK.getOrNull(trackIdx)?.let {
                    path.add(Pair(it.col + 0.5f, it.row + 0.5f))
                }
            } else if (player.hasKilled) {
                val homeProg = nextProg - 50
                if (homeProg == 6) {
                    BoardGeometry.FINISH_SLOTS[actor]?.getOrNull(token.index)?.let { path.add(it) }
                } else {
                    BoardGeometry.HOME_STRETCH[actor]?.getOrNull(homeProg - 1)?.let {
                        path.add(Pair(it.col + 0.5f, it.row + 0.5f))
                    }
                }
            } else {
                val wrappedProg = nextProg % 52
                val trackIdx = (actor.startIndex + wrappedProg) % 52
                BoardGeometry.OUTER_TRACK.getOrNull(trackIdx)?.let {
                    path.add(Pair(it.col + 0.5f, it.row + 0.5f))
                }
            }
        }
        return path
    }
}
