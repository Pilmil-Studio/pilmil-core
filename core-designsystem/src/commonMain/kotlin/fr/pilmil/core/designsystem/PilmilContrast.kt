package fr.pilmil.core.designsystem

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Évaluateur de contraste WCAG 2.2 en pur Kotlin (multiplateforme),
 * incluant la composition alpha des surfaces semi-transparentes.
 */
object PilmilContrast {
    const val WCAG_AA_NORMAL_TEXT: Double = 4.5
    const val WCAG_AA_LARGE_TEXT: Double = 3.0
    const val WCAG_AAA_NORMAL_TEXT: Double = 7.0

    /**
     * Luminance relative d'une couleur ARGB selon WCAG 2.2 (sRGB linéarisé).
     */
    fun relativeLuminance(argb: Long): Double {
        val r = linearizeChannel(((argb ushr 16) and 0xFFL) / 255.0)
        val g = linearizeChannel(((argb ushr 8) and 0xFFL) / 255.0)
        val b = linearizeChannel((argb and 0xFFL) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Compose [foregroundArgb] (avec son canal alpha ou [alphaOverride]) par-dessus [backgroundArgb].
     * Retourne une couleur ARGB opaque (0xFFRRGGBB).
     */
    fun compositeOver(
        foregroundArgb: Long,
        backgroundArgb: Long,
        alphaOverride: Double? = null,
    ): Long {
        val fgAlpha = (alphaOverride ?: (((foregroundArgb ushr 24) and 0xFFL) / 255.0)).coerceIn(0.0, 1.0)
        val invAlpha = 1.0 - fgAlpha

        val fgR = ((foregroundArgb ushr 16) and 0xFFL).toDouble()
        val fgG = ((foregroundArgb ushr 8) and 0xFFL).toDouble()
        val fgB = (foregroundArgb and 0xFFL).toDouble()

        val bgR = ((backgroundArgb ushr 16) and 0xFFL).toDouble()
        val bgG = ((backgroundArgb ushr 8) and 0xFFL).toDouble()
        val bgB = (backgroundArgb and 0xFFL).toDouble()

        val r = (fgR * fgAlpha + bgR * invAlpha).roundToInt().coerceIn(0, 255).toLong()
        val g = (fgG * fgAlpha + bgG * invAlpha).roundToInt().coerceIn(0, 255).toLong()
        val b = (fgB * fgAlpha + bgB * invAlpha).roundToInt().coerceIn(0, 255).toLong()

        return (0xFFL shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Ratio de contraste WCAG 2.2 (entre 1.0 et 21.0) entre [foregroundArgb] et [backgroundArgb].
     * Si [foregroundArgb] est semi-transparent ou si [alphaOverride] est fourni, la couleur
     * est d'abord composée sur [backgroundArgb].
     */
    fun contrastRatio(
        foregroundArgb: Long,
        backgroundArgb: Long,
        alphaOverride: Double? = null,
    ): Double {
        val effectiveFg = if (alphaOverride != null || ((foregroundArgb ushr 24) and 0xFFL) < 0xFFL) {
            compositeOver(foregroundArgb, backgroundArgb, alphaOverride)
        } else {
            foregroundArgb
        }
        val l1 = relativeLuminance(effectiveFg)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Indique si le couple atteint le seuil WCAG AA (4,5:1 en texte normal, 3,0:1 en grand texte).
     */
    fun meetsWcagAA(
        foregroundArgb: Long,
        backgroundArgb: Long,
        isLargeText: Boolean = false,
        alphaOverride: Double? = null,
    ): Boolean {
        val threshold = if (isLargeText) WCAG_AA_LARGE_TEXT else WCAG_AA_NORMAL_TEXT
        return contrastRatio(foregroundArgb, backgroundArgb, alphaOverride) >= threshold
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
