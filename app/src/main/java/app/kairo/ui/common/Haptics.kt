package app.kairo.ui.common

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Kairo's haptics, provided as Compose's LocalHapticFeedback for the whole app. Compose's default
 * goes through the view's touch feedback, which some phones (vivo, owner 2026-11-30) barely or
 * never play; this drives the vibrator with Android's predefined effects instead:
 * tick = tab change, uncheck, small steps · click = check, add, save, update · double = delete.
 */
class KairoHaptics(context: Context) : HapticFeedback {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val effect = when (hapticFeedbackType) {
            HapticFeedbackType.SegmentTick, HapticFeedbackType.SegmentFrequentTick, HapticFeedbackType.TextHandleMove,
            HapticFeedbackType.ToggleOff, HapticFeedbackType.KeyboardTap, HapticFeedbackType.VirtualKey -> VibrationEffect.EFFECT_TICK
            HapticFeedbackType.Reject -> VibrationEffect.EFFECT_DOUBLE_CLICK
            HapticFeedbackType.LongPress, HapticFeedbackType.GestureEnd -> VibrationEffect.EFFECT_HEAVY_CLICK
            else -> VibrationEffect.EFFECT_CLICK // ToggleOn, Confirm, ContextClick
        }
        runCatching { vibrator.vibrate(VibrationEffect.createPredefined(effect)) }
    }
}
