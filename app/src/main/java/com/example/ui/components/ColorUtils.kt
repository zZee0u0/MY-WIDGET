package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

object ColorUtils {

    fun parseHex(input: String): Long? {
        val cleaned = input.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
            8 -> cleaned.toLongOrNull(16)
            else -> null
        }
    }

    fun toHexString(argb: Long, includeAlpha: Boolean = true): String {
        val c = argb.toInt()
        val a = AndroidColor.alpha(c)
        val r = AndroidColor.red(c)
        val g = AndroidColor.green(c)
        val b = AndroidColor.blue(c)
        return if (includeAlpha && a < 255) {
            String.format("#%02X%02X%02X%02X", a, r, g, b)
        } else {
            String.format("#%02X%02X%02X", r, g, b)
        }
    }

    fun toHsva(argb: Long): FloatArray {
        val c = argb.toInt()
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c), hsv)
        val alpha = AndroidColor.alpha(c) / 255f
        return floatArrayOf(hsv[0], hsv[1], hsv[2], alpha)
    }

    fun fromHsva(hue: Float, sat: Float, value: Float, alpha: Float): Long {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        val rgb = AndroidColor.HSVToColor(a, floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
        return rgb.toLong() and 0xFFFFFFFFL
    }

    fun fromRgba(r: Int, g: Int, b: Int, a: Int): Long {
        val argb = AndroidColor.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        return argb.toLong() and 0xFFFFFFFFL
    }

    fun composeColor(argb: Long): Color = Color(argb)

    data class MoodPresetGroup(val name: String, val colors: List<Long>)

    val moodPresets = listOf(
        MoodPresetGroup("Neutrals & Cream", listOf(0xFFFFFFFF, 0xFFFAF8F5, 0xFFF5E6CC, 0xFFE8DFD1, 0xFF8C7A6B, 0xFF202020)),
        MoodPresetGroup("Sage & Mint", listOf(0xFFE9F3EC, 0xFFC5E1CE, 0xFF9AC5AE, 0xFF4F7A65, 0xFF2C4A3B, 0xFFB8E2DC)),
        MoodPresetGroup("Sky & Navy", listOf(0xFFE3F2FA, 0xFFA8D8EA, 0xFF6DAEDB, 0xFF3A608F, 0xFF1B2B44, 0xFF101828)),
        MoodPresetGroup("Lavender & Lilac", listOf(0xFFF0ECFA, 0xFFD5C8F2, 0xFFB39DDB, 0xFF7D66B8, 0xFF4A3778, 0xFF281F44)),
        MoodPresetGroup("Peach & Terracotta", listOf(0xFFFCE9DF, 0xFFF7C9B6, 0xFFEE9E7E, 0xFFC86D51, 0xFF7D4532, 0xFF4A2A1E)),
        MoodPresetGroup("Blush & Rose", listOf(0xFFFCE6EE, 0xFFF8BBD0, 0xFFFF69B4, 0xFFD84B8B, 0xFF8E2A5B, 0xFF44182E))
    )
}
