package com.doidoi.reptilelog.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFFF2F3F5)
    val Card = Color.White
    val CardBorder = Color(0xFFE6E8EB)
    val Navy = Color(0xFF2F4A66)
    val TextPrimary = Color(0xFF1C1C1E)
    val TextSecondary = Color(0xFF8E8E93)
    val Green = Color(0xFF34C759)
    val HeroTint = Color(0xFFE3F5E6)
    val FeedTint = Color(0xFFFFF4D6)
    val FeedAccent = Color(0xFFF2994A)
    val ClimateTint = Color(0xFFE3F0FF)
    val ClimateAccent = Color(0xFF3B82F6)
    val PetTint = Color(0xFFFDE7EF)
    val PetAccent = Color(0xFFE0608A)
    val ShedTint = Color(0xFFEDE7FF)
    val ShedAccent = Color(0xFF7C5CD6)
    val Danger = Color(0xFFE5484D)
    val Gecko = Color(0xFFF5B83D)
    val GeckoSpot = Color(0xFF6B4A2B)
    val GeckoOrange = Color(0xFFEE8A35)
    val GeckoBrown = Color(0xFF5A2E1E)
    val Cream = Color(0xFFFFF6EC)
    val CreamDeep = Color(0xFFFFE3C4)
}

private val colors = lightColorScheme(
    primary = Palette.Navy,
    onPrimary = Color.White,
    secondary = Palette.Green,
    background = Palette.Background,
    surface = Palette.Card,
    onBackground = Palette.TextPrimary,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Color(0xFFEDEEF1),
    onSurfaceVariant = Palette.TextSecondary,
    error = Palette.Danger,
)

private val typography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun DoidoiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
