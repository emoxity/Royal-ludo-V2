package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.AppRoute
import com.example.game.LudoViewModel
import com.example.game.RoyalPrefs
import com.example.ui.AboutDeveloperDialog
import com.example.ui.GameScreen
import com.example.ui.HotspotHomeScreen
import com.example.ui.HotspotHostLobbyScreen
import com.example.ui.HotspotJoinScreen
import com.example.ui.MainMenuScreen
import com.example.ui.MatchHistoryScreen
import com.example.ui.PlayerNamesDialog
import com.example.ui.RulesDialog
import com.example.ui.theme.RoyalLudoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            RoyalLudoTheme {
                val context = LocalContext.current
                val vm: LudoViewModel = viewModel()
                val route by vm.route.collectAsStateWithLifecycle()
                val selectedDiceMode by vm.selectedDiceMode.collectAsStateWithLifecycle()
                val soundEnabled by vm.soundEnabled.collectAsStateWithLifecycle()
                val showRules by vm.showRulesDialog.collectAsStateWithLifecycle()
                val showAbout by vm.showAboutDialog.collectAsStateWithLifecycle()
                val playerNames by vm.playerNames.collectAsStateWithLifecycle()
                val matchHistory by vm.matchHistory.collectAsStateWithLifecycle()
                val gameState by vm.gameState.collectAsStateWithLifecycle()
                val stepAnimation by vm.stepAnimation.collectAsStateWithLifecycle()
                val hotspotState by vm.hotspotState.collectAsStateWithLifecycle()
                val isHotspotMatch by vm.isHotspotMatch.collectAsStateWithLifecycle()
                val hotspotLocalColor by vm.hotspotLocalColor.collectAsStateWithLifecycle()
                val voiceMuted by vm.voiceMuted.collectAsStateWithLifecycle()
                val voiceSpeakerOn by vm.voiceSpeakerOn.collectAsStateWithLifecycle()

                var showPlayerNamesDialog by remember { mutableStateOf(false) }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    vm.updateMicPermission(granted)
                    if (granted) {
                        vm.toggleVoiceMute()
                    }
                }

                LaunchedEffect(Unit) {
                    vm.attachContext(context)
                    vm.attachPrefs(RoyalPrefs(context))
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    vm.updateMicPermission(granted)
                }

                Crossfade(
                    targetState = route,
                    animationSpec = tween(260),
                    label = "screen_switch",
                ) { currentRoute ->
                    when (currentRoute) {
                        AppRoute.MENU -> {
                            MainMenuScreen(
                                selectedDiceMode = selectedDiceMode,
                                onSelectDiceMode = vm::selectDiceMode,
                                soundEnabled = soundEnabled,
                                onToggleSound = vm::toggleSound,
                                onOpenRules = { vm.openRules(true) },
                                onSelectMode = vm::startGame,
                                onOpenHotspot = vm::openHotspotHome,
                                onOpenHistory = vm::openHistory,
                                onOpenPlayerNames = { showPlayerNamesDialog = true },
                                onOpenAbout = { vm.openAbout(true) },
                            )
                        }
                        AppRoute.HISTORY -> {
                            MatchHistoryScreen(
                                entries = matchHistory,
                                onClearHistory = vm::clearMatchHistory,
                                onBack = vm::returnToMenu,
                            )
                        }
                        AppRoute.HOTSPOT_HOME -> {
                            HotspotHomeScreen(
                                localName = hotspotState.localName,
                                onNameChange = vm::setPlayerName,
                                onCreateRoom = vm::openCreateHotspotRoom,
                                onJoinRoom = vm::openJoinHotspotRoom,
                                onBack = vm::leaveHotspotToMenu,
                            )
                        }
                        AppRoute.HOTSPOT_HOST -> {
                            HotspotHostLobbyScreen(
                                state = hotspotState,
                                onSettingsChanged = vm::updateHostLobbySettings,
                                onStartMatch = vm::startHotspotMatch,
                                onLeave = vm::leaveHotspotToMenu,
                            )
                        }
                        AppRoute.HOTSPOT_JOIN -> {
                            HotspotJoinScreen(
                                state = hotspotState,
                                onStartDiscovery = vm::startHotspotDiscovery,
                                onStopDiscovery = vm::stopHotspotDiscovery,
                                onJoinNearbyRoom = vm::joinNearbyRoom,
                                onJoinFromQr = vm::joinHotspotFromQr,
                                onClearError = vm::clearHotspotError,
                                onLeave = vm::leaveHotspotToMenu,
                            )
                        }
                        AppRoute.GAME -> {
                            GameScreen(
                                state = gameState,
                                soundEnabled = soundEnabled,
                                onBackToMenu = vm::returnToMenu,
                                onRestart = vm::restartMatch,
                                onToggleSound = vm::toggleSound,
                                onOpenRules = { vm.openRules(true) },
                                onRollDice = vm::rollDice,
                                onDieSelected = vm::onDieSelected,
                                onTokenTapped = vm::onTokenTapped,
                                onRescueSelected = vm::onRescueSelected,
                                onOpenRescuePicker = vm::openRescuePicker,
                                onSplitJori = vm::onSplitJoriClicked,
                                onPassBlockedTurn = vm::onPassBlockedTurn,
                                onDismissToast = vm::dismissToast,
                                stepAnimation = stepAnimation,
                                isHotspotMatch = isHotspotMatch,
                                hotspotLocalColor = hotspotLocalColor,
                                voiceMuted = voiceMuted,
                                voiceSpeakerOn = voiceSpeakerOn,
                                onToggleVoiceMute = {
                                    val handled = vm.toggleVoiceMute()
                                    if (!handled) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onToggleVoiceSpeaker = vm::toggleVoiceSpeaker,
                                onMakeJori = vm::onMakeJoriChosen,
                                onKeepSeparate = vm::onKeepSeparateChosen,
                            )
                        }
                    }
                }

                if (showRules) {
                    RulesDialog(onDismiss = { vm.openRules(false) })
                }

                if (showPlayerNamesDialog) {
                    PlayerNamesDialog(
                        currentNames = playerNames,
                        onSave = { updated ->
                            updated.forEach { (color, name) -> vm.updatePlayerName(color, name) }
                        },
                        onDismiss = { showPlayerNamesDialog = false },
                    )
                }

                if (showAbout) {
                    AboutDeveloperDialog(onDismiss = { vm.openAbout(false) })
                }
            }
        }
    }
}
