package fr.pilmil.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tokens de design transversaux de Pilmil Studio (Jetpack Compose).
 * Conçus pour être sobres, ergonomiques et reposants pour les yeux (OLED Black, contrastes AAA/AA).
 */
object PilmilColors {
    // Fond noir OLED absolu (Sommelle sas calme & Sauve urgence de nuit)
    val PureBlack = Color(PilmilColorValues.PureBlack)
    val DarkSurface = Color(PilmilColorValues.DarkSurface)
    val DarkContainer = Color(PilmilColorValues.DarkContainer)

    // Neutres papier (Lunaison & Sillon mode clair)
    val PaperLight = Color(PilmilColorValues.PaperLight)
    val CreamSurface = Color(PilmilColorValues.CreamSurface)
    val TextInk = Color(PilmilColorValues.TextInk)
    val TextMuted = Color(PilmilColorValues.TextMuted)

    // Accents fonctionnels
    val LifeGreen = Color(PilmilColorValues.LifeGreen)     // Sillon / Réussite
    val AlertCrimson = Color(PilmilColorValues.AlertCrimson)  // Sauve / Urgence
    val PlumPrimary = Color(PilmilColorValues.PlumPrimary)   // Lunaison
    val NightBlue = Color(PilmilColorValues.NightBlue)     // Sommelle
}

object PilmilSpacing {
    val xs = PilmilSpacingValues.xs.dp
    val sm = PilmilSpacingValues.sm.dp
    val md = PilmilSpacingValues.md.dp
    val lg = PilmilSpacingValues.lg.dp
    val xl = PilmilSpacingValues.xl.dp
}

object PilmilRadius {
    val xs = PilmilRadiusValues.xs.dp
    val sm = PilmilRadiusValues.sm.dp
    val md = PilmilRadiusValues.md.dp
    val lg = PilmilRadiusValues.lg.dp
    val xl = PilmilRadiusValues.xl.dp
}
