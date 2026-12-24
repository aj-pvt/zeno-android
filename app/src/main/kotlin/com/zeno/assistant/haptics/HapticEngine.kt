package com.zeno.assistant.haptics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.zeno.assistant.core.organism.HapticSignature

/** Feature-detected primitives with a documented one-shot fallback; never claims unsupported support. */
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
                    when (supported) { 4 -> "COMPOSITION"; 0 -> "ONE-SHOT FALLBACK"; else -> "PARTIAL / FALLBACK" }
                } catch (_: Exception) { "ONE-SHOT FALLBACK" }
            } else "ONE-SHOT FALLBACK"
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
            } catch (_: Exception) { /* OEM primitive mismatch: use the one-shot fallback. */ }
        }
        val duration = when (signature) {
            HapticSignature.WAKE -> 22L
            HapticSignature.LISTENING, HapticSignature.READY, HapticSignature.UNDERSTANDING -> 8L
            HapticSignature.TOOLS, HapticSignature.INTERRUPTION -> 14L
            HapticSignature.COMPLETION -> 28L
            HapticSignature.ERROR -> 18L
            else -> 6L
        }
        device.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun pattern(signature: HapticSignature): IntArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) when (signature) {
        HapticSignature.WAKE -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.LISTENING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.READY, HapticSignature.UNDERSTANDING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.PROCESSING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.TOOLS -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK)
        HapticSignature.SPEAKING -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.INTERRUPTION -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_CLICK)
        HapticSignature.COMPLETION -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
        HapticSignature.ERROR -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK)
        HapticSignature.DISMISSAL -> intArrayOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        HapticSignature.NONE -> intArrayOf()
    } else intArrayOf()
}
