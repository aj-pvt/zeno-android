package com.zeno.assistant.haptics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.zeno.assistant.core.organism.HapticSignature

/** Feature-detected primitives with a documented waveform fallback; never claims unsupported support. */
@SuppressLint("WrongConstant") // Dynamic arrays contain only the Android primitive constants below.
class HapticEngine(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    var enabled = true

    val primitiveSupport: String
        get() {
            val device = vibrator ?: return "UNAVAILABLE"
            if (!device.hasVibrator()) return "UNAVAILABLE"
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val primitives = intArrayOf(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                try {
                    val supported = primitives.count { device.areAllPrimitivesSupported(it) }
                    when (supported) { 4 -> "COMPOSITION"; 0 -> "WAVEFORM FALLBACK"; else -> "PARTIAL / FALLBACK" }
                } catch (_: Exception) { "WAVEFORM FALLBACK" }
            } else "WAVEFORM FALLBACK"
        }

    fun play(signature: HapticSignature) {
        if (!enabled || signature == HapticSignature.NONE) return
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val primitives = pattern(signature)
            try {
                if (device.areAllPrimitivesSupported(*primitives)) {
                    val composition = VibrationEffect.startComposition()
                    for (primitive in primitives) composition.addPrimitive(primitive, 0.75f)
                    device.vibrate(composition.compose())
                    return
                }
            } catch (_: Exception) { /* OEM primitive mismatch: use the waveform fallback. */ }
        }
        val timings = when (signature) {
            HapticSignature.WAKE -> longArrayOf(0, 14, 18, 18)
            HapticSignature.LISTENING, HapticSignature.READY, HapticSignature.UNDERSTANDING -> longArrayOf(0, 8)
            HapticSignature.TOOLS -> longArrayOf(0, 10)
            HapticSignature.INTERRUPTION -> longArrayOf(0, 9, 35, 9)
            HapticSignature.COMPLETION -> longArrayOf(0, 18)
            HapticSignature.ERROR -> longArrayOf(0, 10, 45, 10)
            else -> longArrayOf(0, 6)
        }
        val amplitudes = IntArray(timings.size) { if (it % 2 == 0) 0 else 170 }
        val fallback = if (device.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amplitudes, -1) else VibrationEffect.createWaveform(timings, -1)
        device.vibrate(fallback)
    }

    private fun pattern(signature: HapticSignature): IntArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) when (signature) {
        HapticSignature.WAKE -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, VibrationEffect.Composition.PRIMITIVE_CLICK)
        HapticSignature.LISTENING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.READY, HapticSignature.UNDERSTANDING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.PROCESSING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.TOOLS -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.SPEAKING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.INTERRUPTION -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.COMPLETION -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_CLICK)
        HapticSignature.ERROR -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.DISMISSAL -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.NONE -> intArrayOf()
    } else intArrayOf()
}
