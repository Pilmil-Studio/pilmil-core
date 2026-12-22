package fr.pilmil.core.designsystem.components

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp
import fr.pilmil.core.designsystem.accessibility.PilmilAccessibilityAudit
import fr.pilmil.core.designsystem.accessibility.PilmilTouchTargetSpec
import fr.pilmil.core.designsystem.accessibility.PilmilUiStateKind
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PilmilStateViewTest {

    @Test
    fun lightAndDarkPresetsPassAutomatedPaletteAudit() {
        val lightReport = PilmilAccessibilityAudit.auditPalette(
            PilmilStateColors.light().toThemePalette("PilmilStateColors.light"),
        )
        assertTrue(lightReport.isPassing, "Constat bloquant sur light() : ${lightReport.findings}")
        assertEquals(0, lightReport.blockingCount)

        val darkReport = PilmilAccessibilityAudit.auditPalette(
            PilmilStateColors.dark().toThemePalette("PilmilStateColors.dark"),
        )
        assertTrue(darkReport.isPassing, "Constat bloquant sur dark() : ${darkReport.findings}")
        assertEquals(0, darkReport.blockingCount)
    }

    @Test
    fun fromColorSchemeAdaptsAccentsToLightAndDarkMaterialSchemes() {
        val lightColors = PilmilStateColors.fromColorScheme(lightColorScheme())
        val darkColors = PilmilStateColors.fromColorScheme(darkColorScheme())

        // Les accents succès/attente s'adaptent automatiquement à la luminance du fond
        assertEquals(PilmilStateColors.light().accentSuccess, lightColors.accentSuccess)
        assertEquals(PilmilStateColors.light().accentLoading, lightColors.accentLoading)
        assertEquals(PilmilStateColors.dark().accentSuccess, darkColors.accentSuccess)
        assertEquals(PilmilStateColors.dark().accentLoading, darkColors.accentLoading)

        // Surface intermédiaire (luminance ~0,26 > 0,179) : choisit les accents sombres (Light)
        val midSurfaceColors = PilmilStateColors.fromColorScheme(
            lightColorScheme(surfaceContainerLow = Color(0xFF8C8C8CL)),
        )
        assertEquals(PilmilStateColors.light().accentSuccess, midSurfaceColors.accentSuccess)
        assertEquals(PilmilStateColors.light().accentLoading, midSurfaceColors.accentLoading)
    }

    @Test
    fun liveRegionPolicyMatchesEachStateUrgency() {
        assertNull(PilmilStateViewPolicy.liveRegionFor(PilmilUiStateKind.EMPTY))
        assertEquals(LiveRegionMode.Polite, PilmilStateViewPolicy.liveRegionFor(PilmilUiStateKind.LOADING))
        assertEquals(LiveRegionMode.Polite, PilmilStateViewPolicy.liveRegionFor(PilmilUiStateKind.SUCCESS))
        assertEquals(LiveRegionMode.Assertive, PilmilStateViewPolicy.liveRegionFor(PilmilUiStateKind.ERROR))
    }

    @Test
    fun loadingAnimationRespectsReducedMotionPreference() {
        assertTrue(PilmilStateViewPolicy.shouldAnimateLoading(PilmilUiStateKind.LOADING, animationsEnabled = true))
        assertFalse(PilmilStateViewPolicy.shouldAnimateLoading(PilmilUiStateKind.LOADING, animationsEnabled = false))
        assertFalse(PilmilStateViewPolicy.shouldAnimateLoading(PilmilUiStateKind.EMPTY, animationsEnabled = true))
        assertFalse(PilmilStateViewPolicy.shouldAnimateLoading(PilmilUiStateKind.SUCCESS, animationsEnabled = true))
        assertFalse(PilmilStateViewPolicy.shouldAnimateLoading(PilmilUiStateKind.ERROR, animationsEnabled = true))
    }

    @Test
    fun minimumTouchTargetPasses48DpContract() {
        assertEquals(48.dp, PilmilStateViewPolicy.MIN_TOUCH_TARGET)
        val findings = PilmilAccessibilityAudit.auditTouchTarget(
            PilmilTouchTargetSpec(
                name = "Bouton d'action PilmilStateView",
                widthDp = PilmilStateViewPolicy.MIN_TOUCH_TARGET.value,
                heightDp = PilmilStateViewPolicy.MIN_TOUCH_TARGET.value,
            ),
        )
        assertTrue(findings.isEmpty(), "Cible tactile non conforme : $findings")
    }

    @Test
    fun allFourStatesSatisfyContractAuditWhenFilledProperly() {
        val specs = listOf(
            PilmilStateViewPolicy.toContractSpec(
                kind = PilmilUiStateKind.EMPTY,
                title = "Carnet vide",
                message = "Créez une première fiche pour suivre vos observations hors-ligne.",
                actionLabel = "Créer une fiche",
            ),
            PilmilStateViewPolicy.toContractSpec(
                kind = PilmilUiStateKind.LOADING,
                title = "Préparation de la sauvegarde",
                message = "Le chiffrement local est en cours.",
                stateLabel = "Chargement",
            ),
            PilmilStateViewPolicy.toContractSpec(
                kind = PilmilUiStateKind.SUCCESS,
                title = "Sauvegarde enregistrée",
                message = "Le fichier chiffré est prêt sur l'appareil.",
                stateLabel = "Réussite",
            ),
            PilmilStateViewPolicy.toContractSpec(
                kind = PilmilUiStateKind.ERROR,
                title = "Restauration interrompue",
                message = "Vérifiez votre phrase secrète puis relancez l'import.",
                stateLabel = "Erreur",
                actionLabel = "Réessayer l'import",
            ),
        )

        specs.forEach { spec ->
            val findings = PilmilAccessibilityAudit.auditStateContract(spec)
            assertTrue(findings.isEmpty(), "Contrat échoué pour ${spec.kind} : $findings")
        }
    }
}
