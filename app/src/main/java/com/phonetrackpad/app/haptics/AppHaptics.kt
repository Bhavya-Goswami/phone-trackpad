package com.phonetrackpad.app.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticPattern {
    CLICK,
    RIGHT_CLICK,
    SCROLL_TICK,
    PAIR,
    DISCONNECT,
    ERROR,
    GESTURE
}

class AppHaptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(VibratorManager::class.java)
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    var enabled: Boolean = true

    fun play(pattern: HapticPattern) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val effect = when (pattern) {
            HapticPattern.CLICK ->
                predefinedOrFallback(VibrationEffect.EFFECT_CLICK, 18L)
            HapticPattern.RIGHT_CLICK ->
                VibrationEffect.createOneShot(28, 180)
            HapticPattern.SCROLL_TICK ->
                predefinedOrFallback(VibrationEffect.EFFECT_TICK, 10L)
            HapticPattern.PAIR ->
                VibrationEffect.createWaveform(longArrayOf(0, 40, 40, 40), -1)
            HapticPattern.DISCONNECT ->
                VibrationEffect.createOneShot(50, 120)
            HapticPattern.ERROR ->
                VibrationEffect.createWaveform(longArrayOf(0, 60, 50, 60), -1)
            HapticPattern.GESTURE ->
                predefinedOrFallback(VibrationEffect.EFFECT_HEAVY_CLICK, 35L)
        }
        v.vibrate(effect)
    }

    private fun predefinedOrFallback(id: Int, fallbackDurationMs: Long): VibrationEffect =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(id)
        } else {
            VibrationEffect.createOneShot(fallbackDurationMs, 160)
        }
}
