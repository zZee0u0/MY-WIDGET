package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System Default"),
    LIGHT("light", "Light Mode"),
    DARK("dark", "Dark Mode");

    companion object {
        fun fromId(id: String): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

val MyWidgetShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MyWidgetTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentOption: AppAccentOption = AppAccentOption.SAGE,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentOption.darkPrimary,
            onPrimary = Color(0xFF141518),
            primaryContainer = accentOption.darkContainer,
            onPrimaryContainer = DarkStudioText,
            secondary = Color(0xFFA8D8EA),
            onSecondary = Color(0xFF14181C),
            secondaryContainer = Color(0xFF28323B),
            onSecondaryContainer = DarkStudioText,
            tertiary = Color(0xFFF5E6CC),
            onTertiary = Color(0xFF1C1814),
            background = DarkStudioBg,
            onBackground = DarkStudioText,
            surface = DarkStudioSurface,
            onSurface = DarkStudioText,
            surfaceVariant = DarkStudioSurfaceVariant,
            onSurfaceVariant = DarkStudioMuted,
            outline = Color(0xFF3A3A44),
            outlineVariant = Color(0xFF2A2A33)
        )
    } else {
        lightColorScheme(
            primary = accentOption.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = accentOption.lightContainer,
            onPrimaryContainer = StudioCharcoal,
            secondary = Color(0xFF5A7385),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE3EEF4),
            onSecondaryContainer = StudioCharcoal,
            tertiary = Color(0xFF8C6D56),
            onTertiary = Color.White,
            background = StudioCream,
            onBackground = StudioCharcoal,
            surface = StudioWarmWhite,
            onSurface = StudioCharcoal,
            surfaceVariant = StudioSurfaceVariant,
            onSurfaceVariant = StudioSlateMuted,
            outline = StudioBorderLight,
            outlineVariant = Color(0xFFECE6DC)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MyWidgetTypography,
        shapes = MyWidgetShapes,
        content = content
    )
}
