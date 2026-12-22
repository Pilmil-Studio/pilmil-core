package fr.pilmil.core.designsystem

/**
 * Valeurs hexadécimales brutes des couleurs de Pilmil Studio en pur Kotlin (multiplateforme).
 */
object PilmilColorValues {
    const val PureBlack: Long = 0xFF000000
    const val DarkSurface: Long = 0xFF121212
    const val DarkContainer: Long = 0xFF1E1E1E

    const val PaperLight: Long = 0xFFFFFCFA
    const val CreamSurface: Long = 0xFFFBF5F2
    const val TextInk: Long = 0xFF1C1B1F
    const val TextMuted: Long = 0xFF49454F

    const val LifeGreen: Long = 0xFF2E7D32
    const val AlertCrimson: Long = 0xFFB3261E
    const val PlumPrimary: Long = 0xFF4A2C4F
    const val NightBlue: Long = 0xFF1A237E

    // Variantes haute lisibilité sur fond sombre (WCAG AA/AAA sur DarkSurface)
    const val SuccessOnDark: Long = 0xFF81C784
    const val WarningOnDark: Long = 0xFFFF8A80
}
