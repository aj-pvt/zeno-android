package com.zeno.assistant.core.organism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrganismControllerTest {
    @Test fun twelveDistinctPhysicalStates() {
        assertEquals(12, OrganismState.entries.size)
        assertEquals(12, OrganismState.entries.map { it.profile }.toSet().size)
        assertEquals(12, OrganismState.entries.map { it.haptic }.toSet().size)
    }

    @Test fun dormantNeverSchedulesAFrameLoop() {
        val controller = OrganismController()
        assertFalse(controller.needsFrame())
        assertFalse(controller.advance(0))
        assertFalse(controller.advance(1_000_000_000L))
        assertFalse(controller.needsFrame())
    }

    @Test fun wakingAutomaticallySettlesIntoReady() {
        val controller = OrganismController()
        controller.transitionTo(OrganismState.WAKING)
        runFrames(controller, 180)
        assertEquals(OrganismState.READY, controller.state)
        assertFalse(controller.needsFrame())
    }

    @Test fun dismissalAutomaticallyReturnsToDormant() {
        val controller = OrganismController(OrganismState.READY)
        controller.transitionTo(OrganismState.DISMISSAL)
        runFrames(controller, 180)
        assertEquals(OrganismState.DORMANT, controller.state)
        assertFalse(controller.needsFrame())
    }

    @Test fun interruptionImmediatelyClearsAllLiveSignals() {
        val controller = OrganismController(OrganismState.LISTENING)
        controller.setMicrophoneEnergy(0.8f, 0.6f, 0.4f)
        controller.transitionTo(OrganismState.SPEAKING)
        controller.setPlaybackAmplitude(0.9f)
        controller.transitionTo(OrganismState.EXECUTING_TOOLS)
        controller.setToolProgress(0, 0.5f)
        controller.transitionTo(OrganismState.INTERRUPTED)
        assertEquals(0f, controller.lowEnergy, 0f)
        assertEquals(0f, controller.midEnergy, 0f)
        assertEquals(0f, controller.highEnergy, 0f)
        assertEquals(0f, controller.playbackAmplitude, 0f)
        assertEquals(0f, controller.activity, 0f)
        assertFalse(controller.hasActiveTool())
    }

    @Test fun transitionsAreInterruptibleAndBounded() {
        val controller = OrganismController()
        controller.transitionTo(OrganismState.WAKING)
        runFrames(controller, 8)
        controller.transitionTo(OrganismState.ERROR)
        runFrames(controller, 7)
        controller.transitionTo(OrganismState.SPEAKING)
        runFrames(controller, 120)
        assertEquals(OrganismState.SPEAKING, controller.state)
        for (value in controller.values) assertTrue(value.isFinite() && value in -0.8f..1.3f)
    }

    @Test fun processingWithoutRealActivityStopsAnimating() {
        val controller = OrganismController(OrganismState.PROCESSING)
        runFrames(controller, 180)
        assertEquals(0f, controller.activity, 0f)
        assertFalse(controller.needsFrame())
    }

    @Test fun toolProgressIsAcceptedOnlyInExecutingState() {
        val controller = OrganismController(OrganismState.READY)
        controller.setToolProgress(0, 0.5f)
        assertFalse(controller.hasActiveTool())
        controller.transitionTo(OrganismState.EXECUTING_TOOLS)
        controller.setToolProgress(0, 0.5f)
        assertTrue(controller.hasActiveTool())
        controller.setToolProgress(0, -1f)
        assertFalse(controller.hasActiveTool())
        controller.setToolProgress(1, 1f)
        assertFalse(controller.hasActiveTool())
    }

    @Test fun completionProducesOneBoundedPulse() {
        val controller = OrganismController(OrganismState.READY)
        controller.transitionTo(OrganismState.COMPLETED)
        controller.advance(0)
        runFrames(controller, 18)
        assertTrue(controller.completionPulse > 0.5f)
        runFrames(controller, 120, startNanos = 300_000_000L)
        assertEquals(0f, controller.completionPulse, 0f)
        assertFalse(controller.needsFrame())
    }

    @Test fun listeningSilenceSettlesAfterEnergyStops() {
        val controller = OrganismController(OrganismState.LISTENING)
        controller.advance(0)
        controller.setMicrophoneEnergy(1f, 1f, 1f)
        assertTrue(controller.needsFrame())
        runFrames(controller, 180)
        assertEquals(0f, controller.lowEnergy, 0.001f)
        assertFalse(controller.needsFrame())
    }

    private fun runFrames(controller: OrganismController, count: Int, startNanos: Long = 0L) {
        for (i in 0..count) controller.advance(startNanos + i * 16_666_667L)
    }
}
