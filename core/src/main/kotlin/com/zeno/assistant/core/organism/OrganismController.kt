package com.zeno.assistant.core.organism

import kotlin.math.abs
import kotlin.math.min

/**
 * Interruptible, allocation-free spring controller. The view owns scheduling; this class has no Android
 * dependencies. A zero activity value never starts a fake processing or tool progress sequence.
 */
class OrganismController(initial: OrganismState = OrganismState.DORMANT) {
    var state: OrganismState = initial
        private set
    var revision: Long = 0
        private set
    val values = FloatArray(StateProfile.SIZE)
    val toolProgress = FloatArray(MAX_TOOLS)
    var lowEnergy = 0f
        private set
    var midEnergy = 0f
        private set
    var highEnergy = 0f
        private set
    var playbackAmplitude = 0f
        private set
    var activity = 0f
        private set
    var completionPulse = 0f
        private set
    var transitionAge = 0f
        private set
    var isSettled = true
        private set

    private val velocity = FloatArray(StateProfile.SIZE)
    private val targets = FloatArray(StateProfile.SIZE)
    private var lastTime = 0L
    private var initialized = false
    private var completionStart = -1f
    private var toolRevision = 0

    init {
        setProfile(initial.profile)
        for (i in values.indices) values[i] = targets[i]
    }

    fun transitionTo(next: OrganismState) {
        if (next == state) return
        state = next
        revision++
        transitionAge = 0f
        completionStart = if (next == OrganismState.COMPLETED) 0f else -1f
        completionPulse = 0f
        if (next == OrganismState.INTERRUPTED || next == OrganismState.DORMANT || next == OrganismState.DISMISSAL) {
            lowEnergy = 0f
            midEnergy = 0f
            highEnergy = 0f
            playbackAmplitude = 0f
            activity = 0f
            for (i in toolProgress.indices) toolProgress[i] = 0f
        }
        setProfile(next.profile)
        isSettled = false
    }

    fun setMicrophoneEnergy(low: Float, mid: Float, high: Float) {
        if (state != OrganismState.LISTENING) return
        lowEnergy = low.coerceIn(0f, 1f)
        midEnergy = mid.coerceIn(0f, 1f)
        highEnergy = high.coerceIn(0f, 1f)
        if (lowEnergy > 0f || midEnergy > 0f || highEnergy > 0f) isSettled = false
    }

    fun setPlaybackAmplitude(amplitude: Float) {
        playbackAmplitude = if (state == OrganismState.SPEAKING) amplitude.coerceIn(0f, 1f) else 0f
    }

    fun setActivity(value: Float) {
        activity = if (state == OrganismState.PROCESSING || state == OrganismState.UNDERSTANDING) value.coerceIn(0f, 1f) else 0f
        if (activity > 0f) isSettled = false
    }

    fun setToolProgress(index: Int, progress: Float) {
        if (index !in toolProgress.indices) return
        if (state != OrganismState.EXECUTING_TOOLS) return
        toolProgress[index] = progress.coerceIn(-1f, 1f)
        toolRevision++
        if (toolProgress[index] > 0f && toolProgress[index] < 1f) isSettled = false
    }

    fun clearTools() {
        for (i in toolProgress.indices) toolProgress[i] = 0f
        toolRevision++
    }

    /** Returns true only when a new frame is needed. Dormant never schedules a continuous loop. */
    fun advance(nanos: Long): Boolean {
        if (!initialized) {
            initialized = true
            lastTime = nanos
            return state != OrganismState.DORMANT
        }
        val dt = ((nanos - lastTime) / 1_000_000_000f).coerceIn(0f, 0.04f)
        lastTime = nanos
        if (dt == 0f) return !isSettled
        transitionAge += dt
        if (state == OrganismState.WAKING && transitionAge >= WAKE_DURATION) transitionTo(OrganismState.READY)
        if (state == OrganismState.DISMISSAL && transitionAge >= DISMISS_DURATION) transitionTo(OrganismState.DORMANT)

        var moving = false
        for (i in values.indices) {
            val delta = targets[i] - values[i]
            val acceleration = delta * STIFFNESS - velocity[i] * DAMPING
            velocity[i] += acceleration * dt
            values[i] += velocity[i] * dt
            if (abs(delta) < POSITION_EPSILON && abs(velocity[i]) < VELOCITY_EPSILON) {
                values[i] = targets[i]
                velocity[i] = 0f
            } else moving = true
        }

        if (state == OrganismState.LISTENING) {
            lowEnergy *= energyDecay(dt)
            midEnergy *= energyDecay(dt)
            highEnergy *= energyDecay(dt)
            if (lowEnergy < 0.001f) lowEnergy = 0f
            if (midEnergy < 0.001f) midEnergy = 0f
            if (highEnergy < 0.001f) highEnergy = 0f
        } else {
            lowEnergy = 0f
            midEnergy = 0f
            highEnergy = 0f
        }
        if (state != OrganismState.SPEAKING) playbackAmplitude = 0f
        if (state != OrganismState.PROCESSING && state != OrganismState.UNDERSTANDING) activity = 0f
        if (state != OrganismState.EXECUTING_TOOLS) {
            for (i in toolProgress.indices) toolProgress[i] = 0f
        }

        if (completionStart >= 0f) {
            val t = (transitionAge - completionStart) / COMPLETION_DURATION
            completionPulse = if (t in 0f..1f) (1f - (2f * t - 1f) * (2f * t - 1f)).coerceIn(0f, 1f) else 0f
            if (t > 1f) completionStart = -1f
        } else completionPulse = 0f

        val realEnergy = lowEnergy > 0.001f || midEnergy > 0.001f || highEnergy > 0.001f || playbackAmplitude > 0.001f
        val realWork = activity > 0.001f || hasActiveTool()
        val pulse = completionPulse > 0.001f
        isSettled = !moving && !realEnergy && !realWork && !pulse
        return !isSettled
    }

    fun needsFrame(): Boolean = !isSettled || state == OrganismState.WAKING || state == OrganismState.DISMISSAL || lowEnergy > 0.001f || midEnergy > 0.001f || highEnergy > 0.001f || playbackAmplitude > 0.001f || activity > 0.001f || hasActiveTool()

    fun hasActiveTool(): Boolean {
        for (i in toolProgress.indices) if (toolProgress[i] > 0f && toolProgress[i] < 1f) return true
        return false
    }

    fun toolRevision(): Int = toolRevision

    private fun setProfile(profile: StateProfile) {
        for (i in targets.indices) targets[i] = profile.value(i)
    }

    private fun energyDecay(dt: Float): Float = 1f - min(1f, dt * 7f)

    companion object {
        const val MAX_TOOLS = 4
        const val WAKE_DURATION = 0.82f
        const val DISMISS_DURATION = 0.72f
        const val COMPLETION_DURATION = 0.62f
        private const val STIFFNESS = 210f
        private const val DAMPING = 24f
        private const val POSITION_EPSILON = 0.0008f
        private const val VELOCITY_EPSILON = 0.003f
    }
}
