package com.tiebalite.app.core.design.theme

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
import com.tiebalite.app.core.model.ThemeMode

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

val LocalAnimationLevel = staticCompositionLocalOf { 2 }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun TiebaLiteTheme(
    themeMode: ThemeMode = ThemeMode.System,
    animationLevel: Int = 2,
    hapticsEnabled: Boolean = true,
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
