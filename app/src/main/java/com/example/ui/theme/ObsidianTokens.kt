package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Locked geometry, surface, and display tokens for the unified Neumorphic Obsidian widget family.
 */
@Immutable
object ObsidianTokens {
    val CardBase: Color = Color(0xFF1A1B1E)
    val RecessedTrough: Color = Color(0xFF101113)
    val RaisedControl: Color = Color(0xFF1E1F22)
    val RecessedRimHighlight: Color = Color(0x14FFFFFF)
    val GrooveDarkEdge: Color = Color(0x99000000)
    val GrooveLightRim: Color = Color(0x14FFFFFF)
    val AccentCyan: Color = Color(0xFF5EA8B8)
    val SunAmber: Color = Color(0xFFE2BE78)
    val CardRadius: Dp = 30.dp
    val TroughRadius: Dp = 20.dp
    val BottomPillH: Dp = 56.dp
    val CardPadding: Dp = 20.dp
    const val ShadowDepth: Float = 1.00f
    val DisplayWeight: FontWeight = FontWeight.ExtraLight
}
