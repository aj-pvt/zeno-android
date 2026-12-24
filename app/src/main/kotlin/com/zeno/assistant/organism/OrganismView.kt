package com.zeno.assistant.organism

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.zeno.assistant.core.organism.OrganismController
import com.zeno.assistant.core.organism.OrganismState

/** Owns frame scheduling. Dormant and settled Ready do not keep a Choreographer loop alive. */
class OrganismView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    val controller = OrganismController(OrganismState.DORMANT)
    var onStateChanged: ((OrganismState) -> Unit)? = null
    var onFrame: ((Long, Float) -> Unit)? = null
    var renderedFrames = 0L
        private set
    var lastFrameIntervalMs = 0f
        private set
    val isRendering: Boolean get() = !suspended && (scheduled || controller.needsFrame())

    private val renderer = OrganismRenderer()
    private val startNanos = System.nanoTime()
    private var lastFrameNanos = 0L
    private var scheduled = false
    private var attached = false
    private var windowVisible = true
    private var suspended = false
    private val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        scheduled = false
        if (attached && windowVisible && !suspended && visibility == VISIBLE) {
            if (lastFrameNanos != 0L) lastFrameIntervalMs = (frameTimeNanos - lastFrameNanos) / 1_000_000f
            lastFrameNanos = frameTimeNanos
            invalidate()
        }
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = "Zeno organism, dormant. Tap to wake."
    }

    fun setState(state: OrganismState) {
        val previous = controller.state
        controller.transitionTo(state)
        if (previous != controller.state) onStateChanged?.invoke(controller.state)
        describeState(state)
        requestFrame()
    }

    fun setMicrophoneEnergy(low: Float, mid: Float, high: Float) {
        controller.setMicrophoneEnergy(low, mid, high)
        if (low > 0.001f || mid > 0.001f || high > 0.001f) requestFrame()
    }

    fun setPlaybackAmplitude(amplitude: Float) {
        controller.setPlaybackAmplitude(amplitude)
        if (amplitude > 0.001f) requestFrame()
    }

    fun setActivity(value: Float) {
        controller.setActivity(value)
        if (value > 0.001f) requestFrame()
    }

    fun setToolProgress(index: Int, progress: Float) {
        controller.setToolProgress(index, progress)
        requestFrame()
    }

    fun suspendRendering() {
        suspended = true
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        scheduled = false
    }

    fun resumeRendering() {
        suspended = false
        requestFrame()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        requestFrame()
    }

    override fun onDetachedFromWindow() {
        attached = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        scheduled = false
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        windowVisible = visibility == VISIBLE
        if (!windowVisible) {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            scheduled = false
        } else requestFrame()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (changedView === this && visibility != VISIBLE) {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            scheduled = false
        } else if (changedView === this) requestFrame()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || suspended || !attached || !windowVisible) return
        val now = System.nanoTime()
        val previous = controller.state
        controller.advance(now)
        if (previous != controller.state) {
            describeState(controller.state)
            onStateChanged?.invoke(controller.state)
        }
        renderer.draw(canvas, width, height, controller, (now - startNanos) / 1_000_000_000f)
        renderedFrames++
        onFrame?.invoke(renderedFrames, lastFrameIntervalMs)
        if (controller.needsFrame()) scheduleFrame()
    }

    private fun describeState(state: OrganismState) {
        val action = when (state) {
            OrganismState.DORMANT -> "Tap to wake."
            OrganismState.SPEAKING -> "Tap to interrupt."
            else -> "Tap to dismiss."
        }
        contentDescription = "Zeno organism, ${state.label.lowercase()}. $action"
    }

    private fun requestFrame() {
        if (!attached || !windowVisible || suspended || visibility != VISIBLE) return
        invalidate()
        if (controller.needsFrame()) scheduleFrame()
    }

    private fun scheduleFrame() {
        if (scheduled || !attached || !windowVisible || suspended || visibility != VISIBLE) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }
}
