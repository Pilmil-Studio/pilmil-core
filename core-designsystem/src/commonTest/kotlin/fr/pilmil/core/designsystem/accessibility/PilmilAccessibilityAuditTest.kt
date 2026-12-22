package fr.pilmil.core.designsystem.accessibility

import fr.pilmil.core.designsystem.PilmilColorValues
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PilmilAccessibilityAuditTest {

    @Test
    fun contrastRatioMatchesWcagReferenceBounds() {
        val maxContrast = PilmilAccessibilityRules.contrastRatio(0xFF000000L, 0xFFFFFFFFL)
        assertTrue(abs(maxContrast - 21.0) < 0.01, "Noir sur blanc attendu à 21:1, obtenu $maxContrast")

        val minContrast = PilmilAccessibilityRules.contrastRatio(
            PilmilColorValues.DarkSurface,
            PilmilColorValues.DarkSurface,
        )
        assertEquals(1.0, minContrast, 0.0001)
    }

    @Test
    fun alphaCompositingEvaluatesSemiTransparentForegroundOverBackground() {
        val fullyTransparent = PilmilAccessibilityRules.compositeArgbOver(0x00FFFFFFL, 0xFF121212L)
        assertEquals(0xFF121212L, fullyTransparent)

        val fullyOpaque = PilmilAccessibilityRules.compositeArgbOver(0xFFFFFCFAL, 0xFF121212L)
        assertEquals(0xFFFFFCFAL, fullyOpaque)

        // Blanc à 50 % sur noir absolu : contraste nettement inférieur au blanc opaque (21:1)
        val semiWhiteRatio = PilmilAccessibilityRules.contrastRatio(0x80FFFFFFL, 0xFF000000L)
        assertTrue(semiWhiteRatio > 4.5 && semiWhiteRatio < 6.0, "Ratio attendu autour de 5.3:1, obtenu $semiWhiteRatio")

        // Blanc à 25 % sur DarkSurface échoue WCAG AA texte normal
        val faintFinding = PilmilAccessibilityAudit.auditContrastPair(
            subject = "Pastille translucide",
            foregroundArgb = 0x40FFFFFFL,
            backgroundArgb = PilmilColorValues.DarkSurface,
            requirement = PilmilContrastRequirement.NORMAL_TEXT,
        )
        assertNotNull(faintFinding)
        assertEquals(PilmilFindingSeverity.BLOCKING, faintFinding.severity)
    }

    @Test
    fun referenceLightAndDarkPalettesPassMultiThemeAudit() {
        val lightReport = PilmilAccessibilityAudit.auditPalette(PilmilAccessibilityPalettes.Light)
        assertTrue(
            lightReport.isPassing,
            "La palette Pilmil Clair devrait passer : ${lightReport.findings}",
        )
        assertEquals(0, lightReport.blockingCount)

        val darkReport = PilmilAccessibilityAudit.auditPalette(PilmilAccessibilityPalettes.Dark)
        assertTrue(
            darkReport.isPassing,
            "La palette Pilmil Sombre devrait passer : ${darkReport.findings}",
        )
        assertEquals(0, darkReport.blockingCount)

        // Variante fond noir OLED (Sauve / Sommelle nuit)
        val oledPalette = PilmilAccessibilityPalettes.Dark.copy(
            name = "OLED Nuit",
            surface = PilmilColorValues.PureBlack,
        )
        assertTrue(PilmilAccessibilityAudit.auditPalette(oledPalette).isPassing)
    }

    @Test
    fun paletteAuditDetectsLowContrastConsumerRegressions() {
        val brokenDark = PilmilAccessibilityPalettes.Dark.copy(
            name = "Sombre régressif",
            success = PilmilColorValues.LifeGreen, // ~3.9:1 sur DarkSurface (< 4.5:1)
            error = PilmilColorValues.AlertCrimson, // ~3.0:1 sur DarkSurface (< 4.5:1)
            outline = 0xFF2B2B2BL, // < 3.0:1 sur DarkContainer
        )

        val report = PilmilAccessibilityAudit.auditPalette(brokenDark)
        assertFalse(report.isPassing)
        assertTrue(report.blockingCount >= 5, "Attendu au moins 5 constats bloquants, obtenu ${report.blockingCount}")
        assertTrue(report.findings.any { it.subject.contains("success") })
        assertTrue(report.findings.any { it.subject.contains("error") })
        assertTrue(report.findings.any { it.subject.contains("outline") })
    }

    @Test
    fun touchTargetAuditEnforces48DpMinimumAndExemptsDisabledOrNonInteractive() {
        assertTrue(
            PilmilAccessibilityAudit.auditTouchTarget(
                PilmilTouchTargetSpec("Bouton principal", widthDp = 48f, heightDp = 48f),
            ).isEmpty(),
        )

        val tooSmall = PilmilAccessibilityAudit.auditTouchTarget(
            PilmilTouchTargetSpec("Icône compacte", widthDp = 40f, heightDp = 36f),
        )
        assertEquals(2, tooSmall.size)
        assertTrue(tooSmall.all { it.severity == PilmilFindingSeverity.BLOCKING })

        // Élément non interactif ou désactivé exempté
        assertTrue(
            PilmilAccessibilityAudit.auditTouchTarget(
                PilmilTouchTargetSpec("Pastille décorative", widthDp = 12f, heightDp = 12f, interactive = false),
            ).isEmpty(),
        )
        assertTrue(
            PilmilAccessibilityAudit.auditTouchTarget(
                PilmilTouchTargetSpec("Action désactivée", widthDp = 32f, heightDp = 32f, enabled = false),
            ).isEmpty(),
        )
    }

    @Test
    fun headingHierarchyAuditChecksOrderAndNonEmptyLabels() {
        val valid = listOf(
            PilmilHeadingSpec("Journal", level = 1),
            PilmilHeadingSpec("Cette semaine", level = 2),
            PilmilHeadingSpec("Mardi", level = 3),
            PilmilHeadingSpec("Archives", level = 2),
        )
        assertTrue(PilmilAccessibilityAudit.auditHeadingHierarchy(valid).isEmpty())

        val broken = listOf(
            PilmilHeadingSpec("Section", level = 2),
            PilmilHeadingSpec("Sous-détail", level = 4),
            PilmilHeadingSpec("   ", level = 2),
            PilmilHeadingSpec("Hors borne", level = 7),
        )
        val findings = PilmilAccessibilityAudit.auditHeadingHierarchy(broken)
        assertTrue(findings.any { it.rule == "heading-missing-h1" })
        assertTrue(findings.any { it.rule == "heading-skipped-level" })
        assertTrue(findings.any { it.rule == "heading-empty-label" && it.severity == PilmilFindingSeverity.BLOCKING })
        assertTrue(findings.any { it.rule == "heading-invalid-level" && it.severity == PilmilFindingSeverity.BLOCKING })
    }

    @Test
    fun textContainerAuditCatchesFixedHeightAndSingleLineTruncationAtLargeFont() {
        val flexible = PilmilTextContainerSpec(
            name = "Titre de carte",
            fixedHeightDp = null,
            maxLines = Int.MAX_VALUE,
            fontScale = 2.0f,
            screenWidthDp = 320f,
        )
        assertTrue(PilmilAccessibilityAudit.auditTextContainer(flexible).isEmpty())

        val rigid = PilmilTextContainerSpec(
            name = "Bandeau figé",
            fixedHeightDp = 44f,
            maxLines = 1,
            fontScale = 2.0f,
            screenWidthDp = 320f,
        )
        val findings = PilmilAccessibilityAudit.auditTextContainer(rigid)
        assertTrue(findings.any { it.rule == "text-fixed-height" && it.severity == PilmilFindingSeverity.BLOCKING })
        assertTrue(findings.any { it.rule == "text-single-line-truncation" && it.severity == PilmilFindingSeverity.WARNING })
    }

    @Test
    fun stateContractAuditValidatesEmptyLoadingSuccessAndErrorStates() {
        val validEmpty = PilmilStateContractSpec(
            kind = PilmilUiStateKind.EMPTY,
            title = "Aucune entrée pour le moment",
            message = "Ajoutez votre première note pour commencer le suivi hors-ligne.",
            actionLabel = "Ajouter une note",
        )
        assertTrue(PilmilAccessibilityAudit.auditStateContract(validEmpty).isEmpty())

        val validError = PilmilStateContractSpec(
            kind = PilmilUiStateKind.ERROR,
            title = "Import impossible",
            message = "Le fichier sélectionné est incomplet. Choisissez une sauvegarde valide.",
            stateLabel = "Erreur",
            actionLabel = "Choisir un autre fichier",
            hasNonColorIndicator = true,
            announcesLiveRegion = true,
            isAssertive = true,
        )
        assertTrue(PilmilAccessibilityAudit.auditStateContract(validError).isEmpty())

        val brokenError = PilmilStateContractSpec(
            kind = PilmilUiStateKind.ERROR,
            title = "",
            message = "   ",
            stateLabel = "   ",
            actionLabel = "OK",
            hasNonColorIndicator = false,
            announcesLiveRegion = false,
            isAssertive = false,
        )
        val findings = PilmilAccessibilityAudit.auditStateContract(brokenError)
        assertTrue(findings.any { it.rule == "state-missing-title" })
        assertTrue(findings.any { it.rule == "state-missing-message" })
        assertTrue(findings.any { it.rule == "state-color-only" })
        assertTrue(findings.any { it.rule == "state-blank-label" })
        assertTrue(findings.any { it.rule == "state-generic-action-label" })
        assertTrue(findings.any { it.rule == "state-error-assertive-live-region" })

        val noisyEmpty = PilmilStateContractSpec(
            kind = PilmilUiStateKind.EMPTY,
            title = "Rien ici",
            message = "Ajoutez un élément.",
            announcesLiveRegion = true,
        )
        assertTrue(
            PilmilAccessibilityAudit.auditStateContract(noisyEmpty)
                .any { it.rule == "state-empty-unexpected-live-region" },
        )
    }

    @Test
    fun combineMergesMultipleReportsAndPreservesSeverityCounts() {
        val okReport = PilmilAccessibilityAudit.auditPalette(PilmilAccessibilityPalettes.Light)
        val failPair = PilmilAccessibilityAudit.auditContrastPair(
            subject = "Test échec",
            foregroundArgb = 0xFF777777L,
            backgroundArgb = 0xFF888888L,
        )
        assertNotNull(failPair)
        val combined = PilmilAccessibilityAudit.combine(
            okReport,
            PilmilAccessibilityReport(listOf(failPair)),
        )
        assertFalse(combined.isPassing)
        assertEquals(1, combined.blockingCount)
        assertEquals(0, combined.warningCount)
        assertNull(
            PilmilAccessibilityAudit.auditContrastPair(
                subject = "Noir sur papier",
                foregroundArgb = PilmilColorValues.TextInk,
                backgroundArgb = PilmilColorValues.PaperLight,
            ),
        )
    }
}
