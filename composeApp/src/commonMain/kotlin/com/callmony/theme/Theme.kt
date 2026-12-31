package com.callmony.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow

/* callmony — theme tokens (light + dark), an exact mirror of the React
   Native edition's src/theme.ts palette. */

val BRAND = Color(0xFF0C0D0D)
val BRAND_DARK = Color(0xFFF4F5F5)
val INK = Color(0xFF0C0D0D)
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
    cardAlt = Color(0xFFf4f4f5),
    tile = Color(0xFFf4f4f5),
    ink = INK,
    sub = Color(0xFF5c5f60),
    faint = Color(0xFF808384),
    line = Color(0xFFe8e9e9),
    brand = BRAND,
    brandSoft = Color(0xFFe9eaea),
    onBrand = Color(0xFFffffff),
    green = Color(0xFF12805a),
    red = Color(0xFFc93a3a),
    amber = Color(0xFF96650a),
    blue = Color(0xFF3f6f8c),
    chip = Color(0xFFefefF0),
    scrim = Color(0x66000000),
    inputBg = Color(0xFFf4f4f5),
    headerBg = CANVAS,
    track = Color(0xFFdfe0e1),
)

val DARK = ThemeColors(
    mode = "dark",
    canvas = Color(0xFF101111),
    card = Color(0xFF191a1b),
    cardAlt = Color(0xFF1f2021),
    tile = Color(0xFF1b1c1d),
    ink = Color(0xFFf2f3f3),
    sub = Color(0xFFb0b3b4),
    faint = Color(0xFF8b8e8f),
    line = Color(0xFF2a2c2d),
    brand = BRAND_DARK,
    brandSoft = Color(0xFF303233),
    onBrand = Color(0xFF0c0d0d),
    green = Color(0xFF4fd19c),
    red = Color(0xFFff8a80),
    amber = Color(0xFFe6b84f),
    blue = Color(0xFF8cbbd6),
    chip = Color(0xFF27292a),
    scrim = Color(0x99000000),
    inputBg = Color(0xFF1f2021),
    headerBg = Color(0xFF101111),
    track = Color(0xFF3a3d3e),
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
