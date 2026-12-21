package fr.pilmil.core.designsystem.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import fr.pilmil.core.designsystem.PilmilColors
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PilmilSwipeableCardTest {

    private fun linearChannel(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun relativeLuminance(color: Color): Float =
        0.2126f * linearChannel(color.red) +
            0.7152f * linearChannel(color.green) +
            0.0722f * linearChannel(color.blue)

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val lighter = max(la, lb)
        val darker = min(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun disabledCardExposesNoCustomActions() {
        val actions = buildSwipeAccessibilityActions(
            enabled = false,
            onSwipeRight = {},
            swipeRightLabel = "Valider",
            onSwipeLeft = {},
            swipeLeftLabel = "Archiver",
        )
        assertTrue(actions.isEmpty())
    }

    @Test
    fun enabledCardExposesOnlyLabeledCustomActions() {
        var rightCount = 0
        val actions = buildSwipeAccessibilityActions(
            enabled = true,
            onSwipeRight = { rightCount++ },
            swipeRightLabel = "Valider",
            onSwipeLeft = {},
            swipeLeftLabel = null,
        )
        assertEquals(1, actions.size)
        assertEquals("Valider", actions[0].label)
        assertTrue(actions[0].action())
        assertEquals(1, rightCount)
    }

    @Test
    fun disabledOrDeadzoneOrInvalidThresholdKeepsSwipeBackgroundTransparent() {
        assertEquals(
            Color.Transparent,
            computeSwipeBackgroundColor(
                offsetPx = 120f,
                thresholdPx = 90f,
                swipeRightColor = PilmilColors.LifeGreen,
                swipeLeftColor = DefaultSwipeLeftColor,
                enabled = false,
            )
        )
        assertEquals(
            Color.Transparent,
            computeSwipeBackgroundColor(
                offsetPx = 30f,
                thresholdPx = 90f,
                swipeRightColor = PilmilColors.LifeGreen,
                swipeLeftColor = DefaultSwipeLeftColor,
                enabled = true,
            )
        )
        assertEquals(
            Color.Transparent,
            computeSwipeBackgroundColor(
                offsetPx = 120f,
                thresholdPx = 0f,
                swipeRightColor = PilmilColors.LifeGreen,
                swipeLeftColor = DefaultSwipeLeftColor,
                enabled = true,
            )
        )
    }

    @Test
    fun swipeBackgroundPreservesCallerAlpha() {
        val base = Color(0x802E7D32)
        val color = computeSwipeBackgroundColor(
            offsetPx = 90f,
            thresholdPx = 90f,
            swipeRightColor = base,
            swipeLeftColor = DefaultSwipeLeftColor,
            enabled = true,
        )
        assertEquals(base.alpha, color.alpha, 0.001f)
    }

    @Test
    fun swipeColorsAtThresholdAchieveWcagNonTextContrastInLightAndDarkThemes() {
        val thresholdPx = 90f
        val rightColor = computeSwipeBackgroundColor(
            offsetPx = thresholdPx,
            thresholdPx = thresholdPx,
            swipeRightColor = PilmilColors.LifeGreen,
            swipeLeftColor = DefaultSwipeLeftColor,
            enabled = true,
        )
        val leftColor = computeSwipeBackgroundColor(
            offsetPx = -thresholdPx,
            thresholdPx = thresholdPx,
            swipeRightColor = PilmilColors.LifeGreen,
            swipeLeftColor = DefaultSwipeLeftColor,
            enabled = true,
        )

        val surfaces = listOf(
            PilmilColors.DarkSurface,
            PilmilColors.DarkContainer,
            PilmilColors.PaperLight,
            PilmilColors.CreamSurface,
        )
        for (surface in surfaces) {
            assertTrue(
                contrastRatio(rightColor, surface) >= 3.0f,
                "Contraste insuffisant pour swipeRightColor sur $surface"
            )
            assertTrue(
                contrastRatio(leftColor, surface) >= 3.0f,
                "Contraste insuffisant pour swipeLeftColor sur $surface"
            )
        }
    }

    @Test
    fun keyboardArrowsRequireLocalKeyDownAndCardFocus() {
        val tracker = SwipeKeyTracker()
        var rightCount = 0
        var leftCount = 0
        var triggeredCount = 0

        // KeyUp sans KeyDown préalable (cas navigation depuis un voisin) : ignoré
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyUp,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )

        // Enfant focalisé (isFocused == false sur la carte) : ignoré
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = false,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = false,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyUp,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )

        // Désactivée ou callback nul ou autre touche : ignoré et non consommé
        assertFalse(
            tracker.onKeyEvent(
                enabled = false,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
            )
        )
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = null,
                onSwipeLeft = { leftCount++ },
            )
        )
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.Tab,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
            )
        )

        // Perte de focus entre KeyDown et KeyUp : annule l'armement
        assertTrue(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
            )
        )
        assertEquals(Key.DirectionRight, tracker.armedKey)
        tracker.reset()
        assertNull(tracker.armedKey)
        assertFalse(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyUp,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )

        // Séquence nominale KeyDown -> KeyUp sur la carte focalisée
        assertTrue(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
            )
        )
        assertTrue(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionRight,
                eventType = KeyEventType.KeyUp,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )
        assertTrue(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionLeft,
                eventType = KeyEventType.KeyDown,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
            )
        )
        assertTrue(
            tracker.onKeyEvent(
                enabled = true,
                isFocused = true,
                key = Key.DirectionLeft,
                eventType = KeyEventType.KeyUp,
                onSwipeRight = { rightCount++ },
                onSwipeLeft = { leftCount++ },
                onTriggered = { triggeredCount++ },
            )
        )

        assertEquals(1, rightCount)
        assertEquals(1, leftCount)
        assertEquals(2, triggeredCount)
    }
}
