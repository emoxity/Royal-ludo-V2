package com.example.game

/**
 * Smart Computer AI with explicit tactical priority (works in both 1 Dice and 2 Dice modes):
 * 1. If any unspent die is a 1 and has a hostage token -> rescue hostage first.
 * 2. If hasKilled == false -> prioritize capturing any opponent token to unlock home stretch.
 * 3. If holding a Jori and has an even die (2, 4, 6) -> advance the Jori (or split strategically on safe tiles if odd/stuck).
 * 4. Otherwise -> prioritize safe Stop tiles, finishing tokens, leaving base, and advancing closest to home.
 */
object LudoAi {

    data class AiChoice(val dieIndex: Int, val move: MoveOption)

    /** Returns a joriId to split on a safe square before choosing a move, if strategic or necessary. */
    fun shouldSplitJori(state: GameState, actorColor: PlayerColor): String? {
        val splittable = LudoEngine.getSplittableJoriIds(state, actorColor)
        if (splittable.isEmpty()) return null
        val remaining = state.remainingDieIndices
        val allRemainingEmpty = remaining.all { idx ->
            LudoEngine.computeLegalMoves(state, actorColor, state.diceSlots[idx].value).isEmpty()
        }
        val anyOdd = remaining.any { state.diceSlots[it].value % 2 != 0 }

        // Always split if stuck with odd die/dice and no other legal move
        if (anyOdd && allRemainingEmpty) {
            return splittable.first()
        }

        // Strategically split on odd die if player still needs a kill and an enemy is within striking distance
        val player = state.players[actorColor] ?: return null
        if (!player.hasKilled) {
            for (idx in remaining) {
                val dieVal = state.diceSlots[idx].value
                if (dieVal % 2 == 0) continue
                for (jId in splittable) {
                    val tok = player.tokens.firstOrNull { it.joriId == jId } ?: continue
                    if (tok.zone == TokenZone.TRACK) {
                        val target = (tok.trackIndex + dieVal) % 52
                        val hasEnemyTarget = LudoEngine.allTokens(state).any {
                            it.zone == TokenZone.TRACK &&
                                it.trackIndex == target &&
                                !LudoEngine.isTeammate(state.mode, actorColor, it.owner) &&
                                !it.isJori &&
                                !BoardGeometry.isSafeSquare(target)
                        }
                        if (hasEnemyTarget) return jId
                    }
                }
            }
        }
        return null
    }

    /** Evaluates every unspent die and returns the single highest-priority (dieIndex, move) pair. */
    fun chooseBestAction(state: GameState): AiChoice? {
        val actorColor = state.activeMoveTokenOwner
        val player = state.players[actorColor] ?: return null
        val remaining = state.remainingDieIndices.ifEmpty { listOf(state.selectedDieIndex) }
        val lockedKillerId = state.killedThisTurnTokenId

        val candidates = mutableListOf<Triple<Int, MoveOption, Int>>()
        for (idx in remaining) {
            val dieVal = state.diceSlots.getOrNull(idx)?.value ?: state.diceValue
            val moves = LudoEngine.computeLegalMoves(state, actorColor, dieVal)
            for (opt in moves) {
                val score = scoreOption(state, player, opt, dieVal, remaining.size)
                candidates.add(Triple(idx, opt, score))
            }
        }
        if (candidates.isEmpty()) return null

        // Respect Post-Kill Token Lock across ALL unspent dice: avoid killer token if any other move exists
        val pool = if (lockedKillerId != null) {
            val nonKiller = candidates.filter { (_, opt, _) ->
                when (opt) {
                    is MoveOption.RescueHostage -> true
                    is MoveOption.MoveToken -> opt.tokenId != lockedKillerId && opt.pairedTokenId != lockedKillerId
                }
            }
            nonKiller.ifEmpty { candidates }
        } else {
            candidates
        }

        val best = pool.maxByOrNull { it.third } ?: return null
        return AiChoice(dieIndex = best.first, move = best.second)
    }

    /** Convenience method returning the best MoveOption for the currently active die. */
    fun chooseMove(state: GameState): MoveOption? =
        chooseBestAction(state)?.move

    private fun scoreOption(
        state: GameState,
        player: PlayerState,
        option: MoveOption,
        dieVal: Int,
        remainingCount: Int,
    ): Int {
        val actorColor = player.color

        // Priority 1: If rolled a 1 and has a hostage token -> rescue hostage first!
        if (option is MoveOption.RescueHostage) {
            return if (!option.landsOnBaseFallback) 15_000 else 13_500
        }

        val move = option as MoveOption.MoveToken
        var score = 0
        val currentTok = player.tokens.firstOrNull { it.id == move.tokenId }

        // Priority 2: Capture! Especially HUGE if hasKilled == false (unlocks Home Stretch)
        if (move.willCaptureIds.isNotEmpty()) {
            score += if (!player.hasKilled) 10_500 else 6_200
            score += move.willCaptureIds.size * 1_500
        }

        // Finishing a token is always huge
        if (move.targetZone == TokenZone.FINISHED) {
            score += 8_000
        }

        // Entering home stretch
        if (currentTok?.zone == TokenZone.TRACK && move.targetZone == TokenZone.HOME_STRETCH) {
            score += 3_200
        }

        // In 2 Dice Mode, prefer playing a 6 FIRST to spawn a token so the second die can advance it immediately
        if (currentTok?.zone == TokenZone.BASE && move.targetZone == TokenZone.TRACK) {
            score += if (remainingCount > 1) 4_200 else 1_400
        }

        // Priority 3: Advance Jori on even rolls (2, 4, 6)
        if (move.isJoriMove && dieVal % 2 == 0) {
            score += 2_600
            if (move.targetZone == TokenZone.TRACK && BoardGeometry.isSafeSquare(move.targetTrackIndex)) {
                score += 800
            }
        }

        // Forming a Jori gives strong blockade defense
        if (move.willFormJori) {
            score += 1_900
        }

        // Priority 4: Safe Stop / Star tiles
        if (move.targetZone == TokenZone.TRACK && BoardGeometry.isSafeSquare(move.targetTrackIndex)) {
            score += 1_400
        }

        // Prefer moving away from a threatened non-safe square if an opponent is behind
        if (currentTok?.zone == TokenZone.TRACK && !BoardGeometry.isSafeSquare(currentTok.trackIndex)) {
            if (isSquareThreatened(state, actorColor, currentTok.trackIndex) && !currentTok.isJori) {
                score += 950
            }
        }

        // Penalize landing right in front of an opponent (unless safe or Jori)
        if (move.targetZone == TokenZone.TRACK &&
            !BoardGeometry.isSafeSquare(move.targetTrackIndex) &&
            !move.isJoriMove &&
            !move.willFormJori
        ) {
            if (isSquareThreatened(state, actorColor, move.targetTrackIndex)) {
                score -= 650
            }
        }

        if (move.willLoopAround) {
            score -= 250
        }

        // Advance tokens closer to home
        score += (move.targetProgress.coerceAtLeast(0)) * 18
        return score
    }

    private fun isSquareThreatened(state: GameState, myColor: PlayerColor, trackIndex: Int): Boolean {
        for (p in state.players.values) {
            if (LudoEngine.isTeammate(state.mode, myColor, p.color)) continue
            for (tok in p.tokens) {
                if (tok.zone == TokenZone.TRACK && !tok.isJori) {
                    val dist = (trackIndex - tok.trackIndex + 52) % 52
                    if (dist in 1..6) return true
                }
            }
        }
        return false
    }
}
