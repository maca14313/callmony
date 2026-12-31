package com.callmony.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow

/* callmony — theme tokens (light + dark), an exact mirror of the React
   Native edition's src/theme.ts palette. */

val BRAND = Color(0xFF0B806A)
val BRAND_DARK = Color(0xFF3ccfb0)
val INK = Color(0xFF14201e)
val CANVAS = Color(0xFFffffff)

data class ThemeColors(
    val mode: String, // "light" | "dark"
    val canvas: Color,
    val card: Color,
    val cardAlt: Color,
    /** Borderless cards: a soft fill is what sets them off the canvas. */
    val tile: Color,
    val ink: Color,
    val sub: Color,
    val faint: Color,
    val line: Color,
    val brand: Color,
    val brandSoft: Color,
    val onBrand: Color,
    val green: Color,
    val red: Color,
    val amber: Color,
    val blue: Color,
    val chip: Color,
    val scrim: Color,
    val inputBg: Color,
    val headerBg: Color,
    /** Switch track / progress rail while off. */
    val track: Color,
)

val LIGHT = ThemeColors(
    mode = "light",
    canvas = CANVAS,
    card = Color(0xFFffffff),
    cardAlt = Color(0xFFf5f6f6),
    tile = Color(0xFFf4f6f6),
    ink = INK,
    sub = Color(0xFF5b6765),
    faint = Color(0xFF7d8987),
    line = Color(0xFFe8ebea),
    brand = BRAND,
    brandSoft = Color(0xFFe8f4f1),
    onBrand = Color(0xFFffffff),
    green = Color(0xFF12805a),
    red = Color(0xFFc93a3a),
    amber = Color(0xFF96650a),
    blue = Color(0xFF3f6f8c),
    chip = Color(0xFFf3f5f4),
    scrim = Color(0x66000000),
    inputBg = Color(0xFFf5f6f6),
    headerBg = CANVAS,
    track = Color(0xFFe1e5e4),
)

val DARK = ThemeColors(
    mode = "dark",
    canvas = Color(0xFF101413),
    card = Color(0xFF181e1d),
    cardAlt = Color(0xFF1e2524),
    tile = Color(0xFF1a201f),
    ink = Color(0xFFeef3f2),
    sub = Color(0xFFa9b6b3),
    faint = Color(0xFF84918e),
    line = Color(0xFF28302f),
    brand = BRAND_DARK,
    brandSoft = Color(0xFF173a33),
    onBrand = Color(0xFF06201a),
    green = Color(0xFF4fd19c),
    red = Color(0xFFff8a80),
    amber = Color(0xFFe6b84f),
    blue = Color(0xFF8cbbd6),
    chip = Color(0xFF202826),
    scrim = Color(0x99000000),
    inputBg = Color(0xFF1e2524),
    headerBg = Color(0xFF101413),
    track = Color(0xFF36403e),
)

/** The OS color scheme, observed reactively (0 = unspecified/light, 1 = dark). */
val osDark = MutableStateFlow(false)

/** Resolve theme from the user setting ("auto" follows the OS). */
fun resolveTheme(setting: String): ThemeColors {
    val dark = setting == "dark" || (setting == "auto" && osDark.value)
    return if (dark) DARK else LIGHT
}

@Composable
fun themeColors(setting: String): ThemeColors = resolveTheme(setting)

/* type scales — nothing smaller than 13 (readability requirement) */
object F {
    const val hero = 30
    const val title = 22
    const val h2 = 18
    const val body = 16
    const val small = 14
    const val tiny = 13 // absolute minimum
    const val keypad = 30
}
