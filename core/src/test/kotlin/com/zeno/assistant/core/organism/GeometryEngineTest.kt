package com.zeno.assistant.core.organism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class GeometryEngineTest {
    @Test fun geometryIsDeterministicAndReusesBuffers() {
        val engine = GeometryEngine()
        val controller = OrganismController(OrganismState.READY)
        val frame = GeometryFrame()
        engine.update(controller, 1.25f, frame)
        val void = frame.void.copyOf()
        val sheet = frame.sheets[0].vertices.copyOf()
        engine.update(controller, 1.25f, frame)
        assertTrue(void.contentEquals(frame.void))
        assertTrue(sheet.contentEquals(frame.sheets[0].vertices))
    }

    @Test fun voidIsIrregularAndClosesInDormant() {
        val engine = GeometryEngine()
        val frame = GeometryFrame()
        val ready = OrganismController(OrganismState.READY)
        engine.update(ready, 0f, frame)
        val readyRadii = radii(frame.void)
        assertTrue(readyRadii.max() - readyRadii.min() > 0.05f)
        val dormant = OrganismController(OrganismState.DORMANT)
        engine.update(dormant, 0f, frame)
        val dormantRadii = radii(frame.void)
        assertTrue(readyRadii.max() > dormantRadii.max() * 3f)
    }

    @Test fun microphoneBandsChangeActualGeometry() {
        val engine = GeometryEngine()
        val controller = OrganismController(OrganismState.LISTENING)
        val frame = GeometryFrame()
        engine.update(controller, 1f, frame)
        val baseline = frame.sheets[0].vertices.copyOf()
        controller.setMicrophoneEnergy(1f, 0f, 0f)
        engine.update(controller, 1f, frame)
        assertFalse(baseline.contentEquals(frame.sheets[0].vertices))
        val low = frame.sheets[0].vertices.copyOf()
        controller.setMicrophoneEnergy(0f, 1f, 0f)
        engine.update(controller, 1f, frame)
        assertFalse(low.contentEquals(frame.sheets[0].vertices))
        val mid = frame.sheets[0].vertices.copyOf()
        controller.setMicrophoneEnergy(0f, 0f, 1f)
        engine.update(controller, 1f, frame)
        assertFalse(mid.contentEquals(frame.sheets[0].vertices))
    }

    @Test fun allGeometryRemainsFiniteAcrossStates() {
        val engine = GeometryEngine()
        val frame = GeometryFrame()
        for (state in OrganismState.entries) {
            val controller = OrganismController(state)
            engine.update(controller, 0.75f, frame)
            for (value in frame.void) assertTrue(value.isFinite())
            for (sheet in frame.sheets) for (value in sheet.vertices) assertTrue(value.isFinite())
            for (fragment in frame.fragments) for (value in fragment.vertices) assertTrue(value.isFinite())
            for (filament in frame.filaments) for (value in filament.vertices) assertTrue(value.isFinite())
        }
    }

    @Test fun errorDisconnectsOneFilament() {
        val engine = GeometryEngine()
        val frame = GeometryFrame()
        val controller = OrganismController(OrganismState.ERROR)
        engine.update(controller, 0f, frame)
        assertEquals(0.47f, frame.filaments[5].reach, 0.001f)
        assertTrue(frame.filaments[0].reach > frame.filaments[5].reach)
    }

    private fun radii(points: FloatArray): List<Float> = (points.indices step 2).map { hypot(points[it] + 0.045f, points[it + 1] - 0.025f) }
}
