package fr.pilmil.core.platform.haptic

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Implémentation Android du retour haptique via VibratorManager / Vibrator.
 *
 * Chaque retour du vocabulaire commun utilise, du plus fin au plus simple : une composition de primitives (Android
 * 11+, si le moteur les gère), un effet prédéfini (Android 10+), sinon une impulsion courte. [isEnabled] permet à
 * l'appli de couper les vibrations (réglage utilisateur) sans changer ses appels.
 */
class AndroidHapticFeedback(
    context: Context,
    private val isEnabled: () -> Boolean = { true },
) : HapticFeedback {

    private val vibrator: Vibrator? = resolveVibrator(context)

    private fun ready(): Vibrator? = vibrator?.takeIf { it.hasVibrator() && isEnabled() }

    override fun pulseClick() {
        val v = ready() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(30L)
        }
    }

    override fun pulseWarning() {
        val v = ready() ?: return
        v.vibrate(VibrationEffect.createOneShot(150L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    override fun isSupported(): Boolean = vibrator?.hasVibrator() == true

    override fun tick() = play(
        primitives = intArrayOf(PRIMITIVE_TICK),
        scales = floatArrayOf(0.5f),
        predefined = EFFECT_TICK,
        fallbackMs = 8L,
    )

    override fun confirm() = play(
        primitives = intArrayOf(PRIMITIVE_CLICK, PRIMITIVE_CLICK),
        scales = floatArrayOf(0.7f, 0.9f),
        delaysMs = intArrayOf(0, 70),
        predefined = EFFECT_DOUBLE_CLICK,
        fallbackMs = 25L,
    )

    override fun reject() = play(
        primitives = intArrayOf(PRIMITIVE_THUD),
        scales = floatArrayOf(0.8f),
        predefined = EFFECT_HEAVY_CLICK,
        fallbackMs = 45L,
    )

    override fun snap() = play(
        primitives = intArrayOf(PRIMITIVE_QUICK_RISE, PRIMITIVE_CLICK),
        scales = floatArrayOf(0.4f, 0.8f),
        delaysMs = intArrayOf(0, 20),
        predefined = EFFECT_CLICK,
        fallbackMs = 20L,
    )

    override fun dragStart() = play(
        primitives = intArrayOf(PRIMITIVE_LOW_TICK, PRIMITIVE_CLICK),
        scales = floatArrayOf(0.6f, 0.5f),
        delaysMs = intArrayOf(0, 30),
        predefined = EFFECT_HEAVY_CLICK,
        fallbackMs = 30L,
    )

    override fun drop() = play(
        primitives = intArrayOf(PRIMITIVE_TICK),
        scales = floatArrayOf(0.8f),
        predefined = EFFECT_TICK,
        fallbackMs = 12L,
    )

    // Les primitives passent par un IntArray : lint ne voit plus qu'elles viennent des constantes PRIMITIVE_*.
    @SuppressLint("WrongConstant")
    private fun play(
        primitives: IntArray,
        scales: FloatArray,
        predefined: Int,
        fallbackMs: Long,
        delaysMs: IntArray = IntArray(primitives.size),
    ) {
        val v = ready() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && v.areAllPrimitivesSupported(*primitives)) {
            val composition = VibrationEffect.startComposition()
            for (i in primitives.indices) composition.addPrimitive(primitives[i], scales[i], delaysMs[i])
            v.vibrate(composition.compose())
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(predefined))
            return
        }
        v.vibrate(VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private companion object {
        // Valeurs des constantes Android (lues ici pour compiler et tester sur toute version du SDK).
        const val PRIMITIVE_CLICK = 1
        const val PRIMITIVE_THUD = 2
        const val PRIMITIVE_QUICK_RISE = 4
        const val PRIMITIVE_TICK = 7
        const val PRIMITIVE_LOW_TICK = 8
        const val EFFECT_CLICK = 0
        const val EFFECT_DOUBLE_CLICK = 1
        const val EFFECT_TICK = 2
        const val EFFECT_HEAVY_CLICK = 5

        fun resolveVibrator(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
