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
    val CardBase: Color = Color(0xFF151619)
    val RecessedTrough: Color = Color(0xFF0E0E10)
    val AccentCyan: Color = Color(0xFF5EA8B8)
    val CardRadius: Dp = 30.dp
    val TroughRadius: Dp = 20.dp
    val BottomPillH: Dp = 56.dp
    val CardPadding: Dp = 20.dp
    const val ShadowDepth: Float = 1.00f
    val DisplayWeight: FontWeight = FontWeight.ExtraLight
}
