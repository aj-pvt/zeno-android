package com.zeno.assistant.core.organism

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Reusable geometry buffers. Coordinates are normalized; no Android or allocation-dependent code here. */
class GeometryFrame {
    val void = FloatArray(VOID_POINTS * 2)
    val sheets = Array(SHEET_COUNT) { SheetBuffer() }
    val fragments = Array(FRAGMENT_COUNT) { FragmentBuffer() }
    val filaments = Array(FILAMENT_COUNT) { FilamentBuffer() }
    val tools = Array(OrganismController.MAX_TOOLS) { FilamentBuffer() }
    var voidDepth = 0f
    var signal = 0f

    class SheetBuffer {
        val vertices = FloatArray(SHEET_RINGS * SHEET_SEGMENTS * 2)
        val shade = FloatArray(SHEET_RINGS)
    }

    class FragmentBuffer {
        val vertices = FloatArray(FRAGMENT_POINTS * 2)
        var centerX = 0f
        var centerY = 0f
        var rotation = 0f
    }

    class FilamentBuffer {
        val vertices = FloatArray(FILAMENT_POINTS * 2)
        var reach = 0f
    }

    companion object {
        const val VOID_POINTS = 64
        const val SHEET_COUNT = 4
        const val SHEET_RINGS = 6
        const val SHEET_SEGMENTS = 28
        const val FRAGMENT_COUNT = 9
        const val FRAGMENT_POINTS = 9
        const val FILAMENT_COUNT = 9
        const val FILAMENT_POINTS = 28
    }
}

class GeometryEngine {
    private val tau = (PI * 2.0).toFloat()
    private val filamentTaper = FloatArray(GeometryFrame.FILAMENT_POINTS) { index -> sin(index / (GeometryFrame.FILAMENT_POINTS - 1f) * PI.toFloat()) }
    private val sheetDefinitions = arrayOf(
        Sheet(-2.92f, 1.92f, 0.34f, 0.82f, 0.08f, -0.09f, 0),
        Sheet(-0.85f, 1.82f, 0.30f, 0.87f, -0.02f, 0.05f, 1),
        Sheet(1.06f, 1.62f, 0.33f, 0.74f, 0.07f, 0.08f, 2),
        Sheet(2.66f, 1.28f, 0.28f, 0.68f, -0.04f, -0.03f, 3),
    )
    private val sheetCache = Array(sheetDefinitions.size) { index ->
        val s = sheetDefinitions[index]
        Array(GeometryFrame.SHEET_SEGMENTS) { segment ->
            val t = segment / (GeometryFrame.SHEET_SEGMENTS - 1f)
            val angle = s.start + s.sweep * t
            val edge = sin(t * PI.toFloat()).coerceAtLeast(0f)
            Trig(angle, cos(angle), sin(angle), cos(angle * 3f), sin(angle * 3f), cos(angle * 5f), sin(angle * 5f), cos(angle * 8f), sin(angle * 8f), edge)
        }
    }
    private val voidCache = Array(GeometryFrame.VOID_POINTS) { index ->
        val a = index / GeometryFrame.VOID_POINTS.toFloat() * tau
        Trig(a, cos(a), sin(a), cos(a * 3f), sin(a * 3f), cos(a * 5f), sin(a * 5f), cos(a * 8f), sin(a * 8f), 1f)
    }
    private val fragmentDefinitions = arrayOf(
        Fragment(-0.68f, -0.52f, 0.31f, 0.25f, -0.18f, 0),
        Fragment(-0.18f, -0.83f, 0.22f, 0.17f, 0.18f, 1),
        Fragment(0.56f, -0.58f, 0.27f, 0.29f, 0.34f, 2),
        Fragment(0.85f, -0.08f, 0.19f, 0.30f, 0.08f, 3),
        Fragment(0.67f, 0.52f, 0.28f, 0.23f, -0.19f, 4),
        Fragment(0.14f, 0.82f, 0.24f, 0.20f, 0.24f, 5),
        Fragment(-0.53f, 0.66f, 0.35f, 0.25f, -0.27f, 6),
        Fragment(-0.89f, 0.10f, 0.19f, 0.25f, 0.13f, 7),
        Fragment(-0.66f, -0.02f, 0.10f, 0.13f, -0.42f, 8),
    )
    private val fragmentCache = Array(fragmentDefinitions.size) { index ->
        val f = fragmentDefinitions[index]
        val shape = fragmentShapes[index]
        Array(GeometryFrame.FRAGMENT_POINTS) { point ->
            Pair(shape[point * 2] * f.rx, shape[point * 2 + 1] * f.ry)
        }
    }
    private val filamentDefinitions = arrayOf(
        Filament(-0.22f, -0.18f, -0.43f, -0.10f, -0.52f, -0.38f, -0.64f, -0.47f),
        Filament(-0.08f, -0.25f, -0.16f, -0.43f, -0.09f, -0.66f, -0.13f, -0.75f),
        Filament(0.19f, -0.20f, 0.32f, -0.34f, 0.36f, -0.56f, 0.52f, -0.60f),
        Filament(0.29f, -0.01f, 0.48f, 0.02f, 0.65f, -0.12f, 0.81f, -0.13f),
        Filament(0.22f, 0.21f, 0.40f, 0.22f, 0.48f, 0.41f, 0.64f, 0.48f),
        Filament(0.06f, 0.27f, 0.03f, 0.47f, 0.18f, 0.62f, 0.18f, 0.78f),
        Filament(-0.83f, 0.13f, -0.64f, 0.20f, -0.62f, 0.46f, -0.48f, 0.62f),
        Filament(-0.29f, 0.05f, -0.51f, 0.01f, -0.68f, 0.08f, -0.83f, 0.13f),
        Filament(-0.64f, -0.47f, -0.70f, -0.30f, -0.68f, -0.15f, -0.72f, -0.03f),
    )
    private val toolDefinitions = arrayOf(
        Filament(0.30f, -0.10f, 0.60f, -0.13f, 0.81f, -0.32f, 1.03f, -0.35f),
        Filament(0.28f, 0.16f, 0.57f, 0.24f, 0.83f, 0.35f, 1.04f, 0.42f),
        Filament(-0.27f, 0.14f, -0.53f, 0.21f, -0.78f, 0.32f, -1.02f, 0.38f),
        Filament(-0.22f, -0.20f, -0.48f, -0.28f, -0.73f, -0.44f, -0.99f, -0.50f),
    )

    fun update(controller: OrganismController, seconds: Float, frame: GeometryFrame) {
        val fold = controller.values[0]
        val aperture = controller.values[1]
        val spread = controller.values[2]
        val tension = controller.values[3]
        val filament = controller.values[4]
        val detail = controller.values[6]
        val alignment = controller.values[7]
        val toolReach = controller.values[8]
        val distortion = controller.values[9]
        val low = controller.lowEnergy
        val mid = controller.midEnergy
        val high = controller.highEnergy
        val playback = controller.playbackAmplitude
        val activity = controller.activity
        val phase = seconds * 2.4f
        val phaseCos = cos(phase)
        val phaseSin = sin(phase)
        val waveCos = cos(phase * 1.7f)
        val waveSin = sin(phase * 1.7f)

        frame.voidDepth = (0.78f + aperture * 0.22f) * (1f - fold * 0.72f)
        frame.signal = controller.values[5] + controller.completionPulse * 0.28f
        for (i in voidCache.indices) {
            val t = voidCache[i]
            val base = 0.29f + 0.045f * t.sin3 - 0.032f * t.cos5 + 0.018f * t.sin8
            val notch = if (t.angle in 0.32f..0.75f) 0.095f * sin((t.angle - 0.32f) / 0.43f * PI.toFloat()) else 0f
            val radius = (base - notch) * (0.18f + aperture * 0.82f) * (1f - fold * 0.58f)
            val dynamic = 1f + mid * 0.10f * (t.sin3 * phaseCos + t.cos3 * phaseSin) + distortion * 0.10f * t.sin5
            frame.void[i * 2] = -0.045f + t.cos * radius * dynamic * (1.05f + alignment * 0.06f)
            frame.void[i * 2 + 1] = 0.025f + t.sin * radius * dynamic * 0.89f
        }

        for (sheetIndex in sheetDefinitions.indices) {
            val s = sheetDefinitions[sheetIndex]
            val buffer = frame.sheets[sheetIndex]
            val sheetPhase = phase + s.layer * 0.73f
            val sheetCos = cos(sheetPhase)
            val sheetSin = sin(sheetPhase)
            for (ring in 0 until GeometryFrame.SHEET_RINGS) {
                val ringT = ring / (GeometryFrame.SHEET_RINGS - 1f)
                buffer.shade[ring] = (0.35f + ringT * 0.42f + tension * 0.10f).coerceIn(0f, 1f)
                for (segment in 0 until GeometryFrame.SHEET_SEGMENTS) {
                    val t = sheetCache[sheetIndex][segment]
                    val baseRadius = s.inner + (s.outer - s.inner) * ringT
                    val irregular = 0.045f * t.sin3 + 0.025f * t.cos5 + 0.018f * t.sin8 * ringT
                    val foldOffset = fold * (0.18f + ringT * 0.17f) * (1f - t.edge * 0.45f)
                    val lowWave = low * 0.13f * (t.sin3 * sheetCos + t.cos3 * sheetSin)
                    val midWave = mid * 0.055f * (t.sin5 * sheetCos + t.cos5 * sheetSin)
                    val highWave = high * 0.026f * (t.sin8 * waveCos + t.cos8 * waveSin)
                    val speechWave = playback * 0.075f * (t.sin5 * sheetCos + t.cos5 * sheetSin)
                    val tensionWave = (tension - 0.5f) * 0.035f * t.sin3
                    val radius = (baseRadius + irregular + lowWave + midWave + highWave + speechWave + tensionWave - foldOffset) * spread
                    val edgeTaper = 0.62f + 0.38f * t.edge
                    val x = t.cos * radius * edgeTaper + s.offsetX * (1f - fold * 0.45f)
                    val y = t.sin * radius * edgeTaper * 0.91f + s.offsetY * (1f - fold * 0.45f)
                    val index = (ring * GeometryFrame.SHEET_SEGMENTS + segment) * 2
                    buffer.vertices[index] = x
                    buffer.vertices[index + 1] = y
                }
            }
        }

        for (index in fragmentDefinitions.indices) {
            val f = fragmentDefinitions[index]
            val buffer = frame.fragments[index]
            val direction = if (index % 2 == 0) 1f else -1f
            val offset = if (index == 5) distortion * 0.13f else 0f
            val alignmentOffset = alignment * 0.045f * direction
            val scale = 0.64f + spread * 0.36f - fold * 0.30f
            val centerX = f.x * scale + alignmentOffset + offset
            val centerY = f.y * scale + if (index == 5) distortion * 0.07f else 0f
            val rotation = f.rotation + alignment * 0.16f * direction + (if (index == 5) distortion * 0.45f else 0f) + low * 0.025f * direction
            val c = cos(rotation)
            val sn = sin(rotation)
            buffer.centerX = centerX
            buffer.centerY = centerY
            buffer.rotation = rotation
            val size = 0.82f + (1f - fold) * 0.18f + detail * 0.05f
            for (point in 0 until GeometryFrame.FRAGMENT_POINTS) {
                val (x, y) = fragmentCache[index][point]
                buffer.vertices[point * 2] = centerX + (x * c - y * sn) * size
                buffer.vertices[point * 2 + 1] = centerY + (x * sn + y * c) * size
            }
        }

        for (index in filamentDefinitions.indices) {
            val f = filamentDefinitions[index]
            val buffer = frame.filaments[index]
            val broken = controller.state == OrganismState.ERROR && index == 5
            buffer.reach = if (broken) 0.47f else filament
            val bend = alignment * 0.08f + mid * 0.025f * (if (index % 2 == 0) 1f else -1f) + high * 0.014f * sin(phase * 3f + index)
            bezier(f, buffer.vertices, spread, bend, detail, activity)
        }
        for (index in toolDefinitions.indices) {
            val buffer = frame.tools[index]
            val progress = controller.toolProgress[index]
            buffer.reach = if (progress > 0f && progress < 1f) toolReach * (0.55f + progress * 0.45f) else 0f
            bezier(toolDefinitions[index], buffer.vertices, spread, 0f, detail, 0f)
        }
    }

    private fun bezier(f: Filament, target: FloatArray, spread: Float, bend: Float, detail: Float, activity: Float) {
        for (i in 0 until GeometryFrame.FILAMENT_POINTS) {
            val t = i / (GeometryFrame.FILAMENT_POINTS - 1f)
            val inverse = 1f - t
            val x = inverse * inverse * inverse * f.x1 + 3f * inverse * inverse * t * f.x2 + 3f * inverse * t * t * f.x3 + t * t * t * f.x4
            val y = inverse * inverse * inverse * f.y1 + 3f * inverse * inverse * t * f.y2 + 3f * inverse * t * t * f.y3 + t * t * t * f.y4
            val ripple = filamentTaper[i] * (bend + activity * 0.025f * detail)
            target[i * 2] = x * spread + ripple
            target[i * 2 + 1] = y * spread + ripple * 0.6f
        }
    }

    private data class Sheet(val start: Float, val sweep: Float, val inner: Float, val outer: Float, val offsetX: Float, val offsetY: Float, val layer: Int)
    private data class Fragment(val x: Float, val y: Float, val rx: Float, val ry: Float, val rotation: Float, val layer: Int)
    private data class Filament(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x3: Float, val y3: Float, val x4: Float, val y4: Float)
    private data class Trig(val angle: Float, val cos: Float, val sin: Float, val cos3: Float, val sin3: Float, val cos5: Float, val sin5: Float, val cos8: Float, val sin8: Float, val edge: Float)

    private companion object {
        val fragmentShapes = arrayOf(
            floatArrayOf(-0.90f,-0.55f,-0.42f,-1f,0.20f,-0.84f,0.73f,-0.48f,0.52f,-0.08f,0.88f,0.25f,0.24f,0.78f,-0.46f,0.62f,-0.78f,0.08f),
            floatArrayOf(-0.65f,-0.85f,0.10f,-1f,0.68f,-0.56f,0.42f,-0.10f,0.80f,0.35f,0.22f,0.82f,-0.34f,0.50f,-0.78f,0.13f,-0.46f,-0.25f),
            floatArrayOf(-0.72f,-0.70f,-0.12f,-1.02f,0.50f,-0.64f,0.78f,-0.12f,0.62f,0.34f,0.28f,0.72f,-0.10f,0.48f,-0.62f,0.81f,-0.88f,0.24f),
            floatArrayOf(-0.60f,-0.95f,0.25f,-0.78f,0.70f,-0.25f,0.92f,0.32f,0.38f,0.88f,-0.10f,0.58f,-0.42f,0.86f,-0.78f,0.28f,-0.46f,-0.20f),
            floatArrayOf(-0.75f,-0.70f,-0.18f,-0.88f,0.36f,-0.60f,0.78f,-0.12f,0.58f,0.50f,0.10f,0.82f,-0.42f,0.60f,-0.80f,0.24f,-0.54f,-0.15f),
            floatArrayOf(-0.65f,-0.62f,0.12f,-0.96f,0.72f,-0.40f,0.42f,0.15f,0.85f,0.62f,0.18f,0.88f,-0.35f,0.56f,-0.76f,0.18f,-0.48f,-0.20f),
            floatArrayOf(-0.88f,-0.35f,-0.45f,-0.88f,0.05f,-0.62f,0.48f,-0.82f,0.78f,-0.18f,0.42f,0.35f,0.70f,0.78f,-0.12f,0.55f,-0.64f,0.88f),
            floatArrayOf(-0.60f,-0.82f,0.12f,-0.68f,0.72f,-0.12f,0.42f,0.28f,0.78f,0.70f,0.10f,0.82f,-0.36f,0.48f,-0.88f,0.16f,-0.52f,-0.24f),
            floatArrayOf(-0.75f,-0.45f,-0.15f,-0.82f,0.60f,-0.40f,0.82f,0.15f,0.38f,0.72f,-0.20f,0.55f,-0.68f,0.82f,-0.92f,0.20f,-0.48f,-0.15f),
        )
    }
}
