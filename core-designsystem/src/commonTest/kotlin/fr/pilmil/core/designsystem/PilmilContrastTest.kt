package fr.pilmil.core.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PilmilContrastTest {

    @Test
    fun pureBlackAndWhiteReachMaximumContrast() {
        val ratio = PilmilContrast.contrastRatio(PilmilColorValues.PureBlack, 0xFFFFFFFFL)
        assertEquals(21.0, ratio, absoluteTolerance = 0.01)
    }

    @Test
    fun lightThemePairsMeetWcagAA() {
        val lightSurfaces = listOf(
            PilmilColorValues.PaperLight,
            PilmilColorValues.CreamSurface,
        )
        val lightForegrounds = listOf(
            PilmilColorValues.TextInk,
            PilmilColorValues.TextMuted,
            PilmilColorValues.LifeGreen,
            PilmilColorValues.AlertCrimson,
            PilmilColorValues.PlumPrimary,
            PilmilColorValues.NightBlue,
        )

        for (surface in lightSurfaces) {
            for (fg in lightForegrounds) {
                assertTrue(
                    PilmilContrast.meetsWcagAA(fg, surface),
                    "Couple clair 0x${fg.toString(16)} sur 0x${surface.toString(16)} sous WCAG AA (4,5:1)",
                )
            }
        }
    }

    @Test
    fun darkThemePairsMeetWcagAA() {
        val darkSurfaces = listOf(
            PilmilColorValues.PureBlack,
            PilmilColorValues.DarkSurface,
            PilmilColorValues.DarkContainer,
        )
        val darkForegrounds = listOf(
            PilmilColorValues.PaperLight,
            PilmilColorValues.SuccessOnDark,
            PilmilColorValues.WarningOnDark,
        )

        for (surface in darkSurfaces) {
            for (fg in darkForegrounds) {
                assertTrue(
                    PilmilContrast.meetsWcagAA(fg, surface),
                    "Couple sombre 0x${fg.toString(16)} sur 0x${surface.toString(16)} sous WCAG AA (4,5:1)",
                )
            }
        }
    }

    @Test
    fun detectsLightAccentsUsedDirectlyOnDarkSurfaceAsRegression() {
        assertFalse(
            PilmilContrast.meetsWcagAA(PilmilColorValues.LifeGreen, PilmilColorValues.DarkSurface),
            "LifeGreen sur DarkSurface est insuffisant pour du texte normal (< 4,5:1)",
        )
        assertFalse(
            PilmilContrast.meetsWcagAA(PilmilColorValues.AlertCrimson, PilmilColorValues.DarkSurface),
            "AlertCrimson sur DarkSurface est insuffisant pour du texte normal (< 4,5:1)",
        )
    }

    @Test
    fun compositedAlphaBadgesPreserveForegroundReadability() {
        val darkBadgeBg = PilmilContrast.compositeOver(
            foregroundArgb = PilmilColorValues.SuccessOnDark,
            backgroundArgb = PilmilColorValues.DarkSurface,
            alphaOverride = 0.22,
        )
        assertEquals(0xFFL, (darkBadgeBg ushr 24) and 0xFFL)
        assertTrue(
            PilmilContrast.meetsWcagAA(PilmilColorValues.SuccessOnDark, darkBadgeBg),
            "L'icône SuccessOnDark reste lisible sur la pastille composée à 22 %",
        )

        val lightBadgeBg = PilmilContrast.compositeOver(
            foregroundArgb = PilmilColorValues.LifeGreen,
            backgroundArgb = PilmilColorValues.PaperLight,
            alphaOverride = 0.22,
        )
        assertTrue(
            PilmilContrast.meetsWcagAA(PilmilColorValues.TextInk, lightBadgeBg),
            "TextInk reste lisible sur une pastille claire composée à 22 %",
        )
    }
}
