package com.qingke.timetable.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.ThemeMode

data class CourseSwatch(
    val name: String,
    val lightBg: Color,
    val lightAccent: Color,
    val lightText: Color,
    val darkBg: Color,
    val darkAccent: Color,
    val darkText: Color
)

/**
 * Curated 10-shade pastel/Morandi course palette inspired by Amie & Apple Calendar
 * references in 21ar/open-ui, calibrated for clear contrast in both light and dark modes.
 */
object CoursePalette {
    val swatches = listOf(
        CourseSwatch(
            name = "珊瑚粉",
            lightBg = Color(0xFFFFEFEF), lightAccent = Color(0xFFFF5A5F), lightText = Color(0xFF7A1C21),
            darkBg = Color(0xFF3A2024), darkAccent = Color(0xFFFF7A7E), darkText = Color(0xFFFFD8D9)
        ),
        CourseSwatch(
            name = "晴空蓝",
            lightBg = Color(0xFFEBF3FF), lightAccent = Color(0xFF2B76F6), lightText = Color(0xFF143C80),
            darkBg = Color(0xFF1D2C44), darkAccent = Color(0xFF69A1FF), darkText = Color(0xFFD6E6FF)
        ),
        CourseSwatch(
            name = "森系绿",
            lightBg = Color(0xFFEAF8EF), lightAccent = Color(0xFF25A85C), lightText = Color(0xFF14522E),
            darkBg = Color(0xFF1A3526), darkAccent = Color(0xFF56D48A), darkText = Color(0xFFD2F5DF)
        ),
        CourseSwatch(
            name = "薰衣草",
            lightBg = Color(0xFFF3EEFF), lightAccent = Color(0xFF7C4DFF), lightText = Color(0xFF3F1D8A),
            darkBg = Color(0xFF2D2245), darkAccent = Color(0xFFA98AFF), darkText = Color(0xFFE6DCFF)
        ),
        CourseSwatch(
            name = "暖杏橙",
            lightBg = Color(0xFFFFF3E6), lightAccent = Color(0xFFF28B24), lightText = Color(0xFF7B4007),
            darkBg = Color(0xFF3E2A19), darkAccent = Color(0xFFFFAE5C), darkText = Color(0xFFFFE5CC)
        ),
        CourseSwatch(
            name = "海盐青",
            lightBg = Color(0xFFE7F8FA), lightAccent = Color(0xFF0E9AA7), lightText = Color(0xFF0D4E55),
            darkBg = Color(0xFF17353A), darkAccent = Color(0xFF47C7D4), darkText = Color(0xFFCFF4F8)
        ),
        CourseSwatch(
            name = "莓果玫",
            lightBg = Color(0xFFFCEBF4), lightAccent = Color(0xFFD93B8A), lightText = Color(0xFF6F1644),
            darkBg = Color(0xFF3C1E30), darkAccent = Color(0xFFF473B2), darkText = Color(0xFFFFD8EB)
        ),
        CourseSwatch(
            name = "琥珀黄",
            lightBg = Color(0xFFFFF8E1), lightAccent = Color(0xFFD89600), lightText = Color(0xFF6A4900),
            darkBg = Color(0xFF3A3118), darkAccent = Color(0xFFF5C542), darkText = Color(0xFFFFF0C2)
        ),
        CourseSwatch(
            name = "靛青灰",
            lightBg = Color(0xFFEEF1F8), lightAccent = Color(0xFF4E6294), lightText = Color(0xFF253252),
            darkBg = Color(0xFF242938), darkAccent = Color(0xFF8A9EC9), darkText = Color(0xFFDCE3F5)
        ),
        CourseSwatch(
            name = "赤陶棕",
            lightBg = Color(0xFFF9EFEA), lightAccent = Color(0xFFB86343), lightText = Color(0xFF5D2D1B),
            darkBg = Color(0xFF38261F), darkAccent = Color(0xFFDF8E6F), darkText = Color(0xFFF7DFD5)
        )
    )

    fun swatchAt(index: Int): CourseSwatch = swatches[Math.floorMod(index, swatches.size)]
}

data class QingKeExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val cardSurface: Color,
    val dockSurface: Color,
    val subtleBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCoral: Color,
    val accentBlue: Color,
    val todayHighlight: Color,
    val gridLine: Color
)

private val LightExtended = QingKeExtendedColors(
    isDark = false,
    canvas = Color(0xFFF6F7FA),        // Crisp Linear light neutral canvas
    cardSurface = Color(0xFFFFFFFF),
    dockSurface = Color(0xF5FFFFFF),
    subtleBorder = Color(0xFFE5E7EE),
    textPrimary = Color(0xFF111318),
    textSecondary = Color(0xFF525866),
    textMuted = Color(0xFF8A909E),
    accentCoral = Color(0xFF5E6AD2),   // Signature Linear Indigo accent (restrained & crisp)
    accentBlue = Color(0xFF3B82F6),
    todayHighlight = Color(0xFFEEF0FC),
    gridLine = Color(0xFFE9ECF2)
)

private val DarkExtended = QingKeExtendedColors(
    isDark = true,
    canvas = Color(0xFF09090C),        // Deep obsidian black for RonDesignLab / Plaud high-contrast focus
    cardSurface = Color(0xFF141419),   // Elevated matte charcoal surface
    dockSurface = Color(0xF418181E),
    subtleBorder = Color(0xFF26262F),  // Crisp 1px obsidian hairline border
    textPrimary = Color(0xFFF6F7FA),
    textSecondary = Color(0xFFA2A7B3),
    textMuted = Color(0xFF6B707D),
    accentCoral = Color(0xFF818CF8),   // Luminous Indigo accent for dark canvas
    accentBlue = Color(0xFF60A5FA),
    todayHighlight = Color(0xFF1C1E33),
    gridLine = Color(0xFF1D1D24)
)

val LocalQingKeColors = staticCompositionLocalOf { LightExtended }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF111318),
    onPrimary = Color.White,
    secondary = Color(0xFF5E6AD2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF111318),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF3B82F6),
    background = LightExtended.canvas,
    onBackground = LightExtended.textPrimary,
    surface = LightExtended.cardSurface,
    onSurface = LightExtended.textPrimary,
    surfaceVariant = Color(0xFFF0F1F5),
    onSurfaceVariant = LightExtended.textSecondary,
    outline = LightExtended.subtleBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF5F5F7),
    onPrimary = Color(0xFF0C0C0F),
    secondary = Color(0xFF7B86EA),
    onSecondary = Color(0xFF0C0C0F),
    secondaryContainer = Color(0xFF2B2D42),
    onSecondaryContainer = Color(0xFFF5F5F7),
    tertiary = Color(0xFF60A5FA),
    background = DarkExtended.canvas,
    onBackground = DarkExtended.textPrimary,
    surface = DarkExtended.cardSurface,
    onSurface = DarkExtended.textPrimary,
    surfaceVariant = Color(0xFF202026),
    onSurfaceVariant = DarkExtended.textSecondary,
    outline = DarkExtended.subtleBorder
)

private val QingKeTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun QingKeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val extended = if (isDark) DarkExtended else LightExtended
    val scheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalQingKeColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QingKeTypography,
            content = content
        )
    }
}
