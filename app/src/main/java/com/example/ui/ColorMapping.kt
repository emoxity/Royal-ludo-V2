package com.example.ui

import androidx.compose.ui.graphics.Color
import com.example.game.PlayerColor
import com.example.ui.theme.AmberYellow
import com.example.ui.theme.AmberYellowDark
import com.example.ui.theme.AmberYellowLight
import com.example.ui.theme.AmberYellowTint
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldGreenDark
import com.example.ui.theme.EmeraldGreenLight
import com.example.ui.theme.EmeraldGreenTint
import com.example.ui.theme.RubyRed
import com.example.ui.theme.RubyRedDark
import com.example.ui.theme.RubyRedLight
import com.example.ui.theme.RubyRedTint
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.SapphireBlueDark
import com.example.ui.theme.SapphireBlueLight
import com.example.ui.theme.SapphireBlueTint

data class PlayerPalette(
    val primary: Color,
    val light: Color,
    val dark: Color,
    val tint: Color,
)

fun PlayerColor.palette(): PlayerPalette = when (this) {
    PlayerColor.RED -> PlayerPalette(RubyRed, RubyRedLight, RubyRedDark, RubyRedTint)
    PlayerColor.GREEN -> PlayerPalette(EmeraldGreen, EmeraldGreenLight, EmeraldGreenDark, EmeraldGreenTint)
    PlayerColor.YELLOW -> PlayerPalette(AmberYellow, AmberYellowLight, AmberYellowDark, AmberYellowTint)
    PlayerColor.BLUE -> PlayerPalette(SapphireBlue, SapphireBlueLight, SapphireBlueDark, SapphireBlueTint)
}
