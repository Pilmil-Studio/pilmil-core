package fr.pilmil.core.platform.haptic

/**
 * Implémentation neutre de [HapticFeedback] pour les tests unitaires et aperçus Compose.
 */
object NoOpHapticFeedback : HapticFeedback {
    override fun pulseClick() = Unit
    override fun pulseWarning() = Unit
    override fun isSupported(): Boolean = false
    override fun tick() = Unit
    override fun confirm() = Unit
    override fun reject() = Unit
    override fun snap() = Unit
    override fun dragStart() = Unit
    override fun drop() = Unit
}
