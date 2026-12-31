package com.callmony.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import callmony.composeapp.generated.resources.Res
import callmony.composeapp.generated.resources.figtree_bold
import callmony.composeapp.generated.resources.figtree_medium
import callmony.composeapp.generated.resources.figtree_regular
import callmony.composeapp.generated.resources.figtree_semibold
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.Font

/* The app's typeface: Figtree (SIL Open Font License, text in
   composeResources/files/figtree-OFL.txt), four weights. It covers Latin,
   digits and the maths signs; Ethiopic and Arabic letters fall back to the
   phone's own fonts. Resolved once per process; an environment that cannot
   read the bundled files falls back to the platform family. */

private var cached: FontFamily? = null

/** The one font family used everywhere, the calculation canvas included. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun appFontFamily(): FontFamily {
    cached?.let { return it }
    val ff = runCatching {
        FontFamily(
            Font(Res.font.figtree_regular, FontWeight.Normal),
            Font(Res.font.figtree_medium, FontWeight.Medium),
            Font(Res.font.figtree_semibold, FontWeight.SemiBold),
            Font(Res.font.figtree_bold, FontWeight.Bold),
        )
    }.getOrDefault(FontFamily.Default)
    cached = ff
    return ff
}

/** The calculation canvas shares the app font. */
@Composable
fun calcFontFamily(): FontFamily = appFontFamily()
