package com.zeno.assistant.core.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Three-band FFT over real PCM16 samples; no random data or prerecorded animation. */
class SpectralAnalyzer(private val sampleRate: Int = 16_000, private val fftSize: Int = 512) {
    init {
        require(sampleRate in 8_000..48_000) { "Unsupported sample rate: $sampleRate" }
        require(fftSize >= 128 && fftSize and (fftSize - 1) == 0) { "FFT size must be a power of two" }
    }

    data class Spectrum(val low: Float, val mid: Float, val high: Float, val rms: Float, val floor: Float)

    private val real = FloatArray(fftSize)
    private val imaginary = FloatArray(fftSize)
    private val window = FloatArray(fftSize) { index -> 0.5f - 0.5f * cos(2.0 * PI * index / (fftSize - 1)).toFloat() }
    private val bitReversal = IntArray(fftSize)
    private val cosines = FloatArray(fftSize / 2)
    private val sines = FloatArray(fftSize / 2)
    private val bandStarts = intArrayOf(0, 0, 0)
    private val bandEnds = intArrayOf(0, 0, 0)
    private val floor = FloatArray(3) { 0.0008f }
    private val smoothed = FloatArray(3)
    private var noiseFloor = 0.0008f
    private var hasSignal = false

    init {
        val bits = Integer.numberOfTrailingZeros(fftSize)
        for (i in 0 until fftSize) bitReversal[i] = Integer.reverse(i) ushr (32 - bits)
        for (i in 0 until fftSize / 2) {
            val angle = -2.0 * PI * i / fftSize
            cosines[i] = cos(angle).toFloat()
            sines[i] = sin(angle).toFloat()
        }
        val limits = intArrayOf(80, 400, 2000, min(7_000, sampleRate / 2))
        for (band in 0..2) {
            bandStarts[band] = max(1, (limits[band] * fftSize / sampleRate.toFloat()).toInt())
            bandEnds[band] = min(fftSize / 2, (limits[band + 1] * fftSize / sampleRate.toFloat()).toInt()).coerceAtLeast(bandStarts[band] + 1)
        }
    }

    fun analyze(samples: ShortArray, length: Int = samples.size): Spectrum {
        require(length in 0..min(samples.size, fftSize))
        var sum = 0.0
        for (i in 0 until fftSize) {
            val sample = if (i < length) samples[i] / 32768f else 0f
            sum += sample * sample
            real[i] = sample * window[i]
            imaginary[i] = 0f
        }
        val rms = sqrt(sum / fftSize).toFloat()
        if (rms < 0.002f || !hasSignal) noiseFloor += (rms - noiseFloor) * 0.04f
        else if (rms < noiseFloor * 2.2f) noiseFloor += (rms - noiseFloor) * 0.01f
        noiseFloor = noiseFloor.coerceIn(0.0002f, 0.04f)
        hasSignal = rms > noiseFloor * 2.5f
        fft()
        for (band in 0..2) {
            var energy = 0.0
            for (i in bandStarts[band] until bandEnds[band]) {
                val re = real[i]
                val im = imaginary[i]
                energy += re * re + im * im
            }
            val magnitude = sqrt(energy) / (fftSize * 0.5f)
            if (magnitude < floor[band] * 1.6f || !hasSignal) floor[band] += (magnitude.toFloat() - floor[band]) * 0.025f
            floor[band] = floor[band].coerceIn(0.00005f, 0.08f)
            val threshold = floor[band] * 1.8f + 0.0003f
            val normalized = ((magnitude.toFloat() - threshold) / (0.18f - threshold)).coerceIn(0f, 1f)
            val curved = normalized * normalized * (3f - 2f * normalized)
            val attack = if (curved > smoothed[band]) 0.42f else 0.13f
            smoothed[band] += (curved - smoothed[band]) * attack
        }
        return Spectrum(smoothed[0], smoothed[1], smoothed[2], rms, noiseFloor)
    }

    fun reset() {
        for (i in floor.indices) floor[i] = 0.0008f
        for (i in smoothed.indices) smoothed[i] = 0f
        noiseFloor = 0.0008f
        hasSignal = false
    }

    private fun fft() {
        for (i in 0 until fftSize) {
            val j = bitReversal[i]
            if (j > i) {
                val temp = real[i]
                real[i] = real[j]
                real[j] = temp
            }
        }
        var length = 2
        while (length <= fftSize) {
            val half = length / 2
            val step = fftSize / length
            var start = 0
            while (start < fftSize) {
                for (j in 0 until half) {
                    val index = start + j
                    val other = index + half
                    val twiddle = j * step
                    val tr = real[other] * cosines[twiddle] - imaginary[other] * sines[twiddle]
                    val ti = real[other] * sines[twiddle] + imaginary[other] * cosines[twiddle]
                    real[other] = real[index] - tr
                    imaginary[other] = imaginary[index] - ti
                    real[index] += tr
                    imaginary[index] += ti
                }
                start += length
            }
            length *= 2
        }
    }
}

/** RMS envelope for real TTS playback PCM. It never synthesizes animation from text timing. */
class AmplitudeAnalyzer(private val frameSize: Int = 512) {
    init { require(frameSize > 0) }
    private var envelope = 0f

    fun analyze(samples: ShortArray, length: Int = samples.size): Float {
        require(length in 0..samples.size)
        if (length == 0) return 0f
        var sum = 0.0
        for (i in 0 until length) {
            val sample = samples[i] / 32768f
            sum += sample * sample
        }
        val rms = sqrt(sum / length).toFloat()
        val target = (rms * 3.8f).coerceIn(0f, 1f)
        envelope += (target - envelope) * if (target > envelope) 0.62f else 0.22f
        return envelope
    }

    fun reset() { envelope = 0f }
}
