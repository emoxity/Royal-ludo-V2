package com.example.game

import androidx.compose.runtime.Immutable

enum class PlayerColor(
    val displayName: String,
    val startIndex: Int,
    val homeEntranceIndex: Int,
    val yardRowStart: Int,
    val yardColStart: Int,
) {
    RED("Ruby", startIndex = 0, homeEntranceIndex = 50, yardRowStart = 9, yardColStart = 0),
    GREEN("Emerald", startIndex = 13, homeEntranceIndex = 11, yardRowStart = 0, yardColStart = 0),
    YELLOW("Amber", startIndex = 26, homeEntranceIndex = 24, yardRowStart = 0, yardColStart = 9),
    BLUE("Sapphire", startIndex = 39, homeEntranceIndex = 37, yardRowStart = 9, yardColStart = 9);

    val partner: PlayerColor
        get() = when (this) {
            RED -> YELLOW
            YELLOW -> RED
            GREEN -> BLUE
            BLUE -> GREEN
        }

    val teamName: String
        get() = when (this) {
            RED, YELLOW -> "Crown Team (Ruby & Amber)"
            GREEN, BLUE -> "Grove Team (Emerald & Sapphire)"
        }
}

enum class GameMode(
    val title: String,
    val subtitle: String,
    val activeColors: List<PlayerColor>,
    val isTeamMode: Boolean = false,
    val aiColors: Set<PlayerColor> = emptySet(),
) {
    TWO_PLAYER(
        title = "2 Players",
        subtitle = "Pass & Play · Opposite seats",
        activeColors = listOf(PlayerColor.RED, PlayerColor.YELLOW),
    ),
    VS_AI(
        title = "Vs Computer AI",
        subtitle = "Smart tactical opponent",
        activeColors = listOf(PlayerColor.RED, PlayerColor.YELLOW),
        aiColors = setOf(PlayerColor.YELLOW),
    ),
    FOUR_PLAYER_TEAM(
        title = "4 Players · Team",
        subtitle = "2v2 X-Jori with Partner Assist",
        activeColors = listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE),
        isTeamMode = true,
    ),
    FOUR_PLAYER_SOLO(
        title = "4 Players · Solo",
        subtitle = "Free For All",
        activeColors = listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE),
    ),
}

enum class DiceMode(
    val label: String,
    val dieCount: Int,
) {
    ONE_DIE("1 Dice", 1),
    TWO_DICE("2 Dice", 2),
}

@Immutable
data class DieSlot(
    val value: Int,
    val isUsed: Boolean = false,
)

enum class TokenZone {
    BASE,
    TRACK,
    HOME_STRETCH,
    FINISHED,
    HOSTAGE,
}

@Immutable
data class Token(
    val id: String,
    val owner: PlayerColor,
    val index: Int, // 0..3 within owner
    val zone: TokenZone = TokenZone.BASE,
    /**
     * Progress index:
     * - BASE / HOSTAGE: -1
     * - TRACK: 0..50 (or 0..51 when looping without kill) representing steps from owner's startIndex
     * - HOME_STRETCH: 1..5 (5 colored squares leading to center)
     * - FINISHED: 6
     */
    val progress: Int = -1,
    /** Absolute outer track square (0..51) when zone == TRACK, else -1 */
    val trackIndex: Int = -1,
    /** When zone == HOSTAGE, which player holds this token in prison */
    val capturedBy: PlayerColor? = null,
    /** Non-null when paired with another token of the same owner into a Jori */
    val joriId: String? = null,
    /** True while waiting on a safe square right after player manually tapped Split Jori */
    val justSplit: Boolean = false,
) {
    val isJori: Boolean get() = joriId != null
}

@Immutable
data class PlayerState(
    val color: PlayerColor,
    val isAi: Boolean,
    val hasKilled: Boolean = false,
    val canTransferRolls: Boolean = false,
    val finishedCount: Int = 0,
    val tokens: List<Token>,
    val hostagesHeldIds: List<String> = emptyList(),
    val playerName: String? = null,
) {
    val allFinished: Boolean get() = finishedCount >= 4
    val displayLabel: String get() = playerName?.takeIf { it.isNotBlank() } ?: color.displayName
}

@Immutable
data class StepAnimationState(
    val tokenIds: Set<String>,
    val owner: PlayerColor,
    val isJori: Boolean,
    val fromGrid: Pair<Float, Float>,
    val toGrid: Pair<Float, Float>,
    val hopFraction: Float, // 0f..1f across the current square hop
)

@Immutable
data class JoriOffer(
    val owner: PlayerColor,
    val trackIndex: Int,
    val tokenIds: List<String>, // exact 2 single token IDs on the same safe stop tile
)

enum class TurnPhase {
    ROLL,
    ROLLING,
    MOVING,
    ANIMATING,
    GAME_OVER,
}

enum class SoundCue {
    DICE_ROLL,
    MOVE_STEP,
    CAPTURE,
    RESCUE,
    JORI_FORM,
    JORI_SPLIT,
    BLOCKED,
    UNLOCK_HOME,
    FINISH_TOKEN,
    ASSIST_UNLOCK,
    VICTORY,
}

@Immutable
data class ToastEvent(
    val id: Long,
    val message: String,
    val accent: PlayerColor? = null,
    val iconType: ToastIconType = ToastIconType.INFO,
)

enum class ToastIconType {
    INFO,
    LOCK,
    UNLOCK,
    HOSTAGE,
    RESCUE,
    JORI,
    ASSIST,
    VICTORY,
}

sealed interface MoveOption {
    val actingColor: PlayerColor

    /** Move a single token out of base onto start (on roll 6) or advance along track/home stretch */
    data class MoveToken(
        override val actingColor: PlayerColor,
        val tokenId: String,
        val stepsToAdvance: Int,
        val targetZone: TokenZone,
        val targetTrackIndex: Int,
        val targetProgress: Int,
        val willLoopAround: Boolean = false,
        val willCaptureIds: List<String> = emptyList(),
        val willFormJori: Boolean = false,
        val isJoriMove: Boolean = false,
        val pairedTokenId: String? = null,
    ) : MoveOption

    /** Rescue 1 hostage token back to its owner's start square (on roll 1) */
    data class RescueHostage(
        override val actingColor: PlayerColor,
        val hostageTokenId: String,
        val captorColor: PlayerColor,
        val landsOnBaseFallback: Boolean = false,
    ) : MoveOption
}

@Immutable
data class GridCoord(val row: Int, val col: Int)

@Immutable
data class GameState(
    val mode: GameMode = GameMode.VS_AI,
    val diceMode: DiceMode = DiceMode.ONE_DIE,
    val players: Map<PlayerColor, PlayerState> = emptyMap(),
    val turnOrder: List<PlayerColor> = emptyList(),
    val currentTurnColor: PlayerColor = PlayerColor.RED,
    val phase: TurnPhase = TurnPhase.ROLL,
    val diceValue: Int = 6,
    val diceSlots: List<DieSlot> = listOf(DieSlot(6)),
    val selectedDieIndex: Int = 0,
    val pendingBonusRoll: Boolean = false,
    val consecutiveSixes: Int = 0,
    val turnSixCount: Int = 0,
    val killedThisTurnTokenId: String? = null,
    val legalMoves: List<MoveOption> = emptyList(),
    val splittableJoriIds: List<String> = emptyList(),
    val formableJoriOffers: List<JoriOffer> = emptyList(),
    val pendingJoriChoice: JoriOffer? = null,
    val showRescuePicker: Boolean = false,
    val winnerColors: List<PlayerColor> = emptyList(),
    val winnerLabel: String = "",
    val toast: ToastEvent? = null,
    val toastCounter: Long = 0L,
    val lastSound: Pair<Long, SoundCue>? = null,
    val soundCounter: Long = 0L,
    val lastMoveDescription: String = "Tap the die to begin your turn",
    val activeMoveTokenOwner: PlayerColor = PlayerColor.RED,
) {
    val currentPlayer: PlayerState? get() = players[currentTurnColor]
    val effectiveActor: PlayerState? get() = players[activeMoveTokenOwner]
    val remainingDieIndices: List<Int>
        get() = diceSlots.indices.filter { !diceSlots[it].isUsed }
    val activeDieValue: Int
        get() = diceSlots.getOrNull(selectedDieIndex)?.value ?: diceValue
}
