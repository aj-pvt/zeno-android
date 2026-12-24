package com.zeno.assistant.organism

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.zeno.assistant.core.organism.GeometryEngine
import com.zeno.assistant.core.organism.GeometryFrame
import com.zeno.assistant.core.organism.OrganismController
import com.zeno.assistant.core.organism.OrganismState
import kotlin.math.min

/** Canvas 2.5D renderer. Only paths, shaders and fixed buffers are reused; no per-frame allocations. */
class OrganismRenderer {
    private val engine = GeometryEngine()
    private val frame = GeometryFrame()
    private val sheetPaths = Array(GeometryFrame.SHEET_COUNT) { Path() }
    private val contourPaths = Array(GeometryFrame.SHEET_COUNT) { Array(2) { Path() } }
    private val fragmentPaths = Array(GeometryFrame.FRAGMENT_COUNT) { Path() }
    private val shadowPaths = Array(GeometryFrame.FRAGMENT_COUNT) { Path() }
    private val facetPaths = Array(GeometryFrame.FRAGMENT_COUNT) { Path() }
    private val filamentPaths = Array(GeometryFrame.FILAMENT_COUNT) { Path() }
    private val toolPaths = Array(OrganismController.MAX_TOOLS) { Path() }
    private val voidPath = Path()
    private val voidRimPath = Path()
    private val signalPath = Path()
    private val brokenPath = Path()
    private val matrices = Array(GeometryFrame.FRAGMENT_COUNT) { Matrix() }
    private val sheetPaints = Array(GeometryFrame.SHEET_COUNT) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val fragmentPaints = Array(GeometryFrame.FRAGMENT_COUNT) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val fragmentShaders = Array(GeometryFrame.FRAGMENT_COUNT) { index ->
        LinearGradient(-0.30f, -0.30f, 0.30f, 0.30f, fragmentColors[index], floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
    }
    private val sheetShaders = Array(GeometryFrame.SHEET_COUNT) { index ->
        LinearGradient(-0.70f, -0.65f, 0.70f, 0.75f, sheetColors[index], floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
    }
    private val sheetEdge = strokePaint(0x8C718078.toInt(), 0.007f)
    private val contourPaint = strokePaint(0x5C9AA58F.toInt(), 0.006f)
    private val filamentBase = strokePaint(0x8A718078.toInt(), 0.010f)
    private val filamentSignal = strokePaint(0xFFC5DF74.toInt(), 0.012f)
    private val filamentFaint = strokePaint(0x669AA58F, 0.008f)
    private val fragmentStroke = strokePaint(0xA05F7062.toInt(), 0.009f)
    private val facetPaint = strokePaint(0x66D8D5C9, 0.006f)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xC0060907.toInt(); style = Paint.Style.FILL }
    private val voidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 0.38f, intArrayOf(0xFF030504.toInt(), 0xFF050807.toInt(), 0xFF111614.toInt()), floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP)
        style = Paint.Style.FILL
    }
    private val voidRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 0.42f, intArrayOf(0xFF080B0A.toInt(), 0xFF151D17.toInt(), 0x00202722), floatArrayOf(0f, 0.67f, 1f), Shader.TileMode.CLAMP)
        style = Paint.Style.FILL
    }
    private val voidEdge = strokePaint(0x8053624F.toInt(), 0.009f)
    private val toolNode = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC5DF74.toInt(); style = Paint.Style.FILL }
    private val toolNodeDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111614.toInt(); style = Paint.Style.FILL }

    init {
        for (i in sheetPaints.indices) {
            sheetPaints[i].style = Paint.Style.FILL
            sheetPaints[i].shader = sheetShaders[i]
        }
        for (i in fragmentPaints.indices) {
            fragmentPaints[i].style = Paint.Style.FILL
            fragmentPaints[i].shader = fragmentShaders[i]
        }
    }

    fun draw(canvas: Canvas, width: Int, height: Int, controller: OrganismController, seconds: Float) {
        if (width <= 0 || height <= 0) return
        engine.update(controller, seconds, frame)
        val scale = min(width, height) * 0.43f * (1f - controller.values[0] * 0.18f)
        canvas.save()
        canvas.translate(width * 0.5f, height * 0.48f)
        canvas.scale(scale, scale)

        for (i in frame.sheets.indices) drawSheet(canvas, i, controller)
        for (i in frame.filaments.indices) drawFilament(canvas, i, controller)
        for (i in frame.tools.indices) drawTool(canvas, i, controller)
        for (i in frame.fragments.indices) buildFragment(i)
        for (i in frame.fragments.indices) canvas.drawPath(shadowPaths[i], shadowPaint)
        for (i in frame.fragments.indices) {
            val f = frame.fragments[i]
            matrices[i].setRotate(Math.toDegrees(f.rotation.toDouble()).toFloat())
            matrices[i].postTranslate(f.centerX, f.centerY)
            fragmentShaders[i].setLocalMatrix(matrices[i])
            canvas.drawPath(fragmentPaths[i], fragmentPaints[i])
            canvas.drawPath(fragmentPaths[i], fragmentStroke)
            canvas.drawPath(facetPaths[i], facetPaint)
        }

        trace(frame.void, 0, GeometryFrame.VOID_POINTS, voidPath, close = true, smooth = true)
        trace(frame.void, 0, GeometryFrame.VOID_POINTS, voidRimPath, close = true, smooth = true, scale = 1.15f)
        canvas.drawPath(voidRimPath, voidRimPaint)
        canvas.drawPath(voidPath, voidPaint)
        voidEdge.alpha = (55 + frame.voidDepth * 65).toInt()
        canvas.drawPath(voidPath, voidEdge)
        canvas.restore()
    }

    private fun drawSheet(canvas: Canvas, index: Int, controller: OrganismController) {
        val sheet = frame.sheets[index]
        val path = sheetPaths[index]
        path.reset()
        val outer = (GeometryFrame.SHEET_RINGS - 1) * GeometryFrame.SHEET_SEGMENTS
        val inner = 0
        path.moveTo(sheet.vertices[outer * 2], sheet.vertices[outer * 2 + 1])
        for (i in 1 until GeometryFrame.SHEET_SEGMENTS) {
            val p = (outer + i) * 2
            path.lineTo(sheet.vertices[p], sheet.vertices[p + 1])
        }
        for (i in GeometryFrame.SHEET_SEGMENTS - 1 downTo 0) {
            val p = (inner + i) * 2
            path.lineTo(sheet.vertices[p], sheet.vertices[p + 1])
        }
        path.close()
        sheetPaints[index].alpha = (58 + (1f - controller.values[0]) * 93f + controller.values[3] * 20f).toInt()
        canvas.drawPath(path, sheetPaints[index])
        sheetEdge.alpha = (35 + (1f - controller.values[0]) * 70f).toInt()
        canvas.drawPath(path, sheetEdge)

        for (line in 0..1) {
            val ring = if (line == 0) 2 else 4
            val start = ring * GeometryFrame.SHEET_SEGMENTS
            trace(sheet.vertices, start, GeometryFrame.SHEET_SEGMENTS, contourPaths[index][line], close = false, smooth = true)
            contourPaint.alpha = (22 + controller.values[6] * 35f).toInt()
            canvas.drawPath(contourPaths[index][line], contourPaint)
        }

        // Light is drawn below fragments, on short inner contours, never as an LED perimeter.
        val start = GeometryFrame.SHEET_SEGMENTS / 4
        val end = GeometryFrame.SHEET_SEGMENTS * 3 / 4
        signalPath.reset()
        signalPath.moveTo(sheet.vertices[start * 2], sheet.vertices[start * 2 + 1])
        for (i in start + 1 until end) signalPath.lineTo(sheet.vertices[i * 2], sheet.vertices[i * 2 + 1])
        filamentSignal.alpha = (frame.signal * 65f).toInt()
        canvas.drawPath(signalPath, filamentSignal)
    }

    private fun buildFragment(index: Int) {
        val vertices = frame.fragments[index].vertices
        val path = fragmentPaths[index]
        path.reset()
        path.moveTo(vertices[0], vertices[1])
        for (i in 1 until GeometryFrame.FRAGMENT_POINTS) path.lineTo(vertices[i * 2], vertices[i * 2 + 1])
        path.close()
        path.offset(0.020f, 0.032f, shadowPaths[index])
        val facet = facetPaths[index]
        facet.reset()
        facet.moveTo(vertices[0], vertices[1])
        facet.lineTo(vertices[4 * 2], vertices[4 * 2 + 1])
        facet.lineTo(vertices[7 * 2], vertices[7 * 2 + 1])
        if (index % 2 == 0) {
            facet.moveTo(vertices[2 * 2], vertices[2 * 2 + 1])
            facet.lineTo(vertices[5 * 2], vertices[5 * 2 + 1])
        }
    }

    private fun drawFilament(canvas: Canvas, index: Int, controller: OrganismController) {
        val filament = frame.filaments[index]
        if (filament.reach <= 0.001f) return
        val path = filamentPaths[index]
        trace(filament.vertices, 0, GeometryFrame.FILAMENT_POINTS, path, close = false, smooth = true, fraction = filament.reach)
        filamentBase.alpha = (45 + controller.values[4] * 80f).toInt()
        canvas.drawPath(path, filamentBase)
        val signal = when (controller.state) {
            OrganismState.WAKING -> (controller.transitionAge / OrganismController.WAKE_DURATION).coerceIn(0f, 1f)
            OrganismState.PROCESSING, OrganismState.UNDERSTANDING -> controller.activity
            OrganismState.SPEAKING -> controller.playbackAmplitude
            OrganismState.LISTENING -> frame.signal * 0.25f + controller.midEnergy * 0.6f
            OrganismState.COMPLETED -> controller.completionPulse
            OrganismState.ERROR -> 0.12f
            else -> frame.signal * 0.25f
        }
        if (signal > 0.01f) {
            filamentSignal.alpha = (signal * 115f).toInt().coerceAtMost(180)
            if (controller.state == OrganismState.PROCESSING || controller.state == OrganismState.UNDERSTANDING) {
                val position = controller.activity.coerceIn(0f, 1f)
                trace(filament.vertices, 0, GeometryFrame.FILAMENT_POINTS, path, close = false, smooth = true, fraction = (position + 0.08f).coerceAtMost(1f), startFraction = (position - 0.18f).coerceAtLeast(0f))
            }
            canvas.drawPath(path, filamentSignal)
        }
        if (controller.state == OrganismState.ERROR && index == 5) {
            trace(filament.vertices, 0, GeometryFrame.FILAMENT_POINTS, brokenPath, close = false, smooth = true, startFraction = 0.65f)
            canvas.drawPath(brokenPath, filamentFaint)
        }
    }

    private fun drawTool(canvas: Canvas, index: Int, controller: OrganismController) {
        val tool = frame.tools[index]
        if (tool.reach <= 0.001f) return
        val path = toolPaths[index]
        trace(tool.vertices, 0, GeometryFrame.FILAMENT_POINTS, path, close = false, smooth = true, fraction = tool.reach)
        canvas.drawPath(path, filamentBase)
        filamentSignal.alpha = (90 + controller.toolProgress[index].coerceIn(0f, 1f) * 75f).toInt()
        canvas.drawPath(path, filamentSignal)
        val point = ((GeometryFrame.FILAMENT_POINTS - 1) * tool.reach).toInt().coerceIn(0, GeometryFrame.FILAMENT_POINTS - 1)
        val x = tool.vertices[point * 2]
        val y = tool.vertices[point * 2 + 1]
        canvas.drawCircle(x, y, 0.035f, toolNodeDark)
        canvas.drawCircle(x, y, 0.018f, toolNode)
    }

    private fun trace(points: FloatArray, offset: Int, count: Int, path: Path, close: Boolean, smooth: Boolean, scale: Float = 1f, fraction: Float = 1f, startFraction: Float = 0f) {
        path.reset()
        if (count < 2) return
        val start = ((count - 1) * startFraction).toInt().coerceIn(0, count - 1)
        val end = ((count - 1) * fraction).toInt().coerceIn(start, count - 1)
        var x = points[(offset + start) * 2] * scale
        var y = points[(offset + start) * 2 + 1] * scale
        path.moveTo(x, y)
        if (smooth && end - start > 1) {
            for (i in start + 1 until end) {
                val nx = points[(offset + i) * 2] * scale
                val ny = points[(offset + i) * 2 + 1] * scale
                val nextX = points[(offset + i + 1) * 2] * scale
                val nextY = points[(offset + i + 1) * 2 + 1] * scale
                path.quadTo(nx, ny, (nx + nextX) * 0.5f, (ny + nextY) * 0.5f)
            }
            x = points[(offset + end) * 2] * scale
            y = points[(offset + end) * 2 + 1] * scale
            path.lineTo(x, y)
            if (close) {
                val firstX = points[(offset + start) * 2] * scale
                val firstY = points[(offset + start) * 2 + 1] * scale
                path.quadTo(x, y, (x + firstX) * 0.5f, (y + firstY) * 0.5f)
                path.lineTo(firstX, firstY)
            }
        } else {
            for (i in start + 1..end) path.lineTo(points[(offset + i) * 2] * scale, points[(offset + i) * 2 + 1] * scale)
        }
        if (close) path.close()
    }

    private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private companion object {
        val sheetColors = arrayOf(
            intArrayOf(0x55718078, 0xB0D8D5C9.toInt(), 0x22202722),
            intArrayOf(0x224B6053, 0xA3BEBFB2.toInt(), 0x33202722),
            intArrayOf(0x3353624F, 0xA0D8D5C9.toInt(), 0x22202722),
            intArrayOf(0x28718078, 0x7ABEBFB2, 0x22111614),
        )
        val fragmentColors = arrayOf(
            intArrayOf(0xFF111614.toInt(), 0xFF3C4A3F.toInt(), 0xFF080B0A.toInt()),
            intArrayOf(0xFFD8D5C9.toInt(), 0xFF8A9683.toInt(), 0xFF202722.toInt()),
            intArrayOf(0xFF202722.toInt(), 0xFF718078.toInt(), 0xFF111614.toInt()),
            intArrayOf(0xFFBEBFB2.toInt(), 0xFF596B5A.toInt(), 0xFF111614.toInt()),
            intArrayOf(0xFF111614.toInt(), 0xFF46564A.toInt(), 0xFF080B0A.toInt()),
            intArrayOf(0xFFD8D5C9.toInt(), 0xFF8D9686.toInt(), 0xFF202722.toInt()),
            intArrayOf(0xFF202722.toInt(), 0xFF718078.toInt(), 0xFF111614.toInt()),
            intArrayOf(0xFFBEBFB2.toInt(), 0xFF6D7A6A.toInt(), 0xFF111614.toInt()),
            intArrayOf(0xFFB46F42.toInt(), 0xFF3A3024.toInt(), 0xFF111614.toInt()),
        )
    }
}
