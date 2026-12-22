package fr.pilmil.core.designsystem.accessibility

import fr.pilmil.core.designsystem.PilmilColorValues
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * États canoniques d'un écran ou d'une section partagée (vide, attente, succès, erreur).
 */
enum class PilmilUiStateKind {
    EMPTY,
    LOADING,
    SUCCESS,
    ERROR,
}

/**
 * Seuil de contraste WCAG 2.2 niveau AA selon la nature de l'élément évalué.
 */
enum class PilmilContrastRequirement(val minRatio: Double) {
    /** Texte courant (< 18 pt, ou < 14 pt gras) — WCAG 2.2 §1.4.3. */
    NORMAL_TEXT(PilmilAccessibilityRules.MIN_TEXT_CONTRAST_AA),

    /** Grand texte (>= 18 pt, ou >= 14 pt gras) — WCAG 2.2 §1.4.3. */
    LARGE_TEXT(PilmilAccessibilityRules.MIN_LARGE_TEXT_CONTRAST_AA),

    /** Composants d'interface, bordures et objets graphiques porteurs de sens — WCAG 2.2 §1.4.11. */
    NON_TEXT(PilmilAccessibilityRules.MIN_NON_TEXT_CONTRAST_AA),
}

/**
 * Gravité d'un constat issu de la vérification automatisée.
 */
enum class PilmilFindingSeverity {
    BLOCKING,
    WARNING,
}

/**
 * Constat structuré produit par [PilmilAccessibilityAudit].
 */
data class PilmilAccessibilityFinding(
    val rule: String,
    val severity: PilmilFindingSeverity,
    val subject: String,
    val message: String,
    val measured: Double? = null,
    val minimum: Double? = null,
)

/**
 * Rapport agrégé de vérification automatisée des contrats ergonomiques.
 *
 * Cette vérification détecte des régressions mesurables (contrastes, cibles tactiles, hiérarchie,
 * grandes polices, contrat d'états) et ne remplace pas un essai TalkBack / VoiceOver sur appareil.
 */
data class PilmilAccessibilityReport(
    val findings: List<PilmilAccessibilityFinding>,
) {
    val isPassing: Boolean
        get() = findings.none { it.severity == PilmilFindingSeverity.BLOCKING }

    val blockingCount: Int
        get() = findings.count { it.severity == PilmilFindingSeverity.BLOCKING }

    val warningCount: Int
        get() = findings.count { it.severity == PilmilFindingSeverity.WARNING }
}

/**
 * Jeu de rôles colorimétriques d'un thème consommateur (clair ou sombre), en ARGB 32 bits (`0xAARRGGBB`).
 *
 * Permet à chaque application de la suite Pilmil de vérifier automatiquement sa propre identité visuelle
 * sans imposer de palette unique.
 */
data class PilmilThemePalette(
    val name: String,
    val surface: Long,
    val surfaceContainer: Long,
    val onSurface: Long,
    val onSurfaceMuted: Long,
    val primary: Long,
    val onPrimary: Long,
    val success: Long,
    val warning: Long,
    val error: Long,
    val outline: Long,
)

/**
 * Palettes de référence clair/sombre vérifiées mathématiquement selon WCAG 2.2 AA.
 */
object PilmilAccessibilityPalettes {
    val Light = PilmilThemePalette(
        name = "Pilmil Clair",
        surface = PilmilColorValues.PaperLight,
        surfaceContainer = PilmilColorValues.CreamSurface,
        onSurface = PilmilColorValues.TextInk,
        onSurfaceMuted = PilmilColorValues.TextMuted,
        primary = PilmilColorValues.PlumPrimary,
        onPrimary = PilmilColorValues.PaperLight,
        success = PilmilColorValues.LifeGreen,
        warning = 0xFF8A4B00L,
        error = PilmilColorValues.AlertCrimson,
        outline = 0xFF79747EL,
    )

    val Dark = PilmilThemePalette(
        name = "Pilmil Sombre",
        surface = PilmilColorValues.DarkSurface,
        surfaceContainer = PilmilColorValues.DarkContainer,
        onSurface = PilmilColorValues.PaperLight,
        onSurfaceMuted = 0xFFC8C5CAL,
        primary = 0xFFE0C3E6L,
        onPrimary = PilmilColorValues.TextInk,
        success = 0xFF81C784L,
        warning = 0xFFFFB74DL,
        error = 0xFFF28B82L,
        outline = 0xFF938F99L,
    )
}

/**
 * Description d'une cible tactile à contrôler.
 */
data class PilmilTouchTargetSpec(
    val name: String,
    val widthDp: Float,
    val heightDp: Float,
    val interactive: Boolean = true,
    val enabled: Boolean = true,
)

/**
 * Description d'un titre de section pour contrôler la cohérence hiérarchique (`heading()`).
 */
data class PilmilHeadingSpec(
    val label: String,
    val level: Int,
)

/**
 * Description d'un conteneur textuel soumis aux grandes polices et écrans étroits.
 */
data class PilmilTextContainerSpec(
    val name: String,
    val fixedHeightDp: Float? = null,
    val maxLines: Int = Int.MAX_VALUE,
    val fontScale: Float = PilmilAccessibilityRules.MAX_FONT_SCALE_CHECK,
    val screenWidthDp: Float = PilmilAccessibilityRules.MIN_NARROW_WIDTH_DP,
    val informative: Boolean = true,
)

/**
 * Contrat ergonomique d'un état d'interface ([PilmilUiStateKind]).
 */
data class PilmilStateContractSpec(
    val kind: PilmilUiStateKind,
    val title: String,
    val message: String,
    val stateLabel: String? = null,
    val actionLabel: String? = null,
    val hasNonColorIndicator: Boolean = true,
    val announcesLiveRegion: Boolean = false,
    val isAssertive: Boolean = false,
)

/**
 * Constantes et calculs colorimétriques WCAG 2.2 (luminance relative sRGB, composition alpha et ratio).
 */
object PilmilAccessibilityRules {
    const val MIN_TOUCH_TARGET_DP: Float = 48f
    const val MIN_TEXT_CONTRAST_AA: Double = 4.5
    const val MIN_LARGE_TEXT_CONTRAST_AA: Double = 3.0
    const val MIN_NON_TEXT_CONTRAST_AA: Double = 3.0
    const val MAX_FONT_SCALE_CHECK: Float = 2.0f
    const val MIN_NARROW_WIDTH_DP: Float = 320f

    private const val SRGB_LINEAR_THRESHOLD = 0.04045
    private const val SRGB_LINEAR_DIVISOR = 12.92
    private const val SRGB_OFFSET = 0.055
    private const val SRGB_SCALE = 1.055
    private const val SRGB_GAMMA = 2.4

    /**
     * Compose [foregroundArgb] au-dessus de [backgroundArgb] (opérateur Porter-Duff SrcOver en sRGB).
     */
    fun compositeArgbOver(foregroundArgb: Long, backgroundArgb: Long): Long {
        val fgAlphaByte = ((foregroundArgb ushr 24) and 0xFFL).toInt()
        if (fgAlphaByte >= 255) return foregroundArgb and 0xFFFFFFFFL
        if (fgAlphaByte <= 0) return backgroundArgb and 0xFFFFFFFFL

        val bgAlphaByte = ((backgroundArgb ushr 24) and 0xFFL).toInt()
        val fgA = fgAlphaByte / 255.0
        val bgA = bgAlphaByte / 255.0
        val outA = fgA + bgA * (1.0 - fgA)
        if (outA <= 0.0) return 0x00000000L

        val fgR = ((foregroundArgb ushr 16) and 0xFFL).toDouble()
        val fgG = ((foregroundArgb ushr 8) and 0xFFL).toDouble()
        val fgB = (foregroundArgb and 0xFFL).toDouble()

        val bgR = ((backgroundArgb ushr 16) and 0xFFL).toDouble()
        val bgG = ((backgroundArgb ushr 8) and 0xFFL).toDouble()
        val bgB = (backgroundArgb and 0xFFL).toDouble()

        val outR = ((fgR * fgA + bgR * bgA * (1.0 - fgA)) / outA).roundToInt().coerceIn(0, 255)
        val outG = ((fgG * fgA + bgG * bgA * (1.0 - fgA)) / outA).roundToInt().coerceIn(0, 255)
        val outB = ((fgB * fgA + bgB * bgA * (1.0 - fgA)) / outA).roundToInt().coerceIn(0, 255)
        val outAByte = (outA * 255.0).roundToInt().coerceIn(0, 255)

        return (outAByte.toLong() shl 24) or
            (outR.toLong() shl 16) or
            (outG.toLong() shl 8) or
            outB.toLong()
    }

    /**
     * Luminance relative sRGB comprise entre 0.0 (noir) et 1.0 (blanc), selon W3C WCAG 2.2.
     */
    fun relativeLuminance(argb: Long): Double {
        val r = linearizeChannel(((argb ushr 16) and 0xFFL).toInt())
        val g = linearizeChannel(((argb ushr 8) and 0xFFL).toInt())
        val b = linearizeChannel((argb and 0xFFL).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Ratio de contraste WCAG 2.2 entre [foregroundArgb] et [backgroundArgb] (de 1.0 à 21.0).
     * Si [foregroundArgb] est semi-transparent, il est composé au-dessus de [backgroundArgb]
     * (supposé opaque de référence, canal alpha `0xFF`).
     */
    fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
        val effectiveForeground = compositeArgbOver(foregroundArgb, backgroundArgb)
        val lum1 = relativeLuminance(effectiveForeground)
        val lum2 = relativeLuminance(backgroundArgb)
        val lighter = max(lum1, lum2)
        val darker = min(lum1, lum2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun linearizeChannel(channelByte: Int): Double {
        val srgb = channelByte.coerceIn(0, 255) / 255.0
        return if (srgb <= SRGB_LINEAR_THRESHOLD) {
            srgb / SRGB_LINEAR_DIVISOR
        } else {
            ((srgb + SRGB_OFFSET) / SRGB_SCALE).pow(SRGB_GAMMA)
        }
    }
}

/**
 * Moteur multiplateforme de vérification automatisée des contrats ergonomiques Pilmil.
 */
object PilmilAccessibilityAudit {
    private val GENERIC_ACTION_LABELS = setOf(
        "ok",
        "oui",
        "non",
        "yes",
        "no",
        "valider",
        "cliquez ici",
        "click here",
    )

    fun auditContrastPair(
        subject: String,
        foregroundArgb: Long,
        backgroundArgb: Long,
        requirement: PilmilContrastRequirement = PilmilContrastRequirement.NORMAL_TEXT,
    ): PilmilAccessibilityFinding? {
        val ratio = PilmilAccessibilityRules.contrastRatio(foregroundArgb, backgroundArgb)
        if (ratio >= requirement.minRatio) return null
        return PilmilAccessibilityFinding(
            rule = "wcag-contrast-${requirement.name.lowercase()}",
            severity = PilmilFindingSeverity.BLOCKING,
            subject = subject,
            message = "Contraste insuffisant (${formatRatio(ratio)}:1 < ${requirement.minRatio}:1 requis).",
            measured = ratio,
            minimum = requirement.minRatio,
        )
    }

    /**
     * Audite les paires de contraste d'une palette consommateur.
     *
     * Note : `primary` sur `surface`/`surfaceContainer` est vérifié au seuil [PilmilContrastRequirement.NON_TEXT]
     * (3:1, boutons pleins) ; une appli utilisant `primary` comme couleur de texte doit compléter par
     * [auditContrastPair] en [PilmilContrastRequirement.NORMAL_TEXT].
     */
    fun auditPalette(palette: PilmilThemePalette): PilmilAccessibilityReport {
        val findings = mutableListOf<PilmilAccessibilityFinding>()

        fun check(
            pairName: String,
            fg: Long,
            bg: Long,
            requirement: PilmilContrastRequirement,
        ) {
            auditContrastPair("${palette.name} / $pairName", fg, bg, requirement)?.let(findings::add)
        }

        check("onSurface sur surface", palette.onSurface, palette.surface, PilmilContrastRequirement.NORMAL_TEXT)
        check(
            "onSurface sur surfaceContainer",
            palette.onSurface,
            palette.surfaceContainer,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check(
            "onSurfaceMuted sur surface",
            palette.onSurfaceMuted,
            palette.surface,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check(
            "onSurfaceMuted sur surfaceContainer",
            palette.onSurfaceMuted,
            palette.surfaceContainer,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check("onPrimary sur primary", palette.onPrimary, palette.primary, PilmilContrastRequirement.NORMAL_TEXT)
        check("primary sur surface", palette.primary, palette.surface, PilmilContrastRequirement.NON_TEXT)
        check(
            "primary sur surfaceContainer",
            palette.primary,
            palette.surfaceContainer,
            PilmilContrastRequirement.NON_TEXT,
        )
        check("success sur surface", palette.success, palette.surface, PilmilContrastRequirement.NORMAL_TEXT)
        check(
            "success sur surfaceContainer",
            palette.success,
            palette.surfaceContainer,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check("warning sur surface", palette.warning, palette.surface, PilmilContrastRequirement.NORMAL_TEXT)
        check(
            "warning sur surfaceContainer",
            palette.warning,
            palette.surfaceContainer,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check("error sur surface", palette.error, palette.surface, PilmilContrastRequirement.NORMAL_TEXT)
        check(
            "error sur surfaceContainer",
            palette.error,
            palette.surfaceContainer,
            PilmilContrastRequirement.NORMAL_TEXT,
        )
        check("outline sur surface", palette.outline, palette.surface, PilmilContrastRequirement.NON_TEXT)
        check(
            "outline sur surfaceContainer",
            palette.outline,
            palette.surfaceContainer,
            PilmilContrastRequirement.NON_TEXT,
        )

        return PilmilAccessibilityReport(findings)
    }

    fun auditTouchTarget(spec: PilmilTouchTargetSpec): List<PilmilAccessibilityFinding> {
        if (!spec.interactive || !spec.enabled) return emptyList()
        val findings = mutableListOf<PilmilAccessibilityFinding>()
        val minDp = PilmilAccessibilityRules.MIN_TOUCH_TARGET_DP
        if (spec.widthDp.isNaN() || spec.widthDp < minDp) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "touch-target-min-width",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = spec.name,
                    message = "Largeur tactile insuffisante (${spec.widthDp} dp < $minDp dp).",
                    measured = spec.widthDp.toDouble(),
                    minimum = minDp.toDouble(),
                ),
            )
        }
        if (spec.heightDp.isNaN() || spec.heightDp < minDp) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "touch-target-min-height",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = spec.name,
                    message = "Hauteur tactile insuffisante (${spec.heightDp} dp < $minDp dp).",
                    measured = spec.heightDp.toDouble(),
                    minimum = minDp.toDouble(),
                ),
            )
        }
        return findings
    }

    fun auditHeadingHierarchy(headings: List<PilmilHeadingSpec>): List<PilmilAccessibilityFinding> {
        if (headings.isEmpty()) return emptyList()
        val findings = mutableListOf<PilmilAccessibilityFinding>()

        if (headings.none { it.level == 1 }) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "heading-missing-h1",
                    severity = PilmilFindingSeverity.WARNING,
                    subject = "hiérarchie",
                    message = "Aucun titre de niveau 1 (H1) déclaré dans l'écran.",
                ),
            )
        }

        var previousValidLevel: Int? = null
        headings.forEachIndexed { index, heading ->
            val subject = "titre #${index + 1}"
            if (heading.label.isBlank()) {
                findings.add(
                    PilmilAccessibilityFinding(
                        rule = "heading-empty-label",
                        severity = PilmilFindingSeverity.BLOCKING,
                        subject = subject,
                        message = "Un titre déclaré avec heading() ne peut pas être vide.",
                    ),
                )
            }
            if (heading.level !in 1..6) {
                findings.add(
                    PilmilAccessibilityFinding(
                        rule = "heading-invalid-level",
                        severity = PilmilFindingSeverity.BLOCKING,
                        subject = subject,
                        message = "Niveau de titre invalide (${heading.level}) : attendu entre 1 et 6.",
                        measured = heading.level.toDouble(),
                    ),
                )
            } else {
                val prev = previousValidLevel
                if (prev != null && heading.level > prev + 1) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "heading-skipped-level",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = heading.label.ifBlank { subject },
                            message = "Saut de niveau de titre détecté (H$prev vers H${heading.level}).",
                            measured = heading.level.toDouble(),
                            minimum = (prev + 1).toDouble(),
                        ),
                    )
                }
                previousValidLevel = heading.level
            }
        }
        return findings
    }

    fun auditTextContainer(spec: PilmilTextContainerSpec): List<PilmilAccessibilityFinding> {
        val findings = mutableListOf<PilmilAccessibilityFinding>()
        if (spec.fixedHeightDp != null) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "text-fixed-height",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = spec.name,
                    message = "Hauteur fixe (${spec.fixedHeightDp} dp) autour d'un texte : risque de rognage à fontScale=${spec.fontScale}.",
                    measured = spec.fixedHeightDp.toDouble(),
                ),
            )
        }
        if (
            spec.informative &&
            spec.maxLines == 1 &&
            (spec.fontScale.isNaN() ||
                spec.screenWidthDp.isNaN() ||
                spec.fontScale >= PilmilAccessibilityRules.MAX_FONT_SCALE_CHECK ||
                spec.screenWidthDp <= PilmilAccessibilityRules.MIN_NARROW_WIDTH_DP)
        ) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "text-single-line-truncation",
                    severity = PilmilFindingSeverity.WARNING,
                    subject = spec.name,
                    message = "Texte porteur de sens limité à 1 ligne sur écran étroit (${spec.screenWidthDp} dp) ou grande police (${spec.fontScale}x).",
                ),
            )
        }
        return findings
    }

    fun auditStateContract(spec: PilmilStateContractSpec): List<PilmilAccessibilityFinding> {
        val findings = mutableListOf<PilmilAccessibilityFinding>()
        val subject = "état ${spec.kind.name}"

        if (spec.title.isBlank()) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "state-missing-title",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = subject,
                    message = "L'état doit fournir un titre explicite.",
                ),
            )
        }
        if (spec.message.isBlank()) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "state-missing-message",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = subject,
                    message = "L'état doit expliquer la situation ou le premier geste attendu.",
                ),
            )
        }
        if (!spec.hasNonColorIndicator) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "state-color-only",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = subject,
                    message = "La couleur ne peut pas être le seul porteur d'information (prévoir forme ou libellé d'état).",
                ),
            )
        }
        if (spec.stateLabel != null && spec.stateLabel.isBlank()) {
            findings.add(
                PilmilAccessibilityFinding(
                    rule = "state-blank-label",
                    severity = PilmilFindingSeverity.BLOCKING,
                    subject = subject,
                    message = "Le libellé d'état (stateLabel) ne peut pas être vide s'il est fourni.",
                ),
            )
        }
        if (spec.actionLabel != null) {
            val normalized = spec.actionLabel.trim().lowercase()
            if (normalized.isEmpty()) {
                findings.add(
                    PilmilAccessibilityFinding(
                        rule = "state-blank-action-label",
                        severity = PilmilFindingSeverity.BLOCKING,
                        subject = subject,
                        message = "Le libellé du bouton d'action ne peut pas être vide.",
                    ),
                )
            } else if (normalized in GENERIC_ACTION_LABELS) {
                findings.add(
                    PilmilAccessibilityFinding(
                        rule = "state-generic-action-label",
                        severity = PilmilFindingSeverity.WARNING,
                        subject = subject,
                        message = "Le libellé d'action « ${spec.actionLabel} » devrait nommer concrètement son effet.",
                    ),
                )
            }
        }

        when (spec.kind) {
            PilmilUiStateKind.EMPTY -> {
                if (spec.announcesLiveRegion) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-empty-unexpected-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Un état vide statique n'a pas besoin de liveRegion.",
                        ),
                    )
                }
            }

            PilmilUiStateKind.LOADING -> {
                if (!spec.announcesLiveRegion) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-loading-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Un état d'attente devrait annoncer sa progression via liveRegion (Polite).",
                        ),
                    )
                } else if (spec.isAssertive) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-non-error-assertive-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Préférer liveRegion Polite (non Assertive) pour un état d'attente.",
                        ),
                    )
                }
            }

            PilmilUiStateKind.SUCCESS -> {
                if (!spec.announcesLiveRegion) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-success-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Un état de succès devrait annoncer sa confirmation via liveRegion (Polite).",
                        ),
                    )
                } else if (spec.isAssertive) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-non-error-assertive-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Préférer liveRegion Polite (non Assertive) pour un état de succès.",
                        ),
                    )
                }
            }

            PilmilUiStateKind.ERROR -> {
                if (!spec.announcesLiveRegion || !spec.isAssertive) {
                    findings.add(
                        PilmilAccessibilityFinding(
                            rule = "state-error-assertive-live-region",
                            severity = PilmilFindingSeverity.WARNING,
                            subject = subject,
                            message = "Un état d'erreur devrait être annoncé via liveRegion (Assertive).",
                        ),
                    )
                }
            }
        }
        return findings
    }

    fun combine(vararg reports: PilmilAccessibilityReport): PilmilAccessibilityReport =
        PilmilAccessibilityReport(reports.flatMap { it.findings })

    private fun formatRatio(ratio: Double): String {
        val hundredths = (ratio * 100.0).roundToInt()
        val whole = hundredths / 100
        val frac = (hundredths % 100).toString().padStart(2, '0')
        return "$whole.$frac"
    }
}
