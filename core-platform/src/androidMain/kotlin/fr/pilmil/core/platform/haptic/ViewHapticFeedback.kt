package fr.pilmil.core.platform.haptic

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Retour haptique par la vue (`View.performHapticFeedback`) : aucune permission VIBRATE, et respecte le réglage
 * « vibration au toucher » du téléphone. À préférer pour les retours d'interface (Lunaison l'utilise déjà) ;
 * [AndroidHapticFeedback] reste pour les vibrations de cadence (métronome, minuteur).
 */
class ViewHapticFeedback(private val view: View) : HapticFeedback {

    private fun perform(modern: Int, minSdk: Int, fallback: Int) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= minSdk) modern else fallback)
    }

    override fun pulseClick() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    override fun pulseWarning() = reject()

    override fun isSupported(): Boolean = true

    override fun tick() = perform(SEGMENT_FREQUENT_TICK, 34, HapticFeedbackConstants.CLOCK_TICK)

    override fun confirm() = perform(CONFIRM, 30, HapticFeedbackConstants.CONTEXT_CLICK)

    override fun reject() = perform(REJECT, 30, HapticFeedbackConstants.LONG_PRESS)

    override fun snap() = perform(GESTURE_THRESHOLD_ACTIVATE, 34, HapticFeedbackConstants.CONTEXT_CLICK)

    override fun dragStart() = perform(DRAG_START, 34, HapticFeedbackConstants.LONG_PRESS)

    override fun drop() = perform(GESTURE_END, 30, HapticFeedbackConstants.CLOCK_TICK)

    private companion object {
        // Constantes Android récentes (valeurs du SDK), lues ici pour compiler sur tout SDK.
        const val CONFIRM = 16
        const val REJECT = 17
        const val GESTURE_END = 13
        const val GESTURE_THRESHOLD_ACTIVATE = 23
        const val DRAG_START = 25
        const val SEGMENT_FREQUENT_TICK = 27
    }
}
