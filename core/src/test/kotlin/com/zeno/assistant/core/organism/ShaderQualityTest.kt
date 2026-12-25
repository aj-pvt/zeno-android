package com.zeno.assistant.core.organism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShaderQualityTest {
    @Test fun shaderKeepsReferenceConstantsAndTransparentPremultipliedHalo() {
        val shader = LiquidShader.SOURCE
        assertTrue(shader.contains("for(int i=0;i<8;i++)"))
        assertTrue(shader.contains(".24")); assertTrue(shader.contains("i<80")); assertTrue(shader.contains("d<.0025")); assertTrue(shader.contains("t+=d*.6"))
        assertTrue(shader.contains("R.y-fragCoord.y")); assertTrue(shader.contains("return vec4(AC*halo,halo)"))
        assertFalse(shader.contains("gl_FragCoord")); assertFalse(shader.contains("fract(")); assertFalse(shader.contains("uniform float L"))
        assertTrue(shader.contains("uniform vec4 B0,B1,B2,B3,B4,B5,B6,B7")); assertTrue(shader.contains("B0.w*1.6"))
    }

    @Test fun automaticQualityLowersOnlyAfterSustainedSlowFrames() {
        val quality = ShaderQuality()
        repeat(59) { quality.frame(30f) }
        assertEquals(1f, quality.scale, 0f)
        quality.frame(30f); assertEquals(.75f, quality.scale, 0f)
        repeat(150) { quality.frame(30f) }
        assertEquals(64, quality.marchSteps)
        repeat(150) { quality.frame(30f) }
        assertEquals(.5f, quality.scale, 0f)
        repeat(150) { quality.frame(30f) }
        assertEquals(48, quality.marchSteps)
    }

    @Test fun manualSettingsDisableAutomaticLoweringAndFastFramesDoNotLower() {
        val quality = ShaderQuality()
        repeat(200) { quality.frame(16.7f) }
        assertEquals(1f, quality.scale, 0f); assertEquals(80, quality.marchSteps)
        quality.setScale(.5f); quality.setMarchSteps(48)
        repeat(200) { quality.frame(30f) }
        assertFalse(quality.automatic); assertEquals(.5f, quality.scale, 0f); assertEquals(48, quality.marchSteps)
    }
}
