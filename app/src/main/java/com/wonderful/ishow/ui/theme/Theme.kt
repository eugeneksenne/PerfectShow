package com.wonderful.ishow.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.ishow.R

val CormorantDisplay = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Normal),
    Font(R.font.cormorant_garamond, FontWeight.SemiBold),
    Font(R.font.cormorant_garamond, FontWeight.Bold)
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

object AtelierColors {
    val Obsidian = Color(0xFF0E0A0F)
    val VelvetSurface = Color(0xFF17111A)
    val VelvetCard = Color(0xFF211824)
    val VelvetElevated = Color(0xFF2B2030)
    val ChampagneGold = Color(0xFFE6C6A8)
    val RoseBlush = Color(0xFFE2879B)
    val VelvetCrimson = Color(0xFFB93756)
    val IvoryText = Color(0xFFFAF6F4)
    val MutedTaupe = Color(0xFFB5A7AD)
    val HairlineStroke = Color(0xFF3A2C3E)
    val SuccessMint = Color(0xFF6CD4A8)
}

private val AtelierColorScheme = darkColorScheme(
    primary = AtelierColors.ChampagneGold,
    onPrimary = Color(0xFF23160D),
    primaryContainer = AtelierColors.VelvetElevated,
    onPrimaryContainer = AtelierColors.ChampagneGold,
    secondary = AtelierColors.RoseBlush,
    onSecondary = Color(0xFF2B0E17),
    secondaryContainer = Color(0xFF3E222E),
    onSecondaryContainer = Color(0xFFFFD9E1),
    tertiary = AtelierColors.VelvetCrimson,
    onTertiary = Color.White,
    background = AtelierColors.Obsidian,
    onBackground = AtelierColors.IvoryText,
    surface = AtelierColors.VelvetSurface,
    onSurface = AtelierColors.IvoryText,
    surfaceVariant = AtelierColors.VelvetCard,
    onSurfaceVariant = AtelierColors.MutedTaupe,
    outline = AtelierColors.HairlineStroke
)

val AtelierTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = CormorantDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = CormorantDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = CormorantDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

val AtelierShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PerfectShowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtelierColorScheme,
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content
    )
}
