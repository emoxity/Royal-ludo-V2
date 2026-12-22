package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.DiceMode
import com.example.game.DieSlot
import com.example.game.GameState
import com.example.game.JoriOffer
import com.example.game.LudoEngine
import com.example.game.MoveOption
import com.example.game.PlayerColor
import com.example.game.PlayerState
import com.example.game.StepAnimationState
import com.example.game.ToastIconType
import com.example.game.TurnPhase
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
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    state: GameState,
    soundEnabled: Boolean,
    onBackToMenu: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenRules: () -> Unit,
    onRollDice: () -> Unit,
    onDieSelected: (Int) -> Unit,
    onTokenTapped: (String) -> Unit,
    onRescueSelected: (MoveOption.RescueHostage) -> Unit,
    onOpenRescuePicker: (Boolean) -> Unit,
    onSplitJori: (String) -> Unit,
    onPassBlockedTurn: () -> Unit,
    onDismissToast: () -> Unit,
    stepAnimation: StepAnimationState? = null,
    isHotspotMatch: Boolean = false,
    hotspotLocalColor: PlayerColor? = null,
    voiceMuted: Boolean = true,
    voiceSpeakerOn: Boolean = true,
    onToggleVoiceMute: () -> Unit = {},
    onToggleVoiceSpeaker: () -> Unit = {},
    onMakeJori: (JoriOffer) -> Unit = {},
    onKeepSeparate: () -> Unit = {},
) {
    BackHandler(onBack = onBackToMenu)

    LaunchedEffect(state.toast?.id) {
        if (state.toast != null) {
            delay(2800L)
            onDismissToast()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "active_corner_pulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    val rescueOptions = state.legalMoves.filterIsInstance<MoveOption.RescueHostage>()
    val canHumanAct = state.currentPlayer?.isAi == false &&
        (!isHotspotMatch || hotspotLocalColor == null || state.currentTurnColor == hotspotLocalColor)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(MahoganyDark, MahoganyMid, MahoganyDark))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val isWide = maxWidth >= 720.dp

            if (isWide) {
                // Tabletop / Tablet: corner cards flank the centered board on left & right
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    GameTopBar(
                        state = state,
                        soundEnabled = soundEnabled,
                        isHotspotMatch = isHotspotMatch,
                        voiceMuted = voiceMuted,
                        voiceSpeakerOn = voiceSpeakerOn,
                        onBackToMenu = onBackToMenu,
                        onRestart = onRestart,
                        onToggleSound = onToggleSound,
                        onToggleVoiceMute = onToggleVoiceMute,
                        onToggleVoiceSpeaker = onToggleVoiceSpeaker,
                        onOpenRules = onOpenRules,
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left flank: Green (top-left) & Red (bottom-left)
                        Column(
                            modifier = Modifier
                                .width(205.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.GREEN,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.RED,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                            )
                        }

                        // Centered 15x15 Board
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            LudoBoardCanvas(
                                state = state,
                                onTokenTapped = onTokenTapped,
                                stepAnimation = stepAnimation,
                                modifier = Modifier.widthIn(max = 560.dp),
                            )
                        }

                        // Right flank: Yellow (top-right) & Blue (bottom-right)
                        Column(
                            modifier = Modifier
                                .width(205.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.YELLOW,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.BLUE,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                            )
                        }
                    }

                    TurnStatusAndActionsStrip(
                        state = state,
                        canHumanAct = canHumanAct,
                        rescueOptions = rescueOptions,
                        onRescueClicked = {
                            if (rescueOptions.size == 1) onRescueSelected(rescueOptions.first())
                            else onOpenRescuePicker(true)
                        },
                        onSplitJori = onSplitJori,
                        onMakeJori = onMakeJori,
                        onPassBlockedTurn = onPassBlockedTurn,
                    )
                }
            } else {
                // Portrait phone: Ludo King / Ludo Star layout with 4 corner cards hugging above & below the centered board
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    GameTopBar(
                        state = state,
                        soundEnabled = soundEnabled,
                        isHotspotMatch = isHotspotMatch,
                        voiceMuted = voiceMuted,
                        voiceSpeakerOn = voiceSpeakerOn,
                        onBackToMenu = onBackToMenu,
                        onRestart = onRestart,
                        onToggleSound = onToggleSound,
                        onToggleVoiceMute = onToggleVoiceMute,
                        onToggleVoiceSpeaker = onToggleVoiceSpeaker,
                        onOpenRules = onOpenRules,
                    )

                    // Center stack keeping corner cards snug right outside each player's home base!
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // TOP CORNERS: Green (top-left) | Yellow (top-right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.GREEN,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                modifier = Modifier.weight(1f),
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.YELLOW,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Centered crisp 15x15 board
                        LudoBoardCanvas(
                            state = state,
                            onTokenTapped = onTokenTapped,
                            stepAnimation = stepAnimation,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(8.dp))

                        // BOTTOM CORNERS: Red (bottom-left) | Blue (bottom-right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.RED,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                modifier = Modifier.weight(1f),
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.BLUE,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Slim contextual turn status + Rescue / Split Jori / Pass strip (NO fixed dice bar!)
                    TurnStatusAndActionsStrip(
                        state = state,
                        canHumanAct = canHumanAct,
                        rescueOptions = rescueOptions,
                        onRescueClicked = {
                            if (rescueOptions.size == 1) onRescueSelected(rescueOptions.first())
                            else onOpenRescuePicker(true)
                        },
                        onSplitJori = onSplitJori,
                        onMakeJori = onMakeJori,
                        onPassBlockedTurn = onPassBlockedTurn,
                    )
                }
            }
        }

        // Floating custom rule toast banner
        AnimatedVisibility(
            visible = state.toast != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 58.dp, start = 20.dp, end = 20.dp),
        ) {
            state.toast?.let { toast ->
                val accent = toast.accent?.palette()?.light ?: BrassGoldBright
                val icon = when (toast.iconType) {
                    ToastIconType.LOCK -> Icons.Rounded.Lock
                    ToastIconType.UNLOCK -> Icons.Rounded.LockOpen
                    ToastIconType.HOSTAGE -> Icons.Rounded.Lock
                    ToastIconType.RESCUE -> Icons.Rounded.LockOpen
                    ToastIconType.JORI -> Icons.Rounded.Shield
                    ToastIconType.ASSIST -> Icons.Rounded.Handshake
                    ToastIconType.VICTORY -> Icons.Rounded.EmojiEvents
                    ToastIconType.INFO -> Icons.Rounded.Shield
                }
                Surface(
                    color = MahoganyDark.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 10.dp,
                    modifier = Modifier
                        .border(1.5.dp, accent, RoundedCornerShape(16.dp))
                        .testTag("game_toast_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = toast.message,
                            style = MaterialTheme.typography.labelLarge,
                            color = CreamText,
                        )
                    }
                }
            }
        }

        if (state.showRescuePicker && rescueOptions.isNotEmpty()) {
            HostageRescueDialog(
                rescueOptions = rescueOptions,
                onSelect = onRescueSelected,
                onDismiss = { onOpenRescuePicker(false) },
            )
        }

        val joriChoice = state.pendingJoriChoice
        if (joriChoice != null && canHumanAct) {
            JoriChoiceDialog(
                offer = joriChoice,
                onMakeJori = { onMakeJori(joriChoice) },
                onKeepSeparate = onKeepSeparate,
            )
        }

        if (state.phase == TurnPhase.GAME_OVER) {
            VictoryDialog(
                winnerLabel = state.winnerLabel,
                winnerColors = state.winnerColors,
                onPlayAgain = onRestart,
                onMenu = onBackToMenu,
            )
        }
    }
}

@Composable
private fun CornerSlot(
    state: GameState,
    color: PlayerColor,
    alignEnd: Boolean,
    glowPulse: Float,
    isHotspotMatch: Boolean,
    hotspotLocalColor: PlayerColor?,
    onRollDice: () -> Unit,
    onDieSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.players[color]
    if (player == null) {
        // Reserve diagonal alignment slot in 2-player / Vs AI modes
        Spacer(modifier = modifier.height(78.dp))
        return
    }
    PlayerCornerCard(
        state = state,
        player = player,
        alignEnd = alignEnd,
        glowPulse = glowPulse,
        isHotspotMatch = isHotspotMatch,
        hotspotLocalColor = hotspotLocalColor,
        onRollDice = onRollDice,
        onDieSelected = onDieSelected,
        modifier = modifier,
    )
}

/**
 * Compact Ludo King / Ludo Star style corner card anchored outside each player's home yard.
 * Holds Player crest/name, Home Lock icon & finish progress, Prison (Hostages held) badge,
 * Jori/Assist indicator, AND this player's own 1-die or 2-dice roller box.
 */
@Composable
private fun PlayerCornerCard(
    state: GameState,
    player: PlayerState,
    alignEnd: Boolean,
    glowPulse: Float,
    isHotspotMatch: Boolean,
    hotspotLocalColor: PlayerColor?,
    onRollDice: () -> Unit,
    onDieSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = player.color.palette()
    val isCurrentTurn = state.currentTurnColor == player.color && state.phase != TurnPhase.GAME_OVER
    val isOwnedLocally = !isHotspotMatch || hotspotLocalColor == null || player.color == hotspotLocalColor
    val isAssistTarget = state.mode.isTeamMode &&
        state.activeMoveTokenOwner == player.color &&
        state.currentTurnColor != player.color &&
        state.phase != TurnPhase.GAME_OVER
    val isTwoDice = state.diceMode == DiceMode.TWO_DICE
    val canHumanRollHere = isCurrentTurn && !player.isAi && isOwnedLocally && state.phase == TurnPhase.ROLL
    val canHumanSelectDieHere = isCurrentTurn && !player.isAi && isOwnedLocally && state.phase == TurnPhase.MOVING
    val isRollingHere = isCurrentTurn && state.phase == TurnPhase.ROLLING

    val cardShape = RoundedCornerShape(14.dp)
    val borderColor = when {
        isCurrentTurn -> BrassGoldBright.copy(alpha = 0.65f + 0.35f * glowPulse)
        isAssistTarget -> pal.light.copy(alpha = 0.85f)
        else -> WalnutBorder.copy(alpha = 0.45f)
    }

    val hostageOwners = player.hostagesHeldIds.mapNotNull { id ->
        LudoEngine.findToken(state, id)?.owner
    }
    val hasJori = player.tokens.any { it.isJori }

    val diceSlotsToShow = if (isCurrentTurn) {
        state.diceSlots
    } else {
        List(state.diceMode.dieCount) { DieSlot(value = 1, isUsed = false) }
    }

    val statusBlock: @Composable (Modifier) -> Unit = { m ->
        Column(
            modifier = m,
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Prison / Hostages held compact row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Hostages held: ${hostageOwners.size}",
                    tint = if (hostageOwners.isNotEmpty()) BrassGoldBright else MutedSandText.copy(alpha = 0.6f),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "${hostageOwners.size}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (hostageOwners.isNotEmpty()) BrassGoldBright else MutedSandText,
                )
                hostageOwners.take(3).forEach { victimColor ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(victimColor.palette().primary)
                            .border(0.75.dp, CreamText, CircleShape),
                    )
                }
            }

            // Secondary tag pills: Home Lock, Jori x2, or Team Assist status
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasJori) {
                    MiniBadge(text = "×2", color = BrassGoldBright)
                }
                if (state.mode.isTeamMode && player.allFinished) {
                    MiniBadge(
                        text = if (player.canTransferRolls) "ASSIST" else "NEED 6",
                        color = if (player.canTransferRolls) StatusSuccess else BrassGold,
                    )
                } else if (isCurrentTurn && canHumanRollHere) {
                    MiniBadge(text = "ROLL", color = BrassGoldBright)
                } else if (isAssistTarget) {
                    MiniBadge(text = "HELPED", color = pal.light)
                }
            }
        }
    }

    val diceBlock: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            diceSlotsToShow.forEachIndexed { idx, slot ->
                val isSelectedDie = isCurrentTurn &&
                    state.phase == TurnPhase.MOVING &&
                    !slot.isUsed &&
                    idx == state.selectedDieIndex
                val showUsed = isCurrentTurn && state.phase == TurnPhase.MOVING && slot.isUsed

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WoodenDiceButton(
                        value = slot.value,
                        isRolling = isRollingHere,
                        isEnabled = canHumanRollHere || (canHumanSelectDieHere && !slot.isUsed),
                        isSelected = isSelectedDie,
                        isUsed = showUsed,
                        tiltDirection = if (idx == 0) 1f else -1f,
                        accentColor = pal.primary,
                        onClick = {
                            if (canHumanRollHere) onRollDice()
                            else if (canHumanSelectDieHere) onDieSelected(idx)
                        },
                        dieSize = if (isTwoDice) 30.dp else 40.dp,
                        framePadding = if (isTwoDice) 3.dp else 4.dp,
                        tag = if (isCurrentTurn) {
                            if (isTwoDice) "dice_roll_button_$idx" else "dice_roll_button"
                        } else {
                            "inactive_dice_${player.color.name.lowercase()}_$idx"
                        },
                    )
                    if (isTwoDice && isCurrentTurn) {
                        Text(
                            text = when {
                                state.phase == TurnPhase.ROLLING -> "[?]"
                                showUsed -> "[${slot.value}✓]"
                                isSelectedDie -> "[${slot.value}]"
                                else -> "[${slot.value}]"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    showUsed -> MutedSandText.copy(alpha = 0.45f)
                                    isSelectedDie -> BrassGoldBright
                                    else -> CreamText
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    Surface(
        color = if (isCurrentTurn) WalnutElevated else WalnutSurface.copy(alpha = 0.72f),
        shape = cardShape,
        modifier = modifier
            .then(
                if (isCurrentTurn) {
                    Modifier.shadow(
                        elevation = (6 + 6 * glowPulse).dp,
                        shape = cardShape,
                        ambientColor = BrassGoldBright,
                        spotColor = pal.primary,
                    )
                } else Modifier
            )
            .alpha(if (isCurrentTurn || isAssistTarget) 1f else 0.58f)
            .border(
                width = if (isCurrentTurn) 2.dp else 1.dp,
                color = borderColor,
                shape = cardShape,
            )
            .testTag("hud_player_${player.color.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Header row: Player crest + name + Home Lock/Open & 0/4 progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(pal.primary)
                            .border(1.dp, BrassGoldBright, CircleShape),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = buildString {
                            append(player.displayLabel)
                            if (player.isAi) append(" AI")
                            else if (isHotspotMatch && player.color == hotspotLocalColor) append(" (You)")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isCurrentTurn) BrassGoldBright else CreamText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Home stretch lock/unlock indicator + finished count
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (player.hasKilled) StatusSuccess.copy(alpha = 0.2f) else StatusDanger.copy(alpha = 0.16f)
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = if (player.hasKilled) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = if (player.hasKilled) "Home unlocked" else "Home locked",
                        tint = if (player.hasKilled) StatusSuccess else BrassGoldBright,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "${player.finishedCount}/4",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = CreamText,
                    )
                }
            }

            // Content row: Dice & Prison status mirrored neatly for left vs right corners!
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!alignEnd) {
                    diceBlock()
                    Spacer(Modifier.width(6.dp))
                    statusBlock(Modifier.weight(1f))
                } else {
                    statusBlock(Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    diceBlock()
                }
            }
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.22f))
            .border(0.6.dp, color.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * Slim bottom status & contextual rule actions strip (Rescue Hostage / Split Jori / Pass).
 * Dice live exclusively inside each player's corner card.
 */
@Composable
private fun TurnStatusAndActionsStrip(
    state: GameState,
    canHumanAct: Boolean,
    rescueOptions: List<MoveOption.RescueHostage>,
    onRescueClicked: () -> Unit,
    onSplitJori: (String) -> Unit,
    onMakeJori: (JoriOffer) -> Unit,
    onPassBlockedTurn: () -> Unit,
) {
    val activeColor = state.currentTurnColor
    val pal = activeColor.palette()
    val showRescue = rescueOptions.isNotEmpty() && canHumanAct && state.phase == TurnPhase.MOVING
    val showSplit = canHumanAct &&
        (state.phase == TurnPhase.ROLL || state.phase == TurnPhase.MOVING) &&
        state.splittableJoriIds.isNotEmpty()
    val showMakeJori = canHumanAct &&
        (state.phase == TurnPhase.ROLL || state.phase == TurnPhase.MOVING) &&
        state.formableJoriOffers.isNotEmpty() &&
        state.pendingJoriChoice == null
    val showPass = canHumanAct &&
        state.phase == TurnPhase.MOVING &&
        state.legalMoves.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = WalnutSurface.copy(alpha = 0.86f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, WalnutBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(pal.primary)
                        .border(0.8.dp, BrassGoldBright, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.lastMoveDescription,
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamText.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showRescue || showSplit || showMakeJori || showPass) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showRescue) {
                    Button(
                        onClick = onRescueClicked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = MahoganyDark,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rescue_hostage_button"),
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (rescueOptions.size > 1) "Rescue (${rescueOptions.size})" else "Rescue",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                if (showMakeJori) {
                    val firstOffer = state.formableJoriOffers.first()
                    Button(
                        onClick = { onMakeJori(firstOffer) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = MahoganyDark,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("make_jori_strip_button"),
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Make Jori",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                if (showSplit) {
                    OutlinedButton(
                        onClick = { onSplitJori(state.splittableJoriIds.first()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("split_jori_button"),
                    ) {
                        Icon(
                            Icons.Rounded.CallSplit,
                            contentDescription = null,
                            tint = BrassGoldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.split_jori),
                            color = BrassGoldBright,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                if (showPass) {
                    OutlinedButton(
                        onClick = onPassBlockedTurn,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pass_turn_button"),
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = CreamText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Pass", color = CreamText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameTopBar(
    state: GameState,
    soundEnabled: Boolean,
    isHotspotMatch: Boolean,
    voiceMuted: Boolean,
    voiceSpeakerOn: Boolean,
    onBackToMenu: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVoiceMute: () -> Unit,
    onToggleVoiceSpeaker: () -> Unit,
    onOpenRules: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            IconButton(
                onClick = onBackToMenu,
                modifier = Modifier.testTag("game_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.menu_back_cd),
                    tint = BrassGoldBright,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = if (isHotspotMatch) "Hotspot · ${state.mode.title}" else state.mode.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = BrassGoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(state.diceMode.label)
                        append(" · ")
                        append(if (state.mode.isTeamMode) "2v2 X-Jori" else "4 Royal Rules")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSandText,
                    maxLines = 1,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isHotspotMatch) {
                IconButton(
                    onClick = onToggleVoiceMute,
                    modifier = Modifier.testTag("voice_mic_toggle"),
                ) {
                    Icon(
                        imageVector = if (voiceMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (voiceMuted) "Unmute microphone" else "Mute microphone",
                        tint = if (voiceMuted) StatusDanger else StatusSuccess,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onToggleVoiceSpeaker,
                    modifier = Modifier.testTag("voice_speaker_toggle"),
                ) {
                    Icon(
                        imageVector = if (voiceSpeakerOn) Icons.Rounded.SpeakerPhone else Icons.Rounded.VolumeMute,
                        contentDescription = if (voiceSpeakerOn) "Mute voice speaker" else "Enable voice speaker",
                        tint = if (voiceSpeakerOn) BrassGoldBright else MutedSandText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(onClick = onOpenRules, modifier = Modifier.testTag("game_rules_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.rules_button_cd),
                    tint = CreamText,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onToggleSound, modifier = Modifier.testTag("game_sound_toggle")) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.sound_toggle_cd),
                    tint = if (soundEnabled) BrassGoldBright else MutedSandText,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onRestart, modifier = Modifier.testTag("game_restart_button")) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.restart_game_cd),
                    tint = CreamText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
