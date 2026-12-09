package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Balanced neutral studio palette with customizable accent support
val StudioCream = Color(0xFFFAF8F5)
val StudioWarmWhite = Color(0xFFFFFFFF)
val StudioSurfaceVariant = Color(0xFFF1EDE6)
val StudioBorderLight = Color(0xFFE3DDD3)

val StudioCharcoal = Color(0xFF1E1E22)
val StudioSlateMuted = Color(0xFF6B6A72)

val DarkStudioBg = Color(0xFF131316)
val DarkStudioSurface = Color(0xFF1C1C21)
val DarkStudioSurfaceVariant = Color(0xFF27272E)
val DarkStudioText = Color(0xFFF3F1ED)
val DarkStudioMuted = Color(0xFFA7A4AE)

// Curated app accent choices (neutral sage, baby blue, lavender, peach, pink, ink)
enum class AppAccentOption(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val lightContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color
) {
    SAGE("sage", "Sage", Color(0xFF4F7A65), Color(0xFFDCEEE4), Color(0xFF8CC4A7), Color(0xFF224234)),
    BABY_BLUE("baby_blue", "Sky Blue", Color(0xFF3E789E), Color(0xFFD9ECF8), Color(0xFF8DC5E8), Color(0xFF1E3E54)),
    LAVENDER("lavender", "Lavender", Color(0xFF6E5FA8), Color(0xFFE9E3FA), Color(0xFFB39DDB), Color(0xFF352C57)),
    PEACH("peach", "Warm Peach", Color(0xFFB8644B), Color(0xFFFAE2D8), Color(0xFFF0A790), Color(0xFF52291E)),
    BLUSH("blush", "Soft Pink", Color(0xFFAD557B), Color(0xFFF9DCE7), Color(0xFFEFA3C0), Color(0xFF4E2336)),
    INK("ink", "Graphite", Color(0xFF2D2E35), Color(0xFFE4E4E8), Color(0xFFD6D7DF), Color(0xFF383942));

    companion object {
        fun fromId(id: String): AppAccentOption = entries.firstOrNull { it.id == id } ?: SAGE
    }
}
