package fr.pilmil.core.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.pilmil.core.designsystem.PilmilColors
import fr.pilmil.core.platform.haptic.HapticFeedback
import kotlinx.coroutines.delay

/*
 * Retours visuels communs aux applis Pilmil (décembre 2026). Chacun va de pair avec un retour haptique du même nom
 * ([HapticFeedback.confirm], [HapticFeedback.reject]…) : l'écran confirme ce que la main sent, et reste lisible
 * quand le téléphone ne vibre pas.
 */

/** Nature d'un retour : information, réussite, refus. */
enum class PilmilFeedbackKind { INFO, SUCCESS, WARNING }

/** Un message de retour ; [nonce] distingue deux messages identiques successifs. */
data class PilmilFeedbackMessage(
    val text: String,
    val kind: PilmilFeedbackKind,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
    val nonce: Int,
) {
    /** Plus long quand on peut annuler, pour laisser le temps d'atteindre le bouton. */
    val durationMs: Long
        get() = when {
            actionLabel != null -> 4000L
            kind == PilmilFeedbackKind.WARNING -> 2400L
            else -> 1600L
        }
}

/**
 * État du bandeau de retour : un seul message à la fois, le suivant remplace le précédent. Si [haptic] est fourni,
 * chaque message déclenche la vibration de même sens.
 */
@Stable
class PilmilFeedbackState(private val haptic: HapticFeedback? = null) {
    var current by mutableStateOf<PilmilFeedbackMessage?>(null)
        private set
    private var nonce by mutableIntStateOf(0)

    fun show(
        text: String,
        kind: PilmilFeedbackKind = PilmilFeedbackKind.INFO,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        when (kind) {
            PilmilFeedbackKind.SUCCESS -> haptic?.confirm()
            PilmilFeedbackKind.WARNING -> haptic?.reject()
            PilmilFeedbackKind.INFO -> Unit
        }
        nonce++
        current = PilmilFeedbackMessage(text, kind, actionLabel, onAction, nonce)
    }

    fun dismiss(n: Int) {
        if (current?.nonce == n) current = null
    }
}

/** Couleurs du bandeau ; par défaut, le thème sombre Pilmil (contrastes WCAG AA/AAA). */
data class PilmilFeedbackColors(
    val container: Color = PilmilColors.DarkSurface,
    val border: Color = PilmilColors.DarkContainer,
    val text: Color = PilmilColors.PaperLight,
    val info: Color = PilmilColors.PaperLight,
    val success: Color = PilmilColors.SuccessOnDark,
    val warning: Color = PilmilColors.WarningOnDark,
) {
    companion object {
        fun dark(): PilmilFeedbackColors = PilmilFeedbackColors()

        fun light(): PilmilFeedbackColors = PilmilFeedbackColors(
            container = PilmilColors.PaperLight,
            border = PilmilColors.CreamSurface,
            text = PilmilColors.TextInk,
            info = PilmilColors.TextInk,
            success = PilmilColors.LifeGreen,
            warning = PilmilColors.AlertCrimson,
        )
    }
}

/**
 * Bandeau de retour animé : glisse depuis le bas avec un léger rebond, la pastille d'état « saute », une fine barre
 * montre le temps restant, bouton d'action (« Annuler ») si fourni.
 */
@Composable
fun PilmilFeedbackHost(
    state: PilmilFeedbackState,
    modifier: Modifier = Modifier,
    colors: PilmilFeedbackColors = PilmilFeedbackColors(),
) {
    val message = state.current
    LaunchedEffect(message?.nonce) {
        val m = message ?: return@LaunchedEffect
        delay(m.durationMs)
        state.dismiss(m.nonce)
    }
    AnimatedContent(
        targetState = message,
        transitionSpec = {
            (slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 2 } +
                fadeIn(tween(160)) + scaleIn(initialScale = 0.92f))
                .togetherWith(slideOutVertically(tween(160)) { it / 3 } + fadeOut(tween(160)))
        },
        contentKey = { it?.nonce },
        modifier = modifier,
        label = "pilmilFeedback",
    ) { m ->
        if (m != null) FeedbackPill(m, colors) { state.dismiss(m.nonce) }
    }
}

@Composable
private fun FeedbackPill(m: PilmilFeedbackMessage, colors: PilmilFeedbackColors, onDone: () -> Unit) {
    val accent = when (m.kind) {
        PilmilFeedbackKind.SUCCESS -> colors.success
        PilmilFeedbackKind.WARNING -> colors.warning
        PilmilFeedbackKind.INFO -> colors.info
    }
    val pop = remember(m.nonce) { Animatable(0f) }
    val remaining = remember(m.nonce) { Animatable(1f) }
    LaunchedEffect(m.nonce) { pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
    LaunchedEffect(m.nonce) { remaining.animateTo(0f, tween(m.durationMs.toInt(), easing = LinearEasing)) }
    val shape = RoundedCornerShape(18.dp)
    Surface(
        color = colors.container,
        shape = shape,
        modifier = Modifier
            .widthIn(max = 460.dp)
            .border(1.dp, colors.border, shape)
            .semantics {
                liveRegion = if (m.kind == PilmilFeedbackKind.WARNING) {
                    LiveRegionMode.Assertive
                } else {
                    LiveRegionMode.Polite
                }
            }
            .pilmilShake(if (m.kind == PilmilFeedbackKind.WARNING) m.nonce else 0),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .padding(start = 12.dp, end = if (m.actionLabel != null) 4.dp else 16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                ) {
                    if (m.kind == PilmilFeedbackKind.SUCCESS) {
                        PilmilDrawnCheck(color = accent, size = 14.dp, trigger = m.nonce)
                    } else {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                    }
                }
                Text(
                    m.text,
                    color = colors.text,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 9.dp),
                )
                val action = m.onAction
                if (m.actionLabel != null && action != null) {
                    TextButton(
                        onClick = { action(); onDone() },
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(m.actionLabel, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(remaining.value.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(accent.copy(alpha = 0.55f)),
            )
        }
    }
}

/** Coche qui se dessine d'un trait (validation), relancée à chaque changement de [trigger]. */
@Composable
fun PilmilDrawnCheck(color: Color, size: Dp, trigger: Any? = Unit, strokeWidth: Dp = 2.dp) {
    val progress = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(280)) }
    Canvas(modifier = Modifier.size(size)) {
        val path = Path().apply {
            moveTo(this@Canvas.size.width * 0.18f, this@Canvas.size.height * 0.52f)
            lineTo(this@Canvas.size.width * 0.42f, this@Canvas.size.height * 0.76f)
            lineTo(this@Canvas.size.width * 0.84f, this@Canvas.size.height * 0.26f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * progress.value, partial, true)
        drawPath(partial, color, style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round))
    }
}

/** Le bouton s'enfonce légèrement sous le doigt puis rebondit (à donner la même [interactionSource] qu'au clic). */
fun Modifier.pilmilPressScale(interactionSource: InteractionSource, pressedScale: Float = 0.95f): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pilmilPress",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Secousse horizontale brève (action refusée), à chaque nouvelle valeur non nulle de [trigger]. À coupler à
 * [HapticFeedback.reject].
 */
fun Modifier.pilmilShake(trigger: Int, amplitude: Dp = 4.dp): Modifier = composed {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        offset.snapTo(0f)
        offset.animateTo(
            0f,
            keyframes {
                durationMillis = 320
                1f at 40
                -1f at 100
                0.7f at 160
                -0.5f at 220
                0.2f at 270
            },
        )
    }
    graphicsLayer { translationX = offset.value * amplitude.toPx() }
}

/**
 * Halo qui s'ouvre et s'efface en ([x], [y]) : quelque chose vient de s'accrocher (forme reconnue, repère atteint).
 * À coupler à [HapticFeedback.snap]. [nonce] > 0 relance l'animation.
 */
@Composable
fun PilmilHalo(x: Float, y: Float, nonce: Int, color: Color, modifier: Modifier = Modifier) {
    if (nonce <= 0) return
    val progress = remember(nonce) { Animatable(0f) }
    LaunchedEffect(nonce) { progress.animateTo(1f, tween(520)) }
    Canvas(modifier = modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val center = Offset(x, y)
        val r = 14.dp.toPx() + 34.dp.toPx() * p
        val alpha = (1f - p).coerceIn(0f, 1f)
        drawCircle(color.copy(alpha = 0.9f * alpha), radius = r, center = center, style = Stroke(width = 3.dp.toPx() * (1f - 0.5f * p)))
        drawCircle(color.copy(alpha = 0.25f * alpha), radius = r * 0.55f, center = center)
    }
}
