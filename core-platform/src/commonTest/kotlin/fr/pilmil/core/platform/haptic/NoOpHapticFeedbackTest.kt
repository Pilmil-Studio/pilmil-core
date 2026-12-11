package fr.pilmil.core.platform.haptic

import kotlin.test.Test
import kotlin.test.assertFalse

class NoOpHapticFeedbackTest {

    @Test
    fun isNotSupportedAndAllCallsAreSafeNoOps() {
        val haptic: HapticFeedback = NoOpHapticFeedback

        assertFalse(haptic.isSupported())
        haptic.pulseClick()
        haptic.pulseWarning()
        haptic.tick()
        haptic.confirm()
        haptic.reject()
        haptic.snap()
        haptic.dragStart()
        haptic.drop()
    }
}
