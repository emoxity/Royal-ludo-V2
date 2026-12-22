package com.example

import com.example.game.GameMode
import com.example.game.LudoAi
import com.example.game.LudoEngine
import com.example.game.MoveOption
import com.example.game.PlayerColor
import com.example.game.TokenZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoEngineTest {

    @Test
    fun rule1_noKillNoHome_loopsAroundUntilKilled() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER)
        val red = base.players[PlayerColor.RED]!!
        // Put Red token right at Red's home entrance (progress 50, trackIndex 50) with hasKilled = false
        val redTok = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 50, trackIndex = 50)
        val lockedState = base.copy(
            players = base.players + (PlayerColor.RED to red.copy(hasKilled = false, tokens = listOf(redTok) + red.tokens.drop(1))),
        )
        val movesLocked = LudoEngine.computeLegalMoves(lockedState, PlayerColor.RED, 3)
            .filterIsInstance<MoveOption.MoveToken>()
        assertEquals(1, movesLocked.size)
        assertEquals(TokenZone.TRACK, movesLocked[0].targetZone)
        assertTrue(movesLocked[0].willLoopAround)
        assertEquals(1, movesLocked[0].targetProgress)

        // Now set hasKilled = true -> enters HOME_STRETCH at progress 3!
        val unlockedState = lockedState.copy(
            players = lockedState.players + (PlayerColor.RED to lockedState.players[PlayerColor.RED]!!.copy(hasKilled = true)),
        )
        val movesUnlocked = LudoEngine.computeLegalMoves(unlockedState, PlayerColor.RED, 3)
            .filterIsInstance<MoveOption.MoveToken>()
        assertEquals(1, movesUnlocked.size)
        assertEquals(TokenZone.HOME_STRETCH, movesUnlocked[0].targetZone)
        assertFalse(movesUnlocked[0].willLoopAround)
        assertEquals(3, movesUnlocked[0].targetProgress)
    }

    @Test
    fun rule2_hostageCapture_andRescueOnOne() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!
        val redTok = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2)
        val yellowTok = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 31, trackIndex = 5)
        val state = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(redTok) + red.tokens.drop(1)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(yellowTok) + yellow.tokens.drop(1)),
            ),
        )
        val rolled = LudoEngine.applyDiceRoll(state, 3)
        val capMove = rolled.legalMoves.filterIsInstance<MoveOption.MoveToken>().single()
        assertEquals(listOf(yellowTok.id), capMove.willCaptureIds)

        val afterCapture = LudoEngine.applyMove(rolled, capMove)
        val newRed = afterCapture.players[PlayerColor.RED]!!
        val newYellow = afterCapture.players[PlayerColor.YELLOW]!!
        assertTrue(newRed.hasKilled)
        assertEquals(listOf(yellowTok.id), newRed.hostagesHeldIds)
        assertEquals(TokenZone.HOSTAGE, newYellow.tokens[0].zone)
        assertEquals(PlayerColor.RED, newYellow.tokens[0].capturedBy)

        // Yellow rolls 1 -> RescueHostage option available and AI chooses it first!
        val yellowTurn = afterCapture.copy(currentTurnColor = PlayerColor.YELLOW, activeMoveTokenOwner = PlayerColor.YELLOW)
        val yellowRolled1 = LudoEngine.applyDiceRoll(yellowTurn, 1)
        val rescueOpt = yellowRolled1.legalMoves.filterIsInstance<MoveOption.RescueHostage>().singleOrNull()
        assertNotNull(rescueOpt)
        assertTrue(LudoAi.chooseMove(yellowRolled1) is MoveOption.RescueHostage)

        val afterRescue = LudoEngine.applyMove(yellowRolled1, rescueOpt!!)
        assertEquals(TokenZone.BASE, afterRescue.players[PlayerColor.YELLOW]!!.tokens[0].zone)
        assertEquals(-1, afterRescue.players[PlayerColor.YELLOW]!!.tokens[0].trackIndex)
        assertEquals(-1, afterRescue.players[PlayerColor.YELLOW]!!.tokens[0].progress)
        assertTrue(afterRescue.players[PlayerColor.RED]!!.hostagesHeldIds.isEmpty())
    }

    @Test
    fun rule3_joriBlockade_evenMovement_andSplitOnSafeOnly() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!

        // Put Yellow Jori on non-safe trackIndex 5
        val y0 = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 31, trackIndex = 5, joriId = "JY")
        val y1 = yellow.tokens[1].copy(zone = TokenZone.TRACK, progress = 31, trackIndex = 5, joriId = "JY")
        // Put Red single token at trackIndex 3
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 3, trackIndex = 3)
        val blockedState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(r0) + red.tokens.drop(1)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(y0, y1) + yellow.tokens.drop(2)),
            ),
        )
        // Red single token rolling 4 CANNOT jump past Yellow Jori at index 5!
        assertTrue(LudoEngine.computeLegalMoves(blockedState, PlayerColor.RED, 4).isEmpty())

        // Yellow Jori CANNOT move on odd roll 3, CAN move on even roll 4 by 2 steps (5 -> 7)
        assertTrue(LudoEngine.computeLegalMoves(blockedState, PlayerColor.YELLOW, 3).isEmpty())
        val joriMoves = LudoEngine.computeLegalMoves(blockedState, PlayerColor.YELLOW, 4)
            .filterIsInstance<MoveOption.MoveToken>()
        assertEquals(1, joriMoves.size)
        assertEquals(2, joriMoves[0].stepsToAdvance)
        assertEquals(7, joriMoves[0].targetTrackIndex)

        // Cannot split on non-safe index 5
        assertTrue(LudoEngine.getSplittableJoriIds(blockedState, PlayerColor.YELLOW).isEmpty())

        // Move Yellow Jori to Star safe tile index 8 -> CAN split!
        val safeState = blockedState.copy(
            players = blockedState.players + (
                PlayerColor.YELLOW to blockedState.players[PlayerColor.YELLOW]!!.copy(
                    tokens = listOf(
                        y0.copy(progress = 34, trackIndex = 8),
                        y1.copy(progress = 34, trackIndex = 8),
                    ) + yellow.tokens.drop(2)
                )
            ),
            currentTurnColor = PlayerColor.YELLOW,
            activeMoveTokenOwner = PlayerColor.YELLOW,
        )
        assertEquals(listOf("JY"), LudoEngine.getSplittableJoriIds(safeState, PlayerColor.YELLOW))
        val afterSplit = LudoEngine.splitJori(safeState, "JY")
        assertFalse(afterSplit.players[PlayerColor.YELLOW]!!.tokens[0].isJori)
        assertFalse(afterSplit.players[PlayerColor.YELLOW]!!.tokens[1].isJori)
    }

    @Test
    fun rule4_teamPartnerAssist_unlocksOnSix() {
        val base = LudoEngine.createInitialState(GameMode.FOUR_PLAYER_TEAM)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!
        val redDone = red.copy(
            finishedCount = 4,
            hasKilled = true,
            canTransferRolls = false,
            tokens = red.tokens.map { it.copy(zone = TokenZone.FINISHED, progress = 6) },
        )
        val state = base.copy(
            players = base.players + (PlayerColor.RED to redDone),
            currentTurnColor = PlayerColor.RED,
            activeMoveTokenOwner = PlayerColor.RED,
        )

        // Rolling 4 while Assist is locked -> does NOT unlock, advances turn
        val after4 = LudoEngine.applyDiceRoll(state, 4)
        assertFalse(after4.players[PlayerColor.RED]!!.canTransferRolls)
        assertEquals(PlayerColor.GREEN, after4.currentTurnColor)

        // Rolling 6 -> unlocks Partner Assist and immediately exposes Yellow's moves!
        val after6 = LudoEngine.applyDiceRoll(state, 6)
        assertTrue(after6.players[PlayerColor.RED]!!.canTransferRolls)
        assertEquals(PlayerColor.YELLOW, after6.activeMoveTokenOwner)
        assertTrue(after6.legalMoves.any { it.actingColor == PlayerColor.YELLOW })
        assertEquals(4, yellow.tokens.size)
    }

    @Test
    fun twoDice_applySeparatelyOrSequentiallyToSameToken() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.TWO_DICE)
        val red = base.players[PlayerColor.RED]!!
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2)
        val r1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 10, trackIndex = 10)
        val state = base.copy(
            players = base.players + (PlayerColor.RED to red.copy(tokens = listOf(r0, r1) + red.tokens.drop(2))),
        )
        val rolled = LudoEngine.applyDiceRollValues(state, listOf(4, 2))
        assertEquals(0, rolled.selectedDieIndex)
        assertEquals(4, rolled.diceValue)

        // Apply [4] to r0 (2 -> 6)
        val move4 = rolled.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }
        val afterFirst = LudoEngine.applyMove(rolled, move4)
        assertEquals(6, afterFirst.players[PlayerColor.RED]!!.tokens[0].trackIndex)
        // Remaining die [2] is automatically selected and still in MOVING phase!
        assertEquals(com.example.game.TurnPhase.MOVING, afterFirst.phase)
        assertEquals(1, afterFirst.selectedDieIndex)
        assertEquals(2, afterFirst.diceValue)

        // Apply [2] sequentially to the SAME token r0 (6 -> 8)
        val move2Same = afterFirst.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }
        val afterSecond = LudoEngine.applyMove(afterFirst, move2Same)
        assertEquals(8, afterSecond.players[PlayerColor.RED]!!.tokens[0].trackIndex)
        // Turn advances to Yellow after both dice are spent
        assertEquals(PlayerColor.YELLOW, afterSecond.currentTurnColor)
    }

    @Test
    fun twoDice_doubleOneRescuesTwoHostages_andJoriUsesEvenDieOnly() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.TWO_DICE)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!
        val h0 = red.tokens[0].copy(zone = TokenZone.HOSTAGE, capturedBy = PlayerColor.YELLOW)
        val h1 = red.tokens[1].copy(zone = TokenZone.HOSTAGE, capturedBy = PlayerColor.YELLOW)
        val state = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(h0, h1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow.copy(hostagesHeldIds = listOf(h0.id, h1.id)),
            ),
        )
        val rolled11 = LudoEngine.applyDiceRollValues(state, listOf(1, 1))
        val firstRescue = rolled11.legalMoves.filterIsInstance<MoveOption.RescueHostage>().first()
        val afterFirst = LudoEngine.applyMove(rolled11, firstRescue)
        // Second [1] still available to rescue the second hostage!
        assertEquals(com.example.game.TurnPhase.MOVING, afterFirst.phase)
        val secondRescue = afterFirst.legalMoves.filterIsInstance<MoveOption.RescueHostage>().single()
        val afterSecond = LudoEngine.applyMove(afterFirst, secondRescue)
        assertTrue(afterSecond.players[PlayerColor.YELLOW]!!.hostagesHeldIds.isEmpty())
        assertEquals(0, afterSecond.players[PlayerColor.RED]!!.tokens.count { it.zone == TokenZone.HOSTAGE })
        assertTrue(afterSecond.players[PlayerColor.RED]!!.tokens.all { it.zone == TokenZone.BASE })

        // Test Jori uses even die [4] even when first die is odd [3]
        val j0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2, joriId = "JR")
        val j1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2, joriId = "JR")
        val joriState = base.copy(
            players = base.players + (PlayerColor.RED to red.copy(tokens = listOf(j0, j1) + red.tokens.drop(2))),
        )
        val rolled34 = LudoEngine.applyDiceRollValues(joriState, listOf(3, 4))
        // Engine auto-selects even die [4] because odd [3] cannot move the Jori!
        assertEquals(1, rolled34.selectedDieIndex)
        assertEquals(4, rolled34.diceValue)
        assertEquals(1, rolled34.legalMoves.size)
        val aiChoice = LudoAi.chooseBestAction(rolled34)
        assertNotNull(aiChoice)
        assertEquals(1, aiChoice!!.dieIndex)
    }

    @Test
    fun twoDice_teamAssistUnlocksOnEitherDieSix() {
        val base = LudoEngine.createInitialState(GameMode.FOUR_PLAYER_TEAM, com.example.game.DiceMode.TWO_DICE)
        val red = base.players[PlayerColor.RED]!!
        val redDone = red.copy(
            finishedCount = 4,
            hasKilled = true,
            canTransferRolls = false,
            tokens = red.tokens.map { it.copy(zone = TokenZone.FINISHED, progress = 6) },
        )
        val state = base.copy(
            players = base.players + (PlayerColor.RED to redDone),
            currentTurnColor = PlayerColor.RED,
            activeMoveTokenOwner = PlayerColor.RED,
        )
        val after36 = LudoEngine.applyDiceRollValues(state, listOf(3, 6))
        assertTrue(after36.players[PlayerColor.RED]!!.canTransferRolls)
        assertEquals(PlayerColor.YELLOW, after36.activeMoveTokenOwner)
        // [3, 6] unlocks Assist, but ONLY double-6 [6, 6] grants an extra turn!
        assertFalse(after36.pendingBonusRoll)
    }

    @Test
    fun oneDice_threeSixesCancelsTurn() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.ONE_DIE)
        val s1 = LudoEngine.applyDiceRoll(base, 6)
        assertEquals(1, s1.consecutiveSixes)
        assertTrue(s1.pendingBonusRoll)

        val s2 = LudoEngine.applyDiceRoll(s1, 6)
        assertEquals(2, s2.consecutiveSixes)

        val s3 = LudoEngine.applyDiceRoll(s2, 6)
        assertEquals(PlayerColor.YELLOW, s3.currentTurnColor)
        assertEquals(0, s3.consecutiveSixes)
        assertEquals("3 Sixes! Turn canceled!", s3.toast?.message)
    }

    @Test
    fun twoDice_onlyDoubleSixGrantsExtraTurn_andSixSixesCancelsTurn() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.TWO_DICE)

        // [6, 3] must NOT grant extra turn
        val mixed63 = LudoEngine.applyDiceRollValues(base, listOf(6, 3))
        assertFalse(mixed63.pendingBonusRoll)
        assertEquals(0, mixed63.turnSixCount)

        // [6, 6] DOES grant extra turn and increments turnSixCount by 2 each time
        val d1 = LudoEngine.applyDiceRollValues(base, listOf(6, 6))
        assertTrue(d1.pendingBonusRoll)
        assertEquals(2, d1.turnSixCount)

        val d2 = LudoEngine.applyDiceRollValues(d1, listOf(6, 6))
        assertTrue(d2.pendingBonusRoll)
        assertEquals(4, d2.turnSixCount)

        val d3 = LudoEngine.applyDiceRollValues(d2, listOf(6, 6))
        assertEquals(PlayerColor.YELLOW, d3.currentTurnColor)
        assertEquals(0, d3.turnSixCount)
        assertEquals("6 Sixes! Turn canceled!", d3.toast?.message)
    }

    @Test
    fun postKillTokenLock_preventsReusingKillerWhenAnotherTokenCanMove_andAllowsWhenOnlyOption() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.TWO_DICE)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!

        // r0 at 2 kills y0 at 5 using [3]; r1 is at 10 (can move on [2])
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2)
        val r1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 10, trackIndex = 10)
        val y0 = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 31, trackIndex = 5)
        val stateWithOther = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(r0, r1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(y0) + yellow.tokens.drop(1)),
            ),
        )
        val rolled32 = LudoEngine.applyDiceRollValues(stateWithOther, listOf(3, 2))
        val killMove = rolled32.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }
        assertTrue(killMove.willCaptureIds.isNotEmpty())

        val afterKill = LudoEngine.applyMove(rolled32, killMove)
        assertEquals(r0.id, afterKill.killedThisTurnTokenId)
        // Remaining die [2] MUST lock r0 and only offer r1!
        val remMoves = afterKill.legalMoves.filterIsInstance<MoveOption.MoveToken>()
        assertEquals(1, remMoves.size)
        assertEquals(r1.id, remMoves[0].tokenId)
        // AI respects the lock too
        assertEquals(r1.id, (LudoAi.chooseBestAction(afterKill)!!.move as MoveOption.MoveToken).tokenId)

        // Exception: when r0 is the ONLY movable token (r1 stuck in BASE), r0 IS allowed!
        val stateNoOther = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(r0) + red.tokens.drop(1)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(y0) + yellow.tokens.drop(1)),
            ),
        )
        val rolled32Solo = LudoEngine.applyDiceRollValues(stateNoOther, listOf(3, 2))
        val killMoveSolo = rolled32Solo.legalMoves.filterIsInstance<MoveOption.MoveToken>().single()
        val afterKillSolo = LudoEngine.applyMove(rolled32Solo, killMoveSolo)
        assertEquals(r0.id, afterKillSolo.killedThisTurnTokenId)
        assertEquals(listOf(r0.id), afterKillSolo.legalMoves.filterIsInstance<MoveOption.MoveToken>().map { it.tokenId })
    }

    @Test
    fun captureGrantsBonusRoll_inOneAndTwoDice_andComputeHopPathWorks() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.TWO_DICE)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2)
        val r1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 10, trackIndex = 10)
        val y0 = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 31, trackIndex = 5)
        val y1 = yellow.tokens[1].copy(zone = TokenZone.TRACK, progress = 38, trackIndex = 12)
        val state = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(r0, r1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(y0, y1) + yellow.tokens.drop(2)),
            ),
        )
        val rolled32 = LudoEngine.applyDiceRollValues(state, listOf(3, 2))
        val kill1 = rolled32.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }

        // Hop path for 3-step move should have 4 grid coordinates (start + 3 steps)
        val path = LudoEngine.computeHopPath(rolled32, kill1)
        assertEquals(4, path.size)

        // First kill unlocks home AND grants bonus roll!
        val afterKill1 = LudoEngine.applyMove(rolled32, kill1)
        assertTrue(afterKill1.pendingBonusRoll)
        assertEquals("Captured! Home unlocked & Bonus roll!", afterKill1.toast?.message)
        assertEquals(r0.id, afterKill1.killedThisTurnTokenId)

        // Second kill on remaining die [2] (r1 at 10 kills y1 at 12) shows standard Bonus roll toast!
        val kill2 = afterKill1.legalMoves.filterIsInstance<MoveOption.MoveToken>().single()
        assertEquals(r1.id, kill2.tokenId)
        val afterKill2 = LudoEngine.applyMove(afterKill1, kill2)
        assertEquals("Captured! Bonus roll!", afterKill2.toast?.message)
        // Fresh bonus roll starts for RED with both dice ready!
        assertEquals(PlayerColor.RED, afterKill2.currentTurnColor)
        assertEquals(com.example.game.TurnPhase.ROLL, afterKill2.phase)
    }

    @Test
    fun refinedJoriRules_optionalOnStops_equalVsEqual_autoSplitHome_andHomeReachBonus() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.ONE_DIE)
        val red = base.players[PlayerColor.RED]!!
        val yellow = base.players[PlayerColor.YELLOW]!!

        // 1. Optional Jori on Safe Stop (Star index 8): landing on friendly token must NOT auto-form; offers pendingJoriChoice!
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 5, trackIndex = 5)
        val r1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 8, trackIndex = 8)
        val stopState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(r0, r1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow,
            ),
        )
        val rolled3 = LudoEngine.applyDiceRoll(stopState, 3)
        val moveToStar = rolled3.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }
        val afterStar = LudoEngine.applyMove(rolled3, moveToStar)
        assertFalse(afterStar.players[PlayerColor.RED]!!.tokens[0].isJori)
        assertNotNull(afterStar.pendingJoriChoice)

        // Declining keeps them separate; accepting pairs them into a Jori
        val afterKeep = LudoEngine.declineJoriChoice(afterStar)
        assertTrue(afterKeep.players[PlayerColor.RED]!!.tokens.none { it.isJori })
        val afterMake = LudoEngine.formJori(afterStar, afterStar.pendingJoriChoice!!)
        assertEquals(2, afterMake.players[PlayerColor.RED]!!.tokens.count { it.isJori })

        // 2. Equal-vs-Equal combat: Red Jori at index 5 CANNOT capture Yellow SINGLE token at index 7 (roll 4 -> 2 steps)
        val rJ0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 5, trackIndex = 5, joriId = "JR")
        val rJ1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 5, trackIndex = 5, joriId = "JR")
        val ySingle = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 33, trackIndex = 7)
        val vsSingleState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(rJ0, rJ1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(ySingle) + yellow.tokens.drop(1)),
            ),
        )
        assertTrue(LudoEngine.computeLegalMoves(vsSingleState, PlayerColor.RED, 4).isEmpty())

        // Red Jori CAN capture Yellow JORI at index 7!
        val yJ0 = yellow.tokens[0].copy(zone = TokenZone.TRACK, progress = 33, trackIndex = 7, joriId = "JY")
        val yJ1 = yellow.tokens[1].copy(zone = TokenZone.TRACK, progress = 33, trackIndex = 7, joriId = "JY")
        val vsJoriState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(tokens = listOf(rJ0, rJ1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow.copy(tokens = listOf(yJ0, yJ1) + yellow.tokens.drop(2)),
            ),
        )
        val joriCap = LudoEngine.computeLegalMoves(vsJoriState, PlayerColor.RED, 4)
            .filterIsInstance<MoveOption.MoveToken>().single()
        assertEquals(2, joriCap.willCaptureIds.size)

        // 3. Auto-split in Home Stretch when Jori enters home stretch (hasKilled = true, progress 50 -> +1 via roll 2)
        val rHomeJ0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 50, trackIndex = 50, joriId = "JR")
        val rHomeJ1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 50, trackIndex = 50, joriId = "JR")
        val enterHomeState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(hasKilled = true, tokens = listOf(rHomeJ0, rHomeJ1) + red.tokens.drop(2)),
                PlayerColor.YELLOW to yellow,
            ),
        )
        val rolled2 = LudoEngine.applyDiceRoll(enterHomeState, 2)
        val enterMove = rolled2.legalMoves.filterIsInstance<MoveOption.MoveToken>().single()
        val afterEnter = LudoEngine.applyMove(rolled2, enterMove)
        assertEquals(TokenZone.HOME_STRETCH, afterEnter.players[PlayerColor.RED]!!.tokens[0].zone)
        assertTrue(afterEnter.players[PlayerColor.RED]!!.tokens.none { it.isJori })
        assertEquals("Jori entered Home Stretch — auto-split into 2 tokens!", afterEnter.toast?.message)

        // 4. Goti Pass (Home Reach) grants bonus roll with exact toast!
        val rNear = red.tokens[0].copy(zone = TokenZone.HOME_STRETCH, progress = 4)
        val finishState = base.copy(
            players = mapOf(
                PlayerColor.RED to red.copy(hasKilled = true, tokens = listOf(rNear) + red.tokens.drop(1)),
                PlayerColor.YELLOW to yellow,
            ),
        )
        val rolled2Finish = LudoEngine.applyDiceRoll(finishState, 2)
        val finMove = rolled2Finish.legalMoves.filterIsInstance<MoveOption.MoveToken>().single()
        val afterFinish = LudoEngine.applyMove(rolled2Finish, finMove)
        assertEquals(TokenZone.FINISHED, afterFinish.players[PlayerColor.RED]!!.tokens[0].zone)
        assertEquals("Home reached! Bonus roll!", afterFinish.toast?.message)
        assertEquals(PlayerColor.RED, afterFinish.currentTurnColor)
        assertEquals(com.example.game.TurnPhase.ROLL, afterFinish.phase)
    }

    @Test
    fun joriFormsOnNormalTile_butCannotSplitOnNormalTile() {
        val base = LudoEngine.createInitialState(GameMode.TWO_PLAYER, com.example.game.DiceMode.ONE_DIE)
        val red = base.players[PlayerColor.RED]!!
        // Normal NON-safe track square index 5 (not a Start or Star)
        val r0 = red.tokens[0].copy(zone = TokenZone.TRACK, progress = 2, trackIndex = 2)
        val r1 = red.tokens[1].copy(zone = TokenZone.TRACK, progress = 5, trackIndex = 5)
        val state = base.copy(
            players = base.players + (PlayerColor.RED to red.copy(tokens = listOf(r0, r1) + red.tokens.drop(2))),
        )
        val rolled3 = LudoEngine.applyDiceRoll(state, 3)
        val moveToNormal = rolled3.legalMoves.filterIsInstance<MoveOption.MoveToken>().first { it.tokenId == r0.id }
        val afterLand = LudoEngine.applyMove(rolled3, moveToNormal)

        // Must NOT auto-form; must offer optional Make Jori / Keep Separate choice on normal tile!
        assertTrue(afterLand.players[PlayerColor.RED]!!.tokens.none { it.isJori })
        assertNotNull(afterLand.pendingJoriChoice)
        assertEquals(5, afterLand.pendingJoriChoice!!.trackIndex)

        // Forming Jori on normal tile succeeds
        val afterMake = LudoEngine.formJori(afterLand, afterLand.pendingJoriChoice!!)
        assertEquals(2, afterMake.players[PlayerColor.RED]!!.tokens.count { it.isJori })

        // Splitting on normal tile index 5 MUST remain forbidden!
        assertTrue(LudoEngine.getSplittableJoriIds(afterMake, PlayerColor.RED).isEmpty())
    }
}
