package com.zeno.assistant.organism

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.os.Build
import android.provider.Settings
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import com.zeno.assistant.app.Fonts
import com.zeno.assistant.core.organism.FixedStepper
import com.zeno.assistant.core.organism.LiquidPhysics
import com.zeno.assistant.core.organism.OrganismController
import com.zeno.assistant.core.organism.OrganismState
import com.zeno.assistant.core.organism.ShaderQuality
import com.zeno.assistant.core.organism.Theme
import com.zeno.assistant.core.organism.ToolStep
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Choreographer-owned 120 Hz simulation; AGSL body and Canvas word overlay are separate. */
class OrganismView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    val controller = OrganismController(OrganismState.READY)
    val physics = LiquidPhysics(OrganismState.READY)
    val quality = ShaderQuality()
    var onStateChanged: ((OrganismState) -> Unit)? = null
    var onFrame: ((Long, Float) -> Unit)? = null
    var onBodyTap: (() -> Unit)? = null
    var onToolEvent: ((ToolStep) -> Unit)? = null
    var renderedFrames = 0L
        private set
    var lastFrameIntervalMs = 0f
        private set
    var paused = false
        set(value) { field = value; if (value) stopFrame() else requestFrame() }
    val isRendering: Boolean get() = !suspended && !paused && (scheduled || shouldAnimate())
    val shaderStatus: String get() = renderer.status
    val hasLongReply: Boolean get() = physics.words.hasLongReply()
    val replyText: String get() = physics.words.replyText

    private val density = resources.displayMetrics.density
    private val fonts = Fonts(context.assets)
    private val texture = TextureView(context)
    private val overlay = WordOverlay(context, fonts, physics, density)
    private val renderer = OrganismRenderer()
    private val fixed = FixedStepper { physics.step(it) }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var lastFrameNanos = 0L
    private var scheduled = false
    private var attached = false
    private var windowVisible = true
    private var suspended = false
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var wordHit = false
    private var bodyHit = false

    private val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        scheduled = false
        if (!attached || !windowVisible || suspended || paused || visibility != VISIBLE) return@FrameCallback
        val delta = if (lastFrameNanos == 0L) 0f else (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        if (lastFrameNanos != 0L) lastFrameIntervalMs = delta * 1000f
        lastFrameNanos = frameTimeNanos
        val previous = controller.state
        controller.advance(frameTimeNanos)
        if (previous != controller.state) {
            physics.setState(controller.state)
            describeState(controller.state)
            onStateChanged?.invoke(controller.state)
        }
        physics.low = controller.lowEnergy; physics.mid = controller.midEnergy; physics.high = controller.highEnergy
        physics.playback = controller.playbackAmplitude
        fixed.advance(delta)
        if (lastFrameIntervalMs > 0f && renderer.status == "AGSL / READY") quality.frame(lastFrameIntervalMs)
        renderer.draw(physics, quality, frameTimeNanos)
        overlay.invalidate()
        renderedFrames++
        onFrame?.invoke(renderedFrames, lastFrameIntervalMs)
        if (shouldAnimate()) scheduleFrame()
    }

    init {
        physics.reducedMotion = systemReducedMotion()
        physics.words.reducedMotion = physics.reducedMotion
        physics.warmup()
        physics.words.setMeasure { overlay.measure(it) }
        texture.isOpaque = false
        texture.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        overlay.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(texture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(overlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        isFocusable = true
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, 12f * density) }
        }
        clipToOutline = true
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                renderer.attach(surface, width, height, quality)
                renderer.draw(physics, quality, 0L)
                requestFrame()
            }
            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                renderer.resize(width, height, quality)
                renderer.draw(physics, quality, 0L)
            }
            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean { renderer.detach(); return true }
            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) { }
        }
        describeState(controller.state)
    }

    fun setState(state: OrganismState) {
        val previous = controller.state
        controller.transitionTo(state)
        physics.setState(state)
        if (previous != controller.state) onStateChanged?.invoke(controller.state)
        describeState(state)
        requestFrame()
    }

    fun setTheme(theme: Theme) { physics.setTheme(theme); requestFrame() }
    fun setRecording(recording: Boolean) { physics.recording = recording; requestFrame() }

    fun setMicrophoneEnergy(low: Float, mid: Float, high: Float) {
        controller.setMicrophoneEnergy(low, mid, high)
        physics.low = controller.lowEnergy; physics.mid = controller.midEnergy; physics.high = controller.highEnergy
        if (low > .001f || mid > .001f || high > .001f) requestFrame()
    }

    fun setPlaybackAmplitude(amplitude: Float) {
        controller.setPlaybackAmplitude(amplitude)
        physics.playback = controller.playbackAmplitude
        if (amplitude > .001f) requestFrame()
    }

    fun setActivity(value: Float) { controller.setActivity(value); if (value > .001f) requestFrame() }
    fun setToolProgress(index: Int, progress: Float) { controller.setToolProgress(index, progress); requestFrame() }

    fun reportToolStep(step: ToolStep) {
        physics.words.toolStep(step)
        onToolEvent?.invoke(step)
        requestFrame()
    }

    fun emitReply(text: String) {
        if (controller.state != OrganismState.SPEAKING) setState(OrganismState.SPEAKING)
        physics.words.clear(); physics.words.emit(text, 1); describeState(controller.state); requestFrame()
    }

    fun appendReplyToken(token: String) {
        if (controller.state != OrganismState.SPEAKING) setState(OrganismState.SPEAKING)
        physics.words.appendReplyToken(token); describeState(controller.state); requestFrame()
    }

    fun finishReply() { physics.words.finishReply(); describeState(controller.state); requestFrame() }
    fun emitTranscript(text: String) { physics.words.emitTranscript(text); requestFrame() }
    fun clearWords() { physics.words.clear(); requestFrame() }

    fun setAutomaticQuality(enabled: Boolean) { quality.setAutomatic(enabled); requestFrame() }
    fun setResolutionScale(value: Float) { quality.setScale(value); renderer.resize(width, height, quality); requestFrame() }
    fun setMarchSteps(value: Int) { quality.setMarchSteps(value); requestFrame() }

    fun suspendRendering() { suspended = true; stopFrame(); renderer.stop() }
    fun resumeRendering() { suspended = false; renderer.start(); requestFrame() }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); attached = true; requestFrame() }

    override fun onDetachedFromWindow() {
        attached = false; stopFrame(); renderer.detach(); super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        windowVisible = visibility == VISIBLE
        if (!windowVisible) { stopFrame(); renderer.stop() } else { renderer.start(); requestFrame() }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (changedView === this && visibility != VISIBLE) { stopFrame(); renderer.stop() }
        else if (changedView === this) { renderer.start(); requestFrame() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        physics.setSize(w / density)
        renderer.resize(w, h, quality)
        overlay.invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x / density
        val y = event.y / density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y; moved = false; wordHit = false
                physics.pointerScreen(x, y)
                bodyHit = physics.hitDroplet() >= 0
                wordHit = physics.words.hit(x, y)
                if (!wordHit) physics.beginDrag()
                if (wordHit) overlay.invalidate()
                requestFrame()
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(event.x - downX, event.y - downY) > touchSlop) moved = true
                physics.pointerScreen(x, y)
            }
            MotionEvent.ACTION_UP -> {
                physics.endDrag(); physics.pointerScreen(x, y, false)
                if (!moved && !wordHit && (bodyHit || controller.state == OrganismState.DORMANT)) performClick()
                requestFrame()
            }
            MotionEvent.ACTION_CANCEL -> { physics.endDrag(); physics.pointerScreen(x, y, false); requestFrame() }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        onBodyTap?.invoke()
        return true
    }

    private fun describeState(state: OrganismState) {
        val action = when {
            hasLongReply -> "Tap the body to open the full reply."
            state == OrganismState.DORMANT -> "Tap to wake."
            state == OrganismState.SPEAKING -> "Tap to interrupt."
            else -> "Tap to dismiss."
        }
        contentDescription = "Zeno organism, ${state.label.lowercase()}. $action"
    }

    private fun shouldAnimate(): Boolean {
        if (paused || suspended || !attached || !windowVisible || visibility != VISIBLE) return false
        if (controller.state == OrganismState.DORMANT) return physics.dormantGrace > 0f
        return physics.needsFrame() || controller.needsFrame()
    }

    private fun requestFrame() {
        if (!attached || !windowVisible || suspended || visibility != VISIBLE) return
        overlay.invalidate()
        if (paused) { renderer.draw(physics, quality, 0L); return }
        if (shouldAnimate()) scheduleFrame() else renderer.draw(physics, quality, 0L)
    }

    private fun scheduleFrame() {
        if (scheduled || !attached || !windowVisible || suspended || paused || visibility != VISIBLE) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stopFrame() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        scheduled = false; lastFrameNanos = 0L
    }

    private fun systemReducedMotion(): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return true
        return try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f &&
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) { false }
    }

    private class WordOverlay(context: Context, fonts: Fonts, private val physics: LiquidPhysics, private val density: Float) : View(context) {
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.word
            textSize = 17f * resources.configuration.fontScale
            textAlign = Paint.Align.CENTER
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFF0E0F11.toInt() }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val spark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rect = RectF()
        private val fontMetrics = text.fontMetrics

        fun measure(value: String): Float = text.measureText(value)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save(); canvas.scale(density, density)
            for (word in physics.words.words) {
                canvas.save(); canvas.translate(word.x, word.y)
                canvas.rotate(Math.toDegrees(max(-.15f, min(.15f, word.vx * .0006f)).toDouble()).toFloat())
                val scale = max(0f, word.scale); canvas.scale(scale, scale)
                val flash = max(0f, 1f - word.age * 2.5f)
                rect.set(-word.width / 2f, -15f, word.width / 2f, 15f)
                canvas.drawRoundRect(rect, 9f, 9f, fill)
                stroke.strokeWidth = 1f + flash * 2f
                stroke.color = color(word.color, .45f + flash * .55f)
                canvas.drawRoundRect(rect, 9f, 9f, stroke)
                text.color = if (word.kind == 1) 0xFFF1EEE6.toInt() else color(word.color, 1f)
                canvas.drawText(word.text, 0f, 1f - (fontMetrics.ascent + fontMetrics.descent) / 2f, text)
                if (flash > 0f) {
                    rect.set(-word.width / 2f - (1f - flash) * 22f, -16f - (1f - flash) * 16f, word.width / 2f + (1f - flash) * 22f, 16f + (1f - flash) * 16f)
                    stroke.color = color(word.color, flash * .6f); stroke.strokeWidth = 1f
                    canvas.drawOval(rect, stroke)
                }
                canvas.restore()
            }
            for (particle in physics.words.sparks) {
                spark.color = color(particle.color, 1f)
                canvas.drawCircle(particle.x, particle.y, max(1f, 3.5f - particle.time * 1.8f), spark)
            }
            canvas.restore()
        }

        private fun color(rgb: IntArray, alpha: Float): Int = Color.argb((alpha * 255f).roundToInt().coerceIn(0, 255), rgb[0], rgb[1], rgb[2])
    }
}
