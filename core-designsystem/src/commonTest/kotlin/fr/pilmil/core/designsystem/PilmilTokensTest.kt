package fr.pilmil.core.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommonPilmilTokensTest {

    @Test
    fun spacingValuesMatchExpectedScaleAndAreStrictlyIncreasing() {
        assertEquals(4f, PilmilSpacingValues.xs)
        assertEquals(8f, PilmilSpacingValues.sm)
        assertEquals(16f, PilmilSpacingValues.md)
        assertEquals(24f, PilmilSpacingValues.lg)
        assertEquals(32f, PilmilSpacingValues.xl)

        assertTrue(PilmilSpacingValues.xs < PilmilSpacingValues.sm)
        assertTrue(PilmilSpacingValues.sm < PilmilSpacingValues.md)
        assertTrue(PilmilSpacingValues.md < PilmilSpacingValues.lg)
        assertTrue(PilmilSpacingValues.lg < PilmilSpacingValues.xl)
    }

    @Test
    fun radiusValuesArePositiveAndStrictlyIncreasing() {
        assertTrue(PilmilRadiusValues.xs > 0f)
        assertTrue(PilmilRadiusValues.xs < PilmilRadiusValues.sm)
        assertTrue(PilmilRadiusValues.sm < PilmilRadiusValues.md)
        assertTrue(PilmilRadiusValues.md < PilmilRadiusValues.lg)
        assertTrue(PilmilRadiusValues.lg < PilmilRadiusValues.xl)
    }
}
