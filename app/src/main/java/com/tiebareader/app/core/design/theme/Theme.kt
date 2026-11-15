package com.tiebareader.app.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF3F51B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E4FF),
    onPrimaryContainer = Color(0xFF101B5E),
    secondary = Color(0xFF5B6178),
    secondaryContainer = Color(0xFFE1E4F5),
    tertiary = Color(0xFFB46A35),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF0F6),
    outline = Color(0xFFC5C8D4),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB8C3FF),
    onPrimary = Color(0xFF17246C),
    primaryContainer = Color(0xFF2A3880),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFC3C7DC),
    secondaryContainer = Color(0xFF3D4258),
    tertiary = Color(0xFFF2B183),
    background = Color(0xFF121316),
    surface = Color(0xFF1A1C21),
    surfaceVariant = Color(0xFF252830),
    outline = Color(0xFF474B57),
    error = Color(0xFFF2B8B5),
)

data class SignColors(
    val ringStart: Color,
    val ringMid: Color,
    val ringEnd: Color,
    val ringTrack: Color,
    val ringGlow: Color,
    val glyphStart: Color,
    val glyphEnd: Color,
    val progressStart: Color,
    val progressEnd: Color,
    val progressTrack: Color,
    val progressHighlight: Color,
    val orbGlow: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val success: Color,
    val successSoft: Color,
)

private val LightSignColors = SignColors(
    ringStart = Color(0xFF4059D9),
    ringMid = Color(0xFF6E56E8),
    ringEnd = Color(0xFF8B5CF6),
    ringTrack = Color(0x144059D9),
    ringGlow = Color(0xFFB7C0FF),
    glyphStart = Color(0xFF4059D9),
    glyphEnd = Color(0xFF8B5CF6),
    progressStart = Color(0xFF10B981),
    progressEnd = Color(0xFF34D399),
    progressTrack = Color(0x1A10B981),
    progressHighlight = Color(0xFFA7F3D0),
    orbGlow = Color(0x1F6E56E8),
    cardTop = Color(0xFFFFFFFF),
    cardBottom = Color(0xFFF5F6FF),
    success = Color(0xFF059669),
    successSoft = Color(0xFF10B981),
)

private val DarkSignColors = SignColors(
    ringStart = Color(0xFFA5B4FC),
    ringMid = Color(0xFFC4B5FD),
    ringEnd = Color(0xFFDDD6FE),
    ringTrack = Color(0x2EA5B4FC),
    ringGlow = Color(0xFFE0E7FF),
    glyphStart = Color(0xFFC7D2FE),
    glyphEnd = Color(0xFFDDD6FE),
    progressStart = Color(0xFF34D399),
    progressEnd = Color(0xFF6EE7B7),
    progressTrack = Color(0x2934D399),
    progressHighlight = Color(0xFFA7F3D0),
    orbGlow = Color(0x148B5CF6),
    cardTop = Color(0xFF1A1C21),
    cardBottom = Color(0xFF1E2028),
    success = Color(0xFF34D399),
    successSoft = Color(0xFF6EE7B7),
)

val LocalAnimationLevel = staticCompositionLocalOf { 2 }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalSignColors = staticCompositionLocalOf { LightSignColors }
val LocalAppSettings = staticCompositionLocalOf { AppSettings() }
val LocalTabVisible = staticCompositionLocalOf { true }

@Composable
fun TiebaReaderTheme(
    themeMode: ThemeMode = ThemeMode.System,
    animationLevel: Int = 2,
    hapticsEnabled: Boolean = true,
    appSettings: AppSettings = AppSettings(),
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(
        LocalAnimationLevel provides animationLevel,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalDarkTheme provides dark,
        LocalSignColors provides if (dark) DarkSignColors else LightSignColors,
        LocalAppSettings provides appSettings,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = TiebaTypography,
            content = content,
        )
    }
}

private val TiebaTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    ),
)

object MotionTokens {
    const val FAST = 160
    const val STANDARD = 240
    const val SLOW = 360
    const val STAGGER = 35L
}
