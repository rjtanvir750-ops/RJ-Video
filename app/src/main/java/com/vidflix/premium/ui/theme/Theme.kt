package com.vidflix.premium.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vidflix.premium.data.prefs.AppSettings

val RJFlixBg = Color(0xFF080312)
val RJFlixSurface = Color(0xFF140B29)
val RJFlixSurfaceVariant = Color(0xFF1F123D)
val RJFlixPurple = Color(0xFFA855F7)
val RJFlixPink = Color(0xFFEC4899)
val RJFlixCyan = Color(0xFF22D3EE)

@Composable
fun RJFlixTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val accent = Color(settings.accentHex)
    val isDark = when (settings.themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val colorScheme = when {
        !isDark -> lightColorScheme(
            primary = accent,
            secondary = RJFlixPink,
            background = Color(0xFFF8F6FC),
            surface = Color.White,
            surfaceVariant = Color(0xFFEDE7F6)
        )
        settings.themeMode == "DARK" -> darkColorScheme(
            primary = accent,
            secondary = RJFlixPink,
            background = Color(0xFF0D0D12),
            surface = Color(0xFF181820),
            surfaceVariant = Color(0xFF23232E)
        )
        else -> darkColorScheme(
            primary = accent,
            secondary = RJFlixPink,
            tertiary = RJFlixCyan,
            background = RJFlixBg,
            surface = RJFlixSurface,
            surfaceVariant = RJFlixSurfaceVariant,
            onBackground = Color(0xFFF4F0FA),
            onSurface = Color(0xFFF4F0FA)
        )
    }

    val s = settings.fontScale.coerceIn(0.85f, 1.35f)
    val typography = Typography(
        headlineMedium = TextStyle(fontSize = (24 * s).sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = (20 * s).sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = (16 * s).sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = (15 * s).sp),
        bodyMedium = TextStyle(fontSize = (13.5 * s).sp),
        labelMedium = TextStyle(fontSize = (12 * s).sp, fontWeight = FontWeight.Medium)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}
