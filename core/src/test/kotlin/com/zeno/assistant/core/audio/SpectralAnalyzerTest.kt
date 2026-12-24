package com.zeno.assistant.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpectralAnalyzerTest {
    @Test fun silenceHasNoBandEnergy() {
        val analyzer = SpectralAnalyzer()
        val spectrum = analyzer.analyze(ShortArray(512))
        assertEquals(0f, spectrum.rms, 0f)
        assertEquals(0f, spectrum.low, 0.001f)
        assertEquals(0f, spectrum.mid, 0.001f)
        assertEquals(0f, spectrum.high, 0.001f)
    }

    @Test fun lowMidAndHighFrequenciesActivateTheirOwnBands() {
        val low = band(120f)
        val mid = band(1_000f)
        val high = band(4_000f)
        assertTrue(low.low > 0.3f && low.low > low.mid * 2f && low.low > low.high * 2f)
        assertTrue(mid.mid > 0.3f && mid.mid > mid.low * 2f && mid.mid > mid.high * 2f)
        assertTrue(high.high > 0.3f && high.high > high.low * 2f && high.high > high.mid * 2f)
    }

    @Test fun steadyQuietNoiseDoesNotBecomeAFalseTrigger() {
        val analyzer = SpectralAnalyzer()
        val noise = sine(1_000f, 0.002f)
        var result = analyzer.analyze(noise)
        repeat(60) { result = analyzer.analyze(noise) }
        assertTrue(result.mid < 0.1f)
    }

    @Test fun amplitudeFollowsPlaybackPcmAndSettles() {
        val analyzer = AmplitudeAnalyzer()
        val signal = sine(800f, 0.4f)
        var amplitude = 0f
        repeat(10) { amplitude = analyzer.analyze(signal) }
        assertTrue(amplitude > 0.5f)
        repeat(40) { amplitude = analyzer.analyze(ShortArray(512)) }
        assertTrue(amplitude < 0.02f)
    }

    private fun band(frequency: Float): SpectralAnalyzer.Spectrum {
        val analyzer = SpectralAnalyzer()
        val samples = sine(frequency, 0.3f)
        var result = analyzer.analyze(samples)
        repeat(25) { result = analyzer.analyze(samples) }
        return result
    }

    private fun sine(frequency: Float, amplitude: Float): ShortArray = ShortArray(512) { index ->
        (sin(2.0 * PI * frequency * index / 16_000.0) * amplitude * 32767).toInt().toShort()
    }
}
