package africa.wano.nativeapp

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/** One crisp click. The view's own haptic is ignored on phones that switch "touch feedback" off, so the vibrator is driven directly (VIBRATE permission). */
object Haptic {
    fun tick(ctx: Context, view: View) {
        try {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)) else if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(28, 255)) else @Suppress("DEPRECATION") v.vibrate(18)
                return
            }
        } catch (e: Exception) { }
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
    }
}
