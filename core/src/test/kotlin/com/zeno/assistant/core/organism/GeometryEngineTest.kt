package com.zeno.assistant.core.organism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class GeometryEngineTest {
    @Test fun eightDropletsHaveCoreAtZeroAndReferenceRadii() {
        val model = LiquidPhysics()
        assertEquals(8, model.droplets.size)
        assertEquals(.42f, target(0, OrganismState.READY, 0f).radius, .0001f)
        assertEquals(.2f, target(1, OrganismState.READY, 0f).radius, .0001f)
        assertEquals(.14f, target(0, OrganismState.DORMANT, 0f).radius, .0001f)
        assertEquals(.02f, target(7, OrganismState.DORMANT, 0f).radius, .0001f)
    }

    @Test fun worldScaleIs159DpAt440AndUniformOnNarrowScreens() {
        val model = LiquidPhysics()
        model.setSize(440f)
        assertEquals(158.865f, model.worldScale(), .01f)
        assertEquals(220f, model.screen(0f, 0f).x, .001f)
        assertEquals(319f, model.screen(0f, 0f).y, .001f)
        model.setSize(320f)
        assertEquals(320f / 440f, model.sceneScale, .0001f)
        assertEquals(158.865f * 320f / 440f, model.worldScale(), .01f)
    }

    @Test fun stateChangesPreservePositionsAndVelocities() {
        val model = LiquidPhysics()
        model.warmup()
        val before = model.droplets.map { listOf(it.x, it.y, it.z, it.vx, it.vy, it.vz, it.r, it.vr) }
        model.setState(OrganismState.UNDERSTANDING)
        model.droplets.forEachIndexed { i, b ->
            assertEquals(before[i][0], b.x, 0f); assertEquals(before[i][1], b.y, 0f); assertEquals(before[i][2], b.z, 0f)
            assertEquals(before[i][3], b.vx, 0f); assertEquals(before[i][4], b.vy, 0f); assertEquals(before[i][5], b.vz, 0f)
            assertEquals(before[i][6], b.r, 0f); assertEquals(before[i][7], b.vr, 0f)
        }
    }

    @Test fun processingShedsShrinkingOrbitingDrops() {
        val first = target(1, OrganismState.PROCESSING, 0f)
        val second = target(2, OrganismState.PROCESSING, 0f)
        assertTrue(first.radius > second.radius)
        assertEquals(.5f, hypot(first.x, first.y / .45f), .0001f)
        assertEquals(55f, first.stiffness, 0f); assertEquals(7f, first.damping, 0f)
    }

    @Test fun executingUsesTurningRingAndErrorSplits() {
        val a = target(1, OrganismState.EXECUTING_TOOLS, 0f)
        val b = target(1, OrganismState.EXECUTING_TOOLS, 1f)
        assertEquals(.6f, hypot(a.x, a.y), .0001f)
        assertTrue(abs(a.x - b.x) > .1f)
        assertEquals(70f, a.stiffness, 0f); assertEquals(8f, a.damping, 0f)
        val ready = target(1, OrganismState.READY, 0f)
        val error = target(1, OrganismState.ERROR, 0f)
        assertEquals(.42f, error.x - ready.x, .0001f)
        assertEquals(-.16f, error.y - ready.y, .0001f)
    }

    @Test fun realLowBandAndPlaybackChangeTargetsWithoutSyntheticVoice() {
        val silent = target(0, OrganismState.LISTENING, 0f, 0f)
        val loud = target(0, OrganismState.LISTENING, 0f, 1f)
        assertTrue(abs(loud.x) > abs(silent.x)); assertTrue(loud.radius > silent.radius)
        val speechSilent = target(0, OrganismState.SPEAKING, 0f, playback = 0f)
        val speechLoud = target(0, OrganismState.SPEAKING, 0f, playback = 1f)
        assertTrue(abs(speechLoud.x) > abs(speechSilent.x))
    }

    @Test fun fixedAccumulatorClampsLongFramesAndUses120Hz() {
        var count = 0
        val stepper = FixedStepper { count++ }
        stepper.advance(10f)
        assertEquals(6, count)
        assertTrue(stepper.accumulator < LiquidPhysics.FIXED_STEP)
        stepper.advance(-1f)
        assertEquals(6, count)
    }

    @Test fun dormantStopsAfterBoundedDirectDismissalAndReducedMotionStopsIdle() {
        val model = LiquidPhysics()
        model.setState(OrganismState.DORMANT)
        assertTrue(model.needsFrame())
        repeat(100) { model.step(LiquidPhysics.FIXED_STEP) }
        assertFalse(model.needsFrame())
        val reduced = LiquidPhysics().apply { reducedMotion = true; warmup() }
        repeat(240) { reduced.step(LiquidPhysics.FIXED_STEP) }
        assertFalse(reduced.needsFrame())
    }
}
