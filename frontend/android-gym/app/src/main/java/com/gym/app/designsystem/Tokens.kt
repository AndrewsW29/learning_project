package com.gym.app.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared design tokens. Source: docs/UX-UI/project/Main.dc.html. */
object GymColors {
    val Accent = Color(0xFF0A6CE0)
    val Label = Color(0xFF111114)
    val Secondary = Color(0xFF5C5C61)
    val Background = Color(0xFFF2F2F7)
    val Card = Color(0xFFFFFFFF)
    val Separator = Color(0xFFD9D9DE)

    // Bright fills: rings, bars and dots only.
    val OnTrack = Color(0xFF34C759)
    val Attention = Color(0xFFFF9F0A)
    val Safety = Color(0xFFFF453A)

    // Status text pairs (contrast at least 4.5:1).
    val OnTrackText = Color(0xFF17692F)
    val OnTrackFill = Color(0xFFE3F4E8)
    val AttentionText = Color(0xFF9A4A00)
    val AttentionFill = Color(0xFFFFF1DB)
    val SafetyText = Color(0xFFB3261E)
    val SafetyFill = Color(0xFFFDE4E2)
    val InfoText = Color(0xFF0859BB)
    val InfoFill = Color(0xFFE6F0FC)

    val Protein = Color(0xFF0A6CE0)
    val Carbs = Color(0xFFE8A200)
    val Fat = Color(0xFF1BA39C)
}

object GymRadius {
    val Card = 16.dp
    val Row = 12.dp
}

object GymTextSize {
    val LargeTitle = 34.sp
    val Title = 22.sp
    val Headline = 17.sp
    val Body = 17.sp
    val Subhead = 15.sp
    val Footnote = 13.sp
}

/** Minimum touch target on Android. */
val MinTouchTarget = 48.dp
