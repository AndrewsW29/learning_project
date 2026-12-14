package com.bank.mobile.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tokens from config/ux-ui/assets/tokens.css and design-system.md (single source for web, iOS, Android). */
object Tokens {
    val Surface = Color(0xFFFFFFFF); val SurfaceDark = Color(0xFF0F172A)
    val SurfaceAlt = Color(0xFFF1F5F9); val SurfaceAltDark = Color(0xFF1E293B)
    val Text = Color(0xFF0F172A); val TextDark = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF475569); val TextMutedDark = Color(0xFFCBD5E1)
    val Accent = Color(0xFF1D4ED8); val AccentDark = Color(0xFF73A0FF)
    val Border = Color(0xFFCBD5E1); val BorderDark = Color(0xFF334155)
    val Success = Color(0xFF15803D); val SuccessDark = Color(0xFF4ADE80)
    val Danger = Color(0xFFB91C1C); val DangerDark = Color(0xFFF87171)
    val Control = 10.dp; val Card = 16.dp
}

@Composable
fun successColor(): Color = if (isSystemInDarkTheme()) Tokens.SuccessDark else Tokens.Success

private val LightScheme = lightColorScheme(
    primary = Tokens.Accent, onPrimary = Color.White,
    background = Tokens.Surface, onBackground = Tokens.Text,
    surface = Tokens.Surface, onSurface = Tokens.Text,
    surfaceVariant = Tokens.SurfaceAlt, onSurfaceVariant = Tokens.TextMuted,
    outline = Tokens.Border, error = Tokens.Danger, onError = Color.White,
)
private val DarkScheme = darkColorScheme(
    primary = Tokens.AccentDark, onPrimary = Tokens.SurfaceDark,
    background = Tokens.SurfaceDark, onBackground = Tokens.TextDark,
    surface = Tokens.SurfaceDark, onSurface = Tokens.TextDark,
    surfaceVariant = Tokens.SurfaceAltDark, onSurfaceVariant = Tokens.TextMutedDark,
    outline = Tokens.BorderDark, error = Tokens.DangerDark, onError = Tokens.SurfaceDark,
)

private val BankTypography = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
)

private val BankShapes = Shapes(
    small = RoundedCornerShape(Tokens.Control),
    medium = RoundedCornerShape(Tokens.Control),
    large = RoundedCornerShape(Tokens.Card),
)

@Composable
fun BankTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = BankTypography,
        shapes = BankShapes,
        content = content,
    )
}
