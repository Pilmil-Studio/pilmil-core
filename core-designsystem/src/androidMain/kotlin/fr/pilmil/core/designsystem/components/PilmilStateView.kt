package fr.pilmil.core.designsystem.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.pilmil.core.designsystem.PilmilSpacing
import fr.pilmil.core.designsystem.accessibility.PilmilAccessibilityPalettes
import fr.pilmil.core.designsystem.accessibility.PilmilAccessibilityRules
import fr.pilmil.core.designsystem.accessibility.PilmilStateContractSpec
import fr.pilmil.core.designsystem.accessibility.PilmilThemePalette
import fr.pilmil.core.designsystem.accessibility.PilmilUiStateKind
import fr.pilmil.core.platform.haptic.HapticFeedback

/**
 * Palette du composant [PilmilStateView], adaptable au thème de chaque application consommatrice.
 */
@Immutable
data class PilmilStateColors(
    val container: Color,
    val border: Color,
    val title: Color,
    val message: Color,
    val accentEmpty: Color,
    val accentLoading: Color,
    val accentSuccess: Color,
    val accentError: Color,
    val actionContainer: Color,
    val actionContent: Color,
) {
    fun accentFor(kind: PilmilUiStateKind): Color = when (kind) {
        PilmilUiStateKind.EMPTY -> accentEmpty
        PilmilUiStateKind.LOADING -> accentLoading
        PilmilUiStateKind.SUCCESS -> accentSuccess
        PilmilUiStateKind.ERROR -> accentError
    }

    /**
     * Exporte la palette en [PilmilThemePalette] afin de pouvoir la soumettre à
     * [fr.pilmil.core.designsystem.accessibility.PilmilAccessibilityAudit.auditPalette].
     *
     * Note : [container] alimente à la fois `surface` et `surfaceContainer` ; si [accentEmpty] est
     * personnalisé indépendamment de [message], le vérifier séparément via `auditContrastPair`.
     */
    fun toThemePalette(name: String): PilmilThemePalette = PilmilThemePalette(
        name = name,
        surface = container.toArgbLong(),
        surfaceContainer = container.toArgbLong(),
        onSurface = title.toArgbLong(),
        onSurfaceMuted = message.toArgbLong(),
        primary = actionContainer.toArgbLong(),
        onPrimary = actionContent.toArgbLong(),
        success = accentSuccess.toArgbLong(),
        warning = accentLoading.toArgbLong(),
        error = accentError.toArgbLong(),
        outline = border.toArgbLong(),
    )

    companion object {
        fun light(): PilmilStateColors = fromPalette(PilmilAccessibilityPalettes.Light)

        fun dark(): PilmilStateColors = fromPalette(PilmilAccessibilityPalettes.Dark)

        fun fromPalette(palette: PilmilThemePalette): PilmilStateColors = PilmilStateColors(
            container = Color(palette.surfaceContainer),
            border = Color(palette.outline),
            title = Color(palette.onSurface),
            message = Color(palette.onSurfaceMuted),
            accentEmpty = Color(palette.onSurfaceMuted),
            accentLoading = Color(palette.warning),
            accentSuccess = Color(palette.success),
            accentError = Color(palette.error),
            actionContainer = Color(palette.primary),
            actionContent = Color(palette.onPrimary),
        )

        private const val WCAG_LUMINANCE_MIDPOINT = 0.179

        /**
         * Construit une palette adaptée au [ColorScheme] Material 3 de l'application consommatrice,
         * avec sélection automatique d'accents clair/sombre pour les états de succès et d'attente
         * selon le point d'équilibre de luminance WCAG (~0,179).
         */
        fun fromColorScheme(
            colorScheme: ColorScheme,
            success: Color? = null,
            loading: Color? = null,
        ): PilmilStateColors {
            val isDarkSurface = PilmilAccessibilityRules.relativeLuminance(
                colorScheme.surfaceContainerLow.toArgbLong(),
            ) < WCAG_LUMINANCE_MIDPOINT
            val fallback = if (isDarkSurface) PilmilAccessibilityPalettes.Dark else PilmilAccessibilityPalettes.Light
            return PilmilStateColors(
                container = colorScheme.surfaceContainerLow,
                border = colorScheme.outline,
                title = colorScheme.onSurface,
                message = colorScheme.onSurfaceVariant,
                accentEmpty = colorScheme.onSurfaceVariant,
                accentLoading = loading ?: Color(fallback.warning),
                accentSuccess = success ?: Color(fallback.success),
                accentError = colorScheme.error,
                actionContainer = colorScheme.primary,
                actionContent = colorScheme.onPrimary,
            )
        }
    }
}

private fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/**
 * Règles pures (sémantique, animations réduites, cibles tactiles) appliquées par [PilmilStateView].
 * Exposées pour être vérifiées en test unitaire JVM sans dépendance Robolectric.
 */
object PilmilStateViewPolicy {
    val MIN_TOUCH_TARGET: Dp = PilmilAccessibilityRules.MIN_TOUCH_TARGET_DP.dp

    fun liveRegionFor(kind: PilmilUiStateKind): LiveRegionMode? = when (kind) {
        PilmilUiStateKind.EMPTY -> null
        PilmilUiStateKind.LOADING -> LiveRegionMode.Polite
        PilmilUiStateKind.SUCCESS -> LiveRegionMode.Polite
        PilmilUiStateKind.ERROR -> LiveRegionMode.Assertive
    }

    fun shouldAnimateLoading(kind: PilmilUiStateKind, animationsEnabled: Boolean): Boolean =
        kind == PilmilUiStateKind.LOADING && animationsEnabled

    fun toContractSpec(
        kind: PilmilUiStateKind,
        title: String,
        message: String,
        stateLabel: String? = null,
        actionLabel: String? = null,
    ): PilmilStateContractSpec {
        val liveRegion = liveRegionFor(kind)
        return PilmilStateContractSpec(
            kind = kind,
            title = title,
            message = message,
            stateLabel = stateLabel,
            actionLabel = actionLabel,
            hasNonColorIndicator = true,
            announcesLiveRegion = liveRegion != null,
            isAssertive = liveRegion == LiveRegionMode.Assertive,
        )
    }
}

/**
 * Composant partagé pour afficher un état d'écran ou de section (vide, attente, succès, erreur).
 *
 * Ergonomie intégrée :
 * - aucune chaîne localisée en dur (l'application consommatrice fournit [title], [message], [stateLabel], [actionLabel]) ;
 * - encodage redondant (glyphe géométrique distinct par état + [stateLabel] optionnel, jamais la couleur seule) ;
 * - hiérarchie de titre (`heading()`), aucune hauteur fixe autour du texte (support `fontScale = 2f` et écrans 320 dp) ;
 * - `liveRegion` adapté à chaque état (`Polite` pour attente/succès, `Assertive` pour erreur) ;
 * - cibles tactiles >= 48 × 48 dp sur les boutons d'action ;
 * - respect de la réduction des animations système (`ValueAnimator.areAnimatorsEnabled()`).
 */
@Composable
fun PilmilStateView(
    kind: PilmilUiStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    stateLabel: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    haptic: HapticFeedback? = null,
    colors: PilmilStateColors = PilmilStateColors.fromColorScheme(MaterialTheme.colorScheme),
) {
    val accent = colors.accentFor(kind)
    val liveRegionMode = PilmilStateViewPolicy.liveRegionFor(kind)
    val animationsEnabled = ValueAnimator.areAnimatorsEnabled()
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = colors.container,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PilmilSpacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(PilmilSpacing.lg),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PilmilSpacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        heading()
                        if (liveRegionMode != null) {
                            liveRegion = liveRegionMode
                        }
                    },
            ) {
                StateGlyph(
                    kind = kind,
                    color = accent,
                    animationsEnabled = animationsEnabled,
                )

                if (!stateLabel.isNullOrBlank()) {
                    Text(
                        text = stateLabel,
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }

                Text(
                    text = title,
                    color = colors.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }

            Text(
                text = message,
                color = colors.message,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = if (liveRegionMode != null) {
                    Modifier.semantics { liveRegion = liveRegionMode }
                } else {
                    Modifier
                },
            )

            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Button(
                    onClick = {
                        haptic?.pulseClick()
                        onAction()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.actionContainer,
                        contentColor = colors.actionContent,
                    ),
                    modifier = Modifier
                        .padding(top = PilmilSpacing.xs)
                        .defaultMinSize(
                            minWidth = PilmilStateViewPolicy.MIN_TOUCH_TARGET,
                            minHeight = PilmilStateViewPolicy.MIN_TOUCH_TARGET,
                        ),
                ) {
                    Text(
                        text = actionLabel,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = {
                        haptic?.pulseClick()
                        onSecondaryAction()
                    },
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.defaultMinSize(
                        minWidth = PilmilStateViewPolicy.MIN_TOUCH_TARGET,
                        minHeight = PilmilStateViewPolicy.MIN_TOUCH_TARGET,
                    ),
                ) {
                    Text(
                        text = secondaryActionLabel,
                        color = colors.title,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun StateGlyph(
    kind: PilmilUiStateKind,
    color: Color,
    animationsEnabled: Boolean,
) {
    val sweepStart = if (PilmilStateViewPolicy.shouldAnimateLoading(kind, animationsEnabled)) {
        val transition = rememberInfiniteTransition(label = "pilmilStateLoading")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pilmilStateLoadingAngle",
        )
        angle
    } else {
        -90f
    }

    Canvas(modifier = Modifier.size(36.dp)) {
        val strokePx = 2.5.dp.toPx()
        val inset = strokePx
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            PilmilUiStateKind.EMPTY -> {
                drawArc(
                    color = color,
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )
                drawArc(
                    color = color,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )
                drawCircle(
                    color = color,
                    radius = 2.5.dp.toPx(),
                    center = center,
                )
            }

            PilmilUiStateKind.LOADING -> {
                drawArc(
                    color = color.copy(alpha = 0.25f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )
                drawArc(
                    color = color,
                    startAngle = sweepStart,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )
            }

            PilmilUiStateKind.SUCCESS -> {
                drawCircle(
                    color = color,
                    radius = arcSize.width / 2f,
                    center = center,
                    style = stroke,
                )
                val check = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.68f)
                    lineTo(size.width * 0.72f, size.height * 0.34f)
                }
                drawPath(path = check, color = color, style = stroke)
            }

            PilmilUiStateKind.ERROR -> {
                val triangle = Path().apply {
                    moveTo(size.width * 0.50f, inset)
                    lineTo(size.width - inset, size.height - inset)
                    lineTo(inset, size.height - inset)
                    close()
                }
                drawPath(path = triangle, color = color, style = stroke)
                drawLine(
                    color = color,
                    start = Offset(size.width * 0.50f, size.height * 0.36f),
                    end = Offset(size.width * 0.50f, size.height * 0.62f),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = color,
                    radius = strokePx * 0.65f,
                    center = Offset(size.width * 0.50f, size.height * 0.76f),
                )
            }
        }
    }
}
