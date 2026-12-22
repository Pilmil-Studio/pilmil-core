package fr.pilmil.core.designsystem.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.pilmil.core.designsystem.PilmilColors
import fr.pilmil.core.platform.haptic.HapticFeedback
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SWIPE_DEADZONE_PX = 30f
private const val DISABLED_CONTENT_ALPHA = 0.38f
internal val DefaultSwipeLeftColor = Color(0xFF757575)

/**
 * Calcule la couleur d'arrière-plan révélée pendant le balayage selon la direction et la progression
 * vers [thresholdPx]. Retourne [Color.Transparent] si la carte est désactivée ou dans la zone morte.
 */
internal fun computeSwipeBackgroundColor(
    offsetPx: Float,
    thresholdPx: Float,
    swipeRightColor: Color,
    swipeLeftColor: Color,
    enabled: Boolean,
): Color {
    if (!enabled || thresholdPx <= 0f || abs(offsetPx) <= SWIPE_DEADZONE_PX) {
        return Color.Transparent
    }
    val progress = (abs(offsetPx) / thresholdPx).coerceIn(0.2f, 1f)
    val baseColor = if (offsetPx > 0f) swipeRightColor else swipeLeftColor
    return baseColor.copy(alpha = baseColor.alpha * progress)
}

/**
 * Construit la liste des actions d'accessibilité personnalisées exposées à TalkBack et au clavier.
 * Vide lorsque [enabled] est faux afin qu'aucune action ne reste activable sur une carte désactivée.
 */
internal fun buildSwipeAccessibilityActions(
    enabled: Boolean,
    onSwipeRight: (() -> Unit)?,
    swipeRightLabel: String?,
    onSwipeLeft: (() -> Unit)?,
    swipeLeftLabel: String?,
): List<CustomAccessibilityAction> {
    if (!enabled) return emptyList()
    return buildList {
        if (onSwipeRight != null && swipeRightLabel != null) {
            add(CustomAccessibilityAction(swipeRightLabel) { onSwipeRight(); true })
        }
        if (onSwipeLeft != null && swipeLeftLabel != null) {
            add(CustomAccessibilityAction(swipeLeftLabel) { onSwipeLeft(); true })
        }
    }
}

/**
 * Suit l'appairage `KeyDown` -> `KeyUp` des flèches gauche/droite sur la carte elle-même.
 * Empêche qu'un `KeyUp` consécutif à un déplacement de focus depuis un voisin ou émis par un
 * descendant focalisé ne déclenche involontairement une action de balayage.
 */
internal class SwipeKeyTracker {
    var armedKey: Key? = null
        private set

    fun reset() {
        armedKey = null
    }

    fun onKeyEvent(
        enabled: Boolean,
        isFocused: Boolean,
        key: Key,
        eventType: KeyEventType,
        onSwipeRight: (() -> Unit)?,
        onSwipeLeft: (() -> Unit)?,
        onTriggered: () -> Unit = {},
    ): Boolean {
        if (!enabled || !isFocused) {
            armedKey = null
            return false
        }
        val hasAction = when (key) {
            Key.DirectionRight -> onSwipeRight != null
            Key.DirectionLeft -> onSwipeLeft != null
            else -> false
        }
        if (!hasAction) return false

        return when (eventType) {
            KeyEventType.KeyDown -> {
                armedKey = key
                true
            }
            KeyEventType.KeyUp -> {
                val wasArmed = armedKey == key
                armedKey = null
                if (!wasArmed) return false
                onTriggered()
                if (key == Key.DirectionRight) onSwipeRight?.invoke() else onSwipeLeft?.invoke()
                true
            }
            else -> false
        }
    }
}

/**
 * Carte interactive à balayage horizontal (Swipeable Card) avec retours haptiques magnétiques.
 * Conçue pour une ergonomie à un seul pouce, sans latence et fluide à 120 Hz.
 *
 * Accessibilité : un balayage n'est pas faisable avec TalkBack, donc chaque callback fourni
 * est aussi exposé comme action personnalisée ; elle n'est créée que si son libellé est
 * fourni (le design system ne porte aucune chaîne localisée). Au clavier, les flèches
 * gauche/droite déclenchent les mêmes actions lorsque la carte est focalisée et active.
 *
 * @param haptic Moteur haptique multiplateforme pour les clics de crantage
 * @param onSwipeRight Action déclenchée si le balayage dépasse le seuil droit
 * @param onSwipeLeft Action déclenchée si le balayage dépasse le seuil gauche
 * @param swipeRightLabel Libellé localisé de l'action de droite pour les services d'accessibilité
 * @param swipeLeftLabel Libellé localisé de l'action de gauche pour les services d'accessibilité
 * @param containerColor Fond de la carte (arrière-plan révélé au balayage) ; passer
 * `MaterialTheme.colorScheme.*` pour suivre le thème de l'application
 * @param surfaceColor Couleur de la surface déplaçable
 * @param contentColor Couleur du contenu
 * @param enabled Active ou désactive le balayage, le focus clavier et les actions d'accessibilité
 * @param swipeRightColor Couleur révélée lors du balayage vers la droite (contraste >= 3:1 recommandé)
 * @param swipeLeftColor Couleur révélée lors du balayage vers la gauche (contraste >= 3:1 recommandé)
 * @param content Contenu de la carte
 */
@Composable
fun PilmilSwipeableCard(
    modifier: Modifier = Modifier,
    haptic: HapticFeedback? = null,
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    thresholdDp: Float = 90f,
    swipeRightLabel: String? = null,
    swipeLeftLabel: String? = null,
    containerColor: Color = PilmilColors.DarkContainer,
    surfaceColor: Color = PilmilColors.DarkSurface,
    contentColor: Color = PilmilColors.PaperLight,
    enabled: Boolean = true,
    swipeRightColor: Color = PilmilColors.LifeGreen,
    swipeLeftColor: Color = DefaultSwipeLeftColor,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { thresholdDp.dp.toPx() }
    val scope = rememberCoroutineScope()

    // Muté de façon synchrone à chaque delta de drag : une coroutine par delta serait trop lente
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var isFocused by remember { mutableStateOf(false) }
    val keyTracker = remember { SwipeKeyTracker() }
    // Non observable : seul onDragStarted le lit, aucune recomposition n'est utile
    val returnJob = remember { arrayOfNulls<Job>(1) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            returnJob[0]?.cancel()
            offsetPx = 0f
            isFocused = false
            keyTracker.reset()
        }
    }

    // Mémorise si le cran haptique a déjà vibré pour ce geste
    var hasTriggeredHapticRight by remember { mutableStateOf(false) }
    var hasTriggeredHapticLeft by remember { mutableStateOf(false) }

    val draggableState = rememberDraggableState { delta ->
        if (!enabled) return@rememberDraggableState
        val newOffset = offsetPx + delta
        offsetPx = newOffset

        // Détection du passage de seuil vers la droite
        if (newOffset >= thresholdPx && !hasTriggeredHapticRight) {
            haptic?.pulseClick()
            hasTriggeredHapticRight = true
        } else if (newOffset < thresholdPx && hasTriggeredHapticRight) {
            hasTriggeredHapticRight = false
        }

        // Détection du passage de seuil vers la gauche
        if (newOffset <= -thresholdPx && !hasTriggeredHapticLeft) {
            haptic?.pulseClick()
            hasTriggeredHapticLeft = true
        } else if (newOffset > -thresholdPx && hasTriggeredHapticLeft) {
            hasTriggeredHapticLeft = false
        }
    }

    // Le geste de balayage est inaccessible à TalkBack et au clavier : on expose les mêmes actions
    val swipeActions = buildSwipeAccessibilityActions(
        enabled = enabled,
        onSwipeRight = onSwipeRight,
        swipeRightLabel = swipeRightLabel,
        onSwipeLeft = onSwipeLeft,
        swipeLeftLabel = swipeLeftLabel,
    )

    val hasSwipeAction = onSwipeRight != null || onSwipeLeft != null
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .onFocusChanged {
                isFocused = it.isFocused
                if (!it.isFocused) keyTracker.reset()
            }
            .focusable(enabled = enabled && hasSwipeAction)
            .onKeyEvent { event ->
                keyTracker.onKeyEvent(
                    enabled = enabled,
                    isFocused = isFocused,
                    key = event.key,
                    eventType = event.type,
                    onSwipeRight = onSwipeRight,
                    onSwipeLeft = onSwipeLeft,
                    onTriggered = { haptic?.pulseWarning() },
                )
            }
            .semantics(mergeDescendants = true) {
                if (!enabled) disabled()
                this.customActions = swipeActions
            }
    ) {
        // Arrière-plan révélateur selon la direction
        val backgroundColor = computeSwipeBackgroundColor(
            offsetPx = offsetPx,
            thresholdPx = thresholdPx,
            swipeRightColor = swipeRightColor,
            swipeLeftColor = swipeLeftColor,
            enabled = enabled,
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(backgroundColor)
        )

        val focusBorderModifier = if (isFocused && enabled) {
            Modifier.border(width = 2.dp, color = contentColor.copy(alpha = 0.85f), shape = shape)
        } else {
            Modifier
        }

        // Carte déplaçable avec physique de ressort fluide (ou retour instantané si animations coupées)
        Surface(
            modifier = Modifier
                .offset { IntOffset(offsetPx.roundToInt(), 0) }
                .graphicsLayer { alpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA }
                .then(focusBorderModifier)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStarted = {
                        returnJob[0]?.cancel()
                        hasTriggeredHapticRight = false
                        hasTriggeredHapticLeft = false
                    },
                    onDragStopped = {
                        val finalOffset = offsetPx
                        if (enabled && finalOffset >= thresholdPx && onSwipeRight != null) {
                            haptic?.pulseWarning()
                            onSwipeRight()
                        } else if (enabled && finalOffset <= -thresholdPx && onSwipeLeft != null) {
                            haptic?.pulseWarning()
                            onSwipeLeft()
                        }
                        if (!ValueAnimator.areAnimatorsEnabled()) {
                            offsetPx = 0f
                        } else {
                            // Retour élastique immédiat
                            returnJob[0] = scope.launch {
                                animate(
                                    initialValue = offsetPx,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { value, _ -> offsetPx = value }
                            }
                        }
                    }
                ),
            shape = shape,
            color = surfaceColor,
            contentColor = contentColor
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}
