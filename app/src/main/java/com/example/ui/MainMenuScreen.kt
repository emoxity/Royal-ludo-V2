package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import com.example.R
import com.example.game.DiceMode
import com.example.game.GameMode
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldDeep
import com.example.ui.theme.CreamText
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MahoganyMid
import com.example.ui.theme.MutedSandText
import com.example.ui.theme.WalnutBorder
import com.example.ui.theme.WalnutElevated
import com.example.ui.theme.WalnutSurface

@Composable
fun MainMenuScreen(
    selectedDiceMode: DiceMode,
    onSelectDiceMode: (DiceMode) -> Unit,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenRules: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onOpenHotspot: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPlayerNames: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MahoganyDark, MahoganyMid, MahoganyDark)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with Sound + Rules icon buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onOpenRules,
                    color = WalnutSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .border(1.dp, BrassGoldDeep.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                        .testTag("menu_rules_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = BrassGoldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.custom_rules_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = BrassGoldBright,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("menu_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Match history",
                            tint = BrassGoldBright,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenPlayerNames,
                        modifier = Modifier.testTag("menu_player_names_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Edit player names",
                            tint = BrassGoldBright,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("menu_about_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About developer",
                            tint = BrassGoldBright,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("menu_sound_toggle"),
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.sound_toggle_cd),
                            tint = if (soundEnabled) BrassGoldBright else MutedSandText,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Hero wooden royal board artwork card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(BrassGoldBright, BrassGoldDeep, BrassGold)),
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_royal_hero_1797867667226),
                    contentDescription = "Handcrafted walnut wooden Ludo board",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MahoganyDark.copy(alpha = 0.35f),
                                    MahoganyDark.copy(alpha = 0.92f),
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = "ROYAL LUDO",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp, lineHeight = 36.sp),
                        color = BrassGoldBright,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.menu_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamText.copy(alpha = 0.88f),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Dice Mode Toggle ("1 Dice" vs "2 Dice")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(24.dp).height(2.dp).background(BrassGold))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "DICE MODE",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                    color = BrassGold,
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f).height(1.dp).background(WalnutBorder))
            }

            Spacer(Modifier.height(10.dp))

            DiceModeToggle(
                selected = selectedDiceMode,
                onSelect = onSelectDiceMode,
            )

            Spacer(Modifier.height(18.dp))

            // Section header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(2.dp)
                        .background(BrassGold)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "SELECT GAME MODE",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                    color = BrassGold,
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(WalnutBorder)
                )
            }

            Spacer(Modifier.height(14.dp))

            ModeSelectionCard(
                title = stringResource(R.string.mode_ai_title),
                subtitle = stringResource(R.string.mode_ai_desc),
                badge = "SINGLE",
                icon = Icons.Rounded.SmartToy,
                accentColors = listOf(Color(0xFFC62828), Color(0xFFD49211)),
                testTag = "mode_vs_ai_card",
                onClick = { onSelectMode(GameMode.VS_AI) },
            )
            Spacer(Modifier.height(12.dp))
            ModeSelectionCard(
                title = stringResource(R.string.mode_2p_title),
                subtitle = stringResource(R.string.mode_2p_desc),
                badge = "1v1",
                icon = Icons.Rounded.People,
                accentColors = listOf(Color(0xFFC62828), Color(0xFFFAD15A)),
                testTag = "mode_2p_card",
                onClick = { onSelectMode(GameMode.TWO_PLAYER) },
            )
            Spacer(Modifier.height(12.dp))
            ModeSelectionCard(
                title = stringResource(R.string.mode_team_title),
                subtitle = stringResource(R.string.mode_team_desc),
                badge = "2v2 X-JORI",
                icon = Icons.Rounded.Handshake,
                accentColors = listOf(Color(0xFF2E7D32), Color(0xFF1565C0)),
                testTag = "mode_team_card",
                onClick = { onSelectMode(GameMode.FOUR_PLAYER_TEAM) },
            )
            Spacer(Modifier.height(12.dp))
            ModeSelectionCard(
                title = stringResource(R.string.mode_solo_title),
                subtitle = stringResource(R.string.mode_solo_desc),
                badge = "4P FFA",
                icon = Icons.Rounded.Groups,
                accentColors = listOf(Color(0xFFD49211), Color(0xFF1565C0)),
                testTag = "mode_solo_card",
                onClick = { onSelectMode(GameMode.FOUR_PLAYER_SOLO) },
            )
            Spacer(Modifier.height(12.dp))
            ModeSelectionCard(
                title = "Hotspot Multiplayer",
                subtitle = "Offline Wi-Fi · QR Code & Voice Chat",
                badge = "2P / 4P",
                icon = Icons.Rounded.Wifi,
                accentColors = listOf(Color(0xFF9E7022), Color(0xFF2E7D32)),
                testTag = "mode_hotspot_card",
                onClick = onOpenHotspot,
            )

            Spacer(Modifier.height(22.dp))

            // Compact 4 custom rule summary chips
            Text(
                text = "INCLUDED ROYAL RULES",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                color = MutedSandText,
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WalnutSurface.copy(alpha = 0.72f))
                    .border(1.dp, WalnutBorder.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenRules)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RulePreviewRow("1", "Kill to Enter Home", "Capture 1 token to unlock home stretch")
                RulePreviewRow("2", "Hostage Prison", "Roll 1 to return captive to Base (6 to enter)")
                RulePreviewRow("3", "Jori Blockade", "Optional on 8 stops · even 2,4,6 · auto-split home")
                RulePreviewRow("4", "Partner Assist", "2v2 finished player unlocks help with a 6")
            }

            Spacer(Modifier.height(16.dp))

            // Developer Credits & tappable Contact Footer
            Surface(
                color = WalnutSurface.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WalnutBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenAbout)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("menu_developer_footer"),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Developer: M. Tauqeer (Muhammad Tauqeer)",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrassGoldBright,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:03393300789")))
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call developer", tint = CreamText, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Contact: 0339-3300789",
                            style = MaterialTheme.typography.labelMedium,
                            color = CreamText.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun DiceModeToggle(
    selected: DiceMode,
    onSelect: (DiceMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalnutSurface)
            .border(1.dp, BrassGoldDeep.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DiceMode.entries.forEach { mode ->
            val isActive = selected == mode
            Surface(
                onClick = { onSelect(mode) },
                color = if (isActive) BrassGold else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag(if (mode == DiceMode.ONE_DIE) "dice_mode_1" else "dice_mode_2"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (mode == DiceMode.ONE_DIE) "1 Dice" else "2 Dice",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isActive) MahoganyDark else CreamText.copy(alpha = 0.85f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSelectionCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accentColors: List<Color>,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = WalnutElevated,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(BrassGold.copy(alpha = 0.55f), WalnutBorder)
                ),
                shape = RoundedCornerShape(18.dp),
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(accentColors))
                    .border(1.dp, BrassGoldBright.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamText,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrassGold.copy(alpha = 0.2f))
                            .border(0.75.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = BrassGoldBright,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSandText,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = BrassGold,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun RulePreviewRow(num: String, title: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(BrassGold.copy(alpha = 0.22f))
                .border(1.dp, BrassGold.copy(alpha = 0.7f), CircleShape),
        ) {
            Text(
                text = num,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = BrassGoldBright,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = CreamText,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "· $detail",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSandText,
            maxLines = 1,
        )
    }
}
