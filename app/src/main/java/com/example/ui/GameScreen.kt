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
import androidx.compose.foundation.BorderStroke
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

    RoyalVelvetBackground(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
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
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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
                                .width(228.dp)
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
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.RED,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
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
                                .width(228.dp)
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
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.BLUE,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                            )
                        }
                    }

                    TurnStatusAndActionsStrip(
                        state = state,
                        canHumanAct = canHumanAct,
                        onPassBlockedTurn = onPassBlockedTurn,
                    )
                }
            } else {
                // Portrait phone: Edge-to-edge board width with premium corner cards hugging tightly above & below
                Column(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxSize()
                        .padding(horizontal = 2.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.padding(horizontal = 6.dp)) {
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
                    }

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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.GREEN,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                                modifier = Modifier.weight(1f),
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.YELLOW,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Almost full-width edge-to-edge 15x15 carved wood & gold board
                        LudoBoardCanvas(
                            state = state,
                            onTokenTapped = onTokenTapped,
                            stepAnimation = stepAnimation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(
                                    elevation = 18.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    ambientColor = Color.Black,
                                    spotColor = BrassGoldDeep,
                                ),
                        )

                        Spacer(Modifier.height(6.dp))

                        // BOTTOM CORNERS: Red (bottom-left) | Blue (bottom-right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            CornerSlot(
                                state = state,
                                color = PlayerColor.RED,
                                alignEnd = false,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                                modifier = Modifier.weight(1f),
                            )
                            CornerSlot(
                                state = state,
                                color = PlayerColor.BLUE,
                                alignEnd = true,
                                glowPulse = glowPulse,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                canHumanAct = canHumanAct,
                                rescueOptions = rescueOptions,
                                onRollDice = onRollDice,
                                onDieSelected = onDieSelected,
                                onRescueSelected = onRescueSelected,
                                onSplitJori = onSplitJori,
                                onMakeJori = onMakeJori,
                                onKeepSeparate = onKeepSeparate,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Slim contextual turn status + Pass strip (Jori, Separate & Rescue live directly on corner cards!)
                    TurnStatusAndActionsStrip(
                        state = state,
                        canHumanAct = canHumanAct,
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
                    color = MahoganyDark.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 12.dp,
                    modifier = Modifier
                        .border(2.dp, accent, RoundedCornerShape(16.dp))
                        .testTag("game_toast_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = toast.message,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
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
}

@Composable
private fun CornerSlot(
    state: GameState,
    color: PlayerColor,
    alignEnd: Boolean,
    glowPulse: Float,
    isHotspotMatch: Boolean,
    hotspotLocalColor: PlayerColor?,
    canHumanAct: Boolean,
    rescueOptions: List<MoveOption.RescueHostage>,
    onRollDice: () -> Unit,
    onDieSelected: (Int) -> Unit,
    onRescueSelected: (MoveOption.RescueHostage) -> Unit,
    onSplitJori: (String) -> Unit,
    onMakeJori: (JoriOffer) -> Unit,
    onKeepSeparate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.players[color]
    if (player == null) {
        // Reserve diagonal alignment slot in 2-player / Vs AI modes
        Spacer(modifier = modifier.height(96.dp))
        return
    }
    PlayerCornerCard(
        state = state,
        player = player,
        alignEnd = alignEnd,
        glowPulse = glowPulse,
        isHotspotMatch = isHotspotMatch,
        hotspotLocalColor = hotspotLocalColor,
        canHumanAct = canHumanAct,
        rescueOptions = rescueOptions,
        onRollDice = onRollDice,
        onDieSelected = onDieSelected,
        onRescueSelected = onRescueSelected,
        onSplitJori = onSplitJori,
        onMakeJori = onMakeJori,
        onKeepSeparate = onKeepSeparate,
        modifier = modifier,
    )
}

/**
 * Ludo King / Ludo Star style corner card anchored outside each player's home yard.
 * Holds Player crest/name, Home Lock icon & finish progress, Prison (Hostages held) tray,
 * this player's own 1-die or 2-dice roller box, AND contextual action buttons
 * (Make Jori / Keep Separate / Split Jori on actor's card, Release / Return on captor's card).
 */
@Composable
private fun PlayerCornerCard(
    state: GameState,
    player: PlayerState,
    alignEnd: Boolean,
    glowPulse: Float,
    isHotspotMatch: Boolean,
    hotspotLocalColor: PlayerColor?,
    canHumanAct: Boolean,
    rescueOptions: List<MoveOption.RescueHostage>,
    onRollDice: () -> Unit,
    onDieSelected: (Int) -> Unit,
    onRescueSelected: (MoveOption.RescueHostage) -> Unit,
    onSplitJori: (String) -> Unit,
    onMakeJori: (JoriOffer) -> Unit,
    onKeepSeparate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = player.color.palette()
    val isCurrentTurn = state.currentTurnColor == player.color && state.phase != TurnPhase.GAME_OVER
    val isOwnedLocally = !isHotspotMatch || hotspotLocalColor == null || player.color == hotspotLocalColor
    val isAssistTarget = state.mode.isTeamMode &&
        state.activeMoveTokenOwner == player.color &&
        state.currentTurnColor != player.color &&
        state.phase != TurnPhase.GAME_OVER
    val isActorCard = canHumanAct &&
        state.activeMoveTokenOwner == player.color &&
        (state.phase == TurnPhase.ROLL || state.phase == TurnPhase.MOVING)

    val captorRescueOption = if (canHumanAct && state.phase == TurnPhase.MOVING) {
        rescueOptions.firstOrNull { it.captorColor == player.color }
    } else {
        null
    }
    val hasRescueHighlight = captorRescueOption != null

    val pendingJoriForCard = state.pendingJoriChoice?.takeIf {
        isActorCard && it.owner == player.color
    }
    val formableJoriForCard = if (isActorCard && pendingJoriForCard == null) {
        state.formableJoriOffers.firstOrNull { it.owner == player.color }
    } else {
        null
    }
    val splittableJoriForCard = if (isActorCard) {
        state.splittableJoriIds.firstOrNull()
    } else {
        null
    }

    val isTwoDice = state.diceMode == DiceMode.TWO_DICE
    val canHumanRollHere = isCurrentTurn && !player.isAi && isOwnedLocally && state.phase == TurnPhase.ROLL
    val canHumanSelectDieHere = isCurrentTurn && !player.isAi && isOwnedLocally && state.phase == TurnPhase.MOVING
    val isRollingHere = isCurrentTurn && state.phase == TurnPhase.ROLLING

    val cardShape = RoundedCornerShape(16.dp)
    val borderBrush = when {
        hasRescueHighlight -> Brush.linearGradient(
            listOf(
                Color(0xFF9BFFBA),
                StatusSuccess.copy(alpha = 0.85f + 0.15f * glowPulse),
                BrassGoldBright,
            ),
        )
        isCurrentTurn -> Brush.linearGradient(
            listOf(
                Color(0xFFFFF7D1),
                BrassGoldBright.copy(alpha = 0.82f + 0.18f * glowPulse),
                BrassGold,
                BrassGoldBright.copy(alpha = 0.72f + 0.28f * glowPulse),
            ),
        )
        isAssistTarget -> Brush.linearGradient(listOf(pal.light, BrassGoldBright, pal.primary))
        else -> Brush.linearGradient(
            listOf(
                BrassGoldBright.copy(alpha = 0.62f),
                BrassGold.copy(alpha = 0.42f),
                BrassGoldDeep.copy(alpha = 0.50f),
            ),
        )
    }

    val cardBgBrush = when {
        hasRescueHighlight -> Brush.verticalGradient(
            listOf(Color(0xFF1F543D).copy(alpha = 0.90f), Color(0xFF0E2C1F).copy(alpha = 0.94f)),
        )
        isCurrentTurn -> Brush.verticalGradient(
            listOf(
                Color(0xFF5D2A24).copy(alpha = 0.88f), // Warm sunlit mahogany glass top
                Color(0xFF3E191B).copy(alpha = 0.86f), // Rich translucent burgundy-mahogany
                Color(0xFF280E12).copy(alpha = 0.92f), // Deep velvety base
            ),
        )
        else -> Brush.verticalGradient(
            listOf(
                Color(0xFF472022).copy(alpha = 0.76f), // Translucent dark mahogany glass
                Color(0xFF271014).copy(alpha = 0.84f),
            ),
        )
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
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Prison / Hostages held tray with larger glossy mini-token indicators
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.30f))
                    .border(0.8.dp, BrassGold.copy(alpha = if (hostageOwners.isNotEmpty()) 0.65f else 0.25f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Hostages held: ${hostageOwners.size}",
                    tint = if (hostageOwners.isNotEmpty()) BrassGoldBright else MutedSandText.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${hostageOwners.size}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = if (hostageOwners.isNotEmpty()) BrassGoldBright else CreamText.copy(alpha = 0.88f),
                )
                hostageOwners.take(4).forEach { victimColor ->
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(victimColor.palette().light, victimColor.palette().primary, victimColor.palette().dark),
                                ),
                            )
                            .border(1.dp, Color(0xFFFFF4D6), CircleShape),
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
                if (hasRescueHighlight) {
                    MiniBadge(text = "PRISON", color = StatusSuccess)
                } else if (state.mode.isTeamMode && player.allFinished) {
                    MiniBadge(
                        text = if (player.canTransferRolls) "ASSIST" else "NEED 6",
                        color = if (player.canTransferRolls) StatusSuccess else BrassGold,
                    )
                } else if (isCurrentTurn && canHumanRollHere) {
                    MiniBadge(text = "YOUR TURN", color = BrassGoldBright)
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
                        dieSize = if (isTwoDice) 40.dp else 54.dp,
                        framePadding = if (isTwoDice) 2.5.dp else 3.dp,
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
                                else -> "[${slot.value}]"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    showUsed -> MutedSandText.copy(alpha = 0.55f)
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

    Box(
        modifier = modifier
            .then(
                when {
                    hasRescueHighlight -> Modifier.shadow(
                        elevation = (10 + 8 * glowPulse).dp,
                        shape = cardShape,
                        ambientColor = StatusSuccess,
                        spotColor = BrassGoldBright,
                    )
                    isCurrentTurn -> Modifier.shadow(
                        elevation = (10 + 8 * glowPulse).dp,
                        shape = cardShape,
                        ambientColor = BrassGoldBright,
                        spotColor = pal.light,
                    )
                    else -> Modifier.shadow(
                        elevation = 4.dp,
                        shape = cardShape,
                        ambientColor = Color.Black,
                        spotColor = Color.Black,
                    )
                },
            )
            .alpha(if (isCurrentTurn || isAssistTarget || hasRescueHighlight) 1f else 0.88f)
            .clip(cardShape)
            .background(cardBgBrush)
            // Subtle player color glow pool behind the crest/dice for rich glassmorphic royal depth
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        pal.primary.copy(alpha = if (isCurrentTurn) 0.32f else 0.16f),
                        Color.Transparent,
                    ),
                    radius = 230f,
                ),
            )
            // Crisp glassmorphic specular sheen across the upper bevel of the mahogany glass card
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isCurrentTurn) 0.16f else 0.09f),
                        Color.Transparent,
                    ),
                    endY = 95f,
                ),
            )
            .border(
                width = if (isCurrentTurn || hasRescueHighlight) 2.5.dp else 1.5.dp,
                brush = borderBrush,
                shape = cardShape,
            )
            .testTag("hud_player_${player.color.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Header row: Glowing jewel crest + bold name + metallic Home Lock/Open & 0/4 badge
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
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color.White.copy(alpha = 0.8f), pal.light, pal.primary, pal.dark),
                                ),
                            )
                            .border(1.3.dp, BrassGoldBright, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append(player.displayLabel)
                            if (player.isAi) append(" AI")
                            else if (isHotspotMatch && player.color == hotspotLocalColor) append(" (You)")
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = when {
                            hasRescueHighlight -> StatusSuccess
                            isCurrentTurn -> Color(0xFFFFE599)
                            else -> CreamText
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Home stretch lock/unlock metallic badge + finished count
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (player.hasKilled) StatusSuccess.copy(alpha = 0.28f) else StatusDanger.copy(alpha = 0.26f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (player.hasKilled) StatusSuccess.copy(alpha = 0.85f) else BrassGold.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Icon(
                        imageVector = if (player.hasKilled) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = if (player.hasKilled) "Home unlocked" else "Home locked",
                        tint = if (player.hasKilled) StatusSuccess else BrassGoldBright,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${player.finishedCount}/4",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = CreamText,
                    )
                }
            }

            // Content row: Large 3D Ivory Dice & Prison tray mirrored cleanly for left vs right corners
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

            // Hostage Rescue button directly on the CAPTOR'S corner box when active player rolls a 1!
            if (captorRescueOption != null) {
                Button(
                    onClick = { onRescueSelected(captorRescueOption) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusSuccess,
                        contentColor = MahoganyDark,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(1.8.dp, BrassGoldBright.copy(alpha = 0.7f + 0.3f * glowPulse), RoundedCornerShape(10.dp))
                        .testTag("corner_rescue_button_${player.color.name.lowercase()}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = "Release hostage back to home base",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Release / Return",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Jori / Keep Separate choice buttons directly inside the active player's corner card!
            if (pendingJoriForCard != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Button(
                        onClick = { onMakeJori(pendingJoriForCard) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGoldBright,
                            contentColor = MahoganyDark,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("corner_make_jori_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Make Jori",
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Make Jori",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onKeepSeparate,
                        border = BorderStroke(1.5.dp, BrassGold),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("corner_keep_separate_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallSplit,
                            contentDescription = "Keep Separate",
                            tint = CreamText,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Keep Separate",
                            color = CreamText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else if (formableJoriForCard != null) {
                Button(
                    onClick = { onMakeJori(formableJoriForCard) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrassGoldBright,
                        contentColor = MahoganyDark,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("corner_make_jori_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Make Jori",
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Make Jori",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        maxLines = 1,
                    )
                }
            }

            // Manual Split Jori button directly inside the active player's corner card (Safe Stops only)
            if (splittableJoriForCard != null) {
                OutlinedButton(
                    onClick = { onSplitJori(splittableJoriForCard) },
                    border = BorderStroke(1.5.dp, BrassGoldBright),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("split_jori_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallSplit,
                        contentDescription = "Split Jori",
                        tint = BrassGoldBright,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.split_jori),
                        color = BrassGoldBright,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        maxLines = 1,
                    )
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
            .background(color.copy(alpha = 0.24f))
            .border(0.8.dp, color.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * Slim bottom turn indicator strip & Pass button when blocked.
 * Dice, Jori/Separate/Split, and Hostage Release/Return live directly inside corner cards.
 */
@Composable
private fun TurnStatusAndActionsStrip(
    state: GameState,
    canHumanAct: Boolean,
    onPassBlockedTurn: () -> Unit,
) {
    val activeColor = state.currentTurnColor
    val pal = activeColor.palette()
    val showPass = canHumanAct &&
        state.phase == TurnPhase.MOVING &&
        state.legalMoves.isEmpty() &&
        state.pendingJoriChoice == null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = Color(0xFF3E191B).copy(alpha = 0.86f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = BrassGoldDeep)
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFF4C2).copy(alpha = 0.82f), BrassGoldBright.copy(alpha = 0.65f), BrassGoldDeep.copy(alpha = 0.65f)),
                    ),
                    shape = RoundedCornerShape(14.dp),
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(pal.primary)
                        .border(1.dp, BrassGoldBright, CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = state.lastMoveDescription,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = CreamText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showPass) {
            OutlinedButton(
                onClick = onPassBlockedTurn,
                border = BorderStroke(1.5.dp, BrassGoldBright),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pass_turn_button"),
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = BrassGoldBright,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Pass Turn",
                    color = CreamText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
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
                    modifier = Modifier.size(24.dp),
                )
            }
            Column {
                Text(
                    text = if (isHotspotMatch) "Hotspot · ${state.mode.title}" else state.mode.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = CreamText.copy(alpha = 0.85f),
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
                        modifier = Modifier.size(22.dp),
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
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = onOpenRules, modifier = Modifier.testTag("game_rules_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.rules_button_cd),
                    tint = CreamText,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onToggleSound, modifier = Modifier.testTag("game_sound_toggle")) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.sound_toggle_cd),
                    tint = if (soundEnabled) BrassGoldBright else MutedSandText,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onRestart, modifier = Modifier.testTag("game_restart_button")) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.restart_game_cd),
                    tint = CreamText,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
