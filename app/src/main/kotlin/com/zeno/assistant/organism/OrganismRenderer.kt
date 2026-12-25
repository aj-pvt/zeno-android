package com.zeno.assistant.organism

import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.SurfaceTexture
import android.os.Build
import android.util.Log
import android.view.Surface
import android.annotation.TargetApi
import com.zeno.assistant.core.organism.LiquidPhysics
import com.zeno.assistant.core.organism.LiquidShader
import com.zeno.assistant.core.organism.ShaderQuality
import kotlin.math.roundToInt

/** AGSL body on a real, independently scaled TextureView buffer; words are rendered separately. */
class OrganismRenderer {
    private interface Backend {
        fun resize(texture: SurfaceTexture, width: Int, height: Int, scale: Float)
        fun draw(physics: LiquidPhysics, quality: ShaderQuality, frameNanos: Long)
        fun stop()
        fun start()
        fun release()
    }

    private var backend: Backend? = null
    private var texture: SurfaceTexture? = null
    private var width = 0
    private var height = 0
    private var attempted = false
    var status = if (Build.VERSION.SDK_INT >= 33) "AGSL / waiting for surface" else "AGSL / Android 13 required"
        private set

    fun attach(surfaceTexture: SurfaceTexture, width: Int, height: Int, quality: ShaderQuality) {
        texture = surfaceTexture
        this.width = width; this.height = height
        if (Build.VERSION.SDK_INT < 33) return
        if (backend == null && !attempted) {
            attempted = true
            try {
                backend = createBackend()
            } catch (error: Exception) {
                fail(error)
                return
            }
        }
        try { backend?.resize(surfaceTexture, width, height, quality.scale) } catch (error: Exception) { fail(error) }
    }

    fun resize(width: Int, height: Int, quality: ShaderQuality) {
        this.width = width; this.height = height
        val surfaceTexture = texture ?: return
        try { backend?.resize(surfaceTexture, width, height, quality.scale) } catch (error: Exception) { fail(error) }
    }

    fun draw(physics: LiquidPhysics, quality: ShaderQuality, frameNanos: Long) {
        val active = backend ?: return
        try {
            val surfaceTexture = texture ?: return
            active.resize(surfaceTexture, width, height, quality.scale)
            active.draw(physics, quality, frameNanos)
            status = "AGSL / READY"
        } catch (error: Exception) { fail(error) }
    }

    fun stop() { backend?.stop() }
    fun start() { backend?.start() }

    fun detach() {
        backend?.release(); backend = null; texture = null; attempted = false
        status = if (Build.VERSION.SDK_INT >= 33) "AGSL / surface released" else "AGSL / Android 13 required"
    }

    private fun fail(error: Exception) {
        Log.e("ZenoAGSL", "Runtime shader unavailable", error)
        status = "AGSL / ERROR: ${error.message?.take(90) ?: error.javaClass.simpleName}"
        try { backend?.release() } catch (_: Exception) { }
        backend = null
    }

    @TargetApi(33)
    private fun createBackend(): Backend = AgslRenderer()

    @TargetApi(33)
    private class AgslRenderer : Backend {
        private val shader = RuntimeShader(LiquidShader.SOURCE)
        private val paint = Paint().apply { this.shader = this@AgslRenderer.shader }
        private val node = RenderNode("Zeno liquid metal")
        private val renderer = HardwareRenderer().apply { setOpaque(false); setName("Zeno liquid metal") }
        private val droplets = FloatArray(32)
        private var surface: Surface? = null
        private var bufferWidth = 0
        private var bufferHeight = 0

        init { renderer.setContentRoot(node) }

        override fun resize(texture: SurfaceTexture, width: Int, height: Int, scale: Float) {
            val w = (width * scale).roundToInt().coerceAtLeast(1)
            val h = (height * scale).roundToInt().coerceAtLeast(1)
            if (w == bufferWidth && h == bufferHeight && surface?.isValid == true) return
            renderer.setSurface(null)
            surface?.release()
            texture.setDefaultBufferSize(w, h)
            surface = Surface(texture)
            renderer.setSurface(surface)
            node.setPosition(0, 0, w, h)
            bufferWidth = w; bufferHeight = h
        }

        override fun draw(physics: LiquidPhysics, quality: ShaderQuality, frameNanos: Long) {
            for (i in physics.droplets.indices) {
                val b = physics.droplets[i]
                val j = i * 4
                droplets[j] = b.x; droplets[j + 1] = b.y; droplets[j + 2] = b.z; droplets[j + 3] = b.r
            }
            shader.setFloatUniform("R", bufferWidth.toFloat(), bufferHeight.toFloat())
            shader.setFloatUniform("B", droplets)
            shader.setFloatUniform("AC", physics.color[0] / 255f, physics.color[1] / 255f, physics.color[2] / 255f)
            shader.setFloatUniform("T", if (physics.reducedMotion) 0f else physics.time)
            shader.setFloatUniform("wob", physics.wob.value)
            shader.setFloatUniform("hi", physics.hi.value)
            shader.setFloatUniform("cr", physics.crystal.value)
            shader.setFloatUniform("gw", physics.glow.value)
            shader.setFloatUniform("sceneScale", physics.sceneScale)
            shader.setIntUniform("marchSteps", quality.marchSteps)
            val canvas = node.beginRecording(bufferWidth, bufferHeight)
            try { canvas.drawRect(0f, 0f, bufferWidth.toFloat(), bufferHeight.toFloat(), paint) } finally { node.endRecording() }
            renderer.createRenderRequest().setVsyncTime(if (frameNanos > 0) frameNanos else System.nanoTime()).syncAndDraw()
        }

        override fun stop() { renderer.stop() }
        override fun start() { renderer.start() }
        override fun release() {
            renderer.setSurface(null)
            renderer.destroy()
            surface?.release(); surface = null
        }
    }
}
