package com.zunogen.shapelegends

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Haptic presets from the brief: light for UI, medium for claims and blocks, heavy for KOs and Ultimates. */
class Haptics(context: Context, private val strength: () -> Float) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    enum class Level(val ms: Long, val amp: Int) { Light(12, 60), Medium(22, 140), Heavy(40, 255) }

    fun play(level: Level) {
        val s = strength()
        val v = vibrator ?: return
        if (s <= 0.01f || !v.hasVibrator()) return
        val amp = (level.amp * s).toInt().coerceIn(1, 255)
        runCatching { v.vibrate(VibrationEffect.createOneShot(level.ms, if (v.hasAmplitudeControl()) amp else VibrationEffect.DEFAULT_AMPLITUDE)) }
    }
}
