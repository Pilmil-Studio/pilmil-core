package fr.pilmil.core.platform.haptic

/**
 * Interface d'abstraction haptique multiplateforme (Android & iOS).
 * Permet d'émettre des vibrations de cadence et des retours tactiles
 * sans coupler le domaine métier aux SDKs natifs (Vibrator vs UIImpactFeedbackGenerator).
 *
 * Vocabulaire commun aux applis Pilmil (décembre 2026) : chaque retour a un sens précis, pour qu'un même geste
 * se ressente pareil dans Esquisse, Lunaison et les autres. Les méthodes ajoutées ont une implémentation par
 * défaut fondée sur [pulseClick] / [pulseWarning] : une implémentation existante reste valide.
 * À coupler à un retour visuel (voir `core-designsystem`, `PilmilFeedback`) : le téléphone peut être en silencieux.
 */
interface HapticFeedback {
    /** Déclenche une pulsation brève et nette (battement de métronome). */
    fun pulseClick()

    /** Déclenche une vibration d'alerte ou de transition d'état. */
    fun pulseWarning()

    /** Indique si le matériel supporte le retour haptique. */
    fun isSupported(): Boolean

    /** Cran très léger : graduation d'un curseur, élément qui défile, valeur qui change d'un pas. */
    fun tick() = pulseClick()

    /** Action réussie (enregistré, créé, exporté) : double petit clic. */
    fun confirm() = pulseClick()

    /** Action refusée (verrouillé, impossible) : bref et sourd, sans l'alerte longue de [pulseWarning]. */
    fun reject() = pulseWarning()

    /** Quelque chose s'accroche : forme reconnue, repère atteint, seuil d'un glissement franchi. */
    fun snap() = pulseClick()

    /** Un élément est saisi pour être déplacé (appui long). */
    fun dragStart() = pulseClick()

    /** L'élément déplacé est déposé. */
    fun drop() = pulseClick()
}

/** Retours haptiques désactivés (réglage de l'appli, tests). */
object NoHapticFeedback : HapticFeedback {
    override fun pulseClick() = Unit
    override fun pulseWarning() = Unit
    override fun isSupported(): Boolean = false
}
