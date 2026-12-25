package com.zeno.assistant.core.organism

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** The reference's eight droplets; index zero is the core. No Android types or clock access. */
class Droplet {
    var x = 0f
    var y = 0f
    var z = 0f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var r = .2f
    var vr = 0f
}

class Spring(initial: Float = 0f) {
    var value = initial
    var velocity = 0f
    fun step(target: Float, stiffness: Float, damping: Float, h: Float) {
        velocity += ((target - value) * stiffness - velocity * damping) * h
        value += velocity * h
    }
}

data class DropletTarget(val x: Float, val y: Float, val z: Float, val radius: Float, val stiffness: Float, val damping: Float)

data class ScreenPoint(val x: Float, val y: Float)

data class WorldPoint(val x: Float, val y: Float)

/** Exact reference target(), with real low-band and playback PCM replacing its synthetic voice(). */
fun target(i: Int, state: OrganismState, time: Float, low: Float = 0f, playback: Float = 0f): DropletTarget {
    require(i in 0..7) { "Droplet index must be 0..7" }
    val a = i * 2.399f + time * .5f
    var z = sin(i * 1.9f + time * .7f) * .18f
    var x = cos(a) * .22f
    var y = sin(a * 1.3f) * .22f
    var r = if (i == 0) .42f else .2f
    var k = 38f
    var d = 6f
    if (state == OrganismState.DORMANT || state == OrganismState.DISMISSAL) {
        x *= .1f
        y = if (state == OrganismState.DISMISSAL) -.5f else y * .1f
        z = 0f
        r = if (i == 0) if (state == OrganismState.DISMISSAL) .03f else .14f else .02f
        k = 26f
    }
    if (state == OrganismState.LISTENING) {
        val v = low.coerceIn(0f, 1f)
        x *= 1f + v * 1.3f
        y *= 1f + v * 1.3f
        r *= 1f + v * .22f
    }
    if (state == OrganismState.UNDERSTANDING) {
        x *= .25f; y *= .25f; z *= .25f; k = 120f; d = 12f
    }
    if (state == OrganismState.PROCESSING) {
        if (i > 0) {
            val q = .45f + i * .05f
            val w = time * (3.2f - i * .3f) + i * 1.3f
            x = cos(w) * q; y = sin(w) * q * .45f; z = sin(w) * .25f
            r = .24f * .8f.pow(i - 1)
        } else r = .38f
        k = 55f; d = 7f
    }
    if (state == OrganismState.EXECUTING_TOOLS) {
        val w = i * kotlin.math.PI.toFloat() / 4f + time * 1.3f
        x = cos(w) * .6f; y = sin(w) * .6f; z = 0f
        r = .15f + .07f * max(0f, sin(time * 3f - i * .8f))
        k = 70f; d = 8f
    }
    if (state == OrganismState.SPEAKING) {
        val v = playback.coerceIn(0f, 1f)
        r *= 1f + v * .3f * sin(time * 11f - i)
        x *= 1f + v; y *= .8f
    }
    if (state == OrganismState.ERROR && i > 0) {
        x += if (i % 2 == 1) .42f else -.42f
        y += if (i % 2 == 1) -.16f else .16f
    }
    if (state == OrganismState.COMPLETED) {
        x *= .15f; y *= .15f; z *= .15f; r = if (i == 0) .55f else .22f
    }
    return DropletTarget(x, y, z, r * (1f + .05f * sin(time * 2.1f)), k, d)
}

/** The reference's fixed step, split into pure Kotlin helpers; state only changes targets/impulses. */
fun step(model: LiquidPhysics, h: Float) {
    model.step(h)
}

class LiquidPhysics(initial: OrganismState = OrganismState.READY) {
    val droplets = Array(8) { Droplet() }
    val wob = Spring()
    val hi = Spring()
    val crystal = Spring()
    val glow = Spring(1f)
    val color = floatArrayOf(216f, 170f, 88f)
    val words = WordEngine()
    var state = initial
        private set
    var time = 0f
        private set
    var theme = Theme.BRASS
        private set
    var reducedMotion = false
        set(value) { field = value; words.reducedMotion = value }
    var recording = false
    var pointerX = 0f
        private set
    var pointerY = 0f
        private set
    var pointerIn = false
        private set
    var drag = -1
        private set
    var low = 0f
    var mid = 0f
    var high = 0f
    var playback = 0f
    var widthDp = 440f
        private set
    var sceneScale = 1f
        private set
    var dormantGrace = 0f
        private set

    fun setSize(width: Float) {
        widthDp = width.coerceAtLeast(1f)
        sceneScale = min(1f, widthDp / 440f)
        words.setWidth(widthDp)
    }

    fun setState(next: OrganismState) {
        if (state == next) return
        val previous = state
        state = next
        if (next == OrganismState.DORMANT && previous != OrganismState.DISMISSAL) dormantGrace = .72f
        if (next != OrganismState.DORMANT) dormantGrace = 0f
        if (next in clearStates) words.clear()
        if (next == OrganismState.ERROR) words.clear()
        if (next == OrganismState.WAKING) kick(2.6f)
        if (next == OrganismState.INTERRUPTED) kick(3.2f)
        if (next == OrganismState.COMPLETED && !reducedMotion) wob.velocity += 1.4f
        if (next == OrganismState.ERROR) kick(1.4f)
        if (next == OrganismState.DORMANT || next == OrganismState.DISMISSAL || next == OrganismState.INTERRUPTED) {
            low = 0f; mid = 0f; high = 0f; playback = 0f
        }
    }

    fun setTheme(next: Theme) {
        if (theme == next) return
        theme = next
        if (!reducedMotion) wob.velocity += 1f
    }

    fun kick(power: Float) {
        if (reducedMotion) return
        droplets.forEachIndexed { i, b ->
            val a = i * 2.4f
            b.vx += cos(a) * power
            b.vy += sin(a) * power
        }
        wob.velocity += power * .5f
    }

    fun pointer(x: Float, y: Float, inside: Boolean = true) {
        pointerX = x; pointerY = y; pointerIn = inside
    }

    fun pointerScreen(x: Float, y: Float, inside: Boolean = true) {
        val k = worldScale()
        pointer((x - widthDp / 2f) / k, (STAGE_HEIGHT * .725f - y) / k, inside)
    }

    fun hitDroplet(): Int {
        var best = 9f
        var index = -1
        droplets.forEachIndexed { i, b ->
            val d = hypot(b.x - pointerX, b.y - pointerY) - b.r
            if (d < best) { best = d; index = i }
        }
        return if (best > .3f) -1 else index
    }

    fun beginDrag(): Boolean {
        drag = hitDroplet()
        if (drag >= 0) {
            if (!reducedMotion) wob.velocity += .9f
            return true
        }
        return false
    }

    fun endDrag() { drag = -1 }

    fun worldScale(): Float = STAGE_HEIGHT / 2f / (1.154f * 1.2f) * sceneScale

    fun screen(x: Float, y: Float): ScreenPoint = ScreenPoint(widthDp / 2f + x * worldScale(), STAGE_HEIGHT * .725f - y * worldScale())

    fun step(h: Float) {
        time += h
        if (dormantGrace > 0f) dormantGrace = max(0f, dormantGrace - h)
        val visualTime = if (reducedMotion) 0f else time
        val core = screen(droplets[0].x, droplets[0].y)
        words.step(h, time, core.x, core.y, theme, reducedMotion, { if (!reducedMotion) wob.velocity += .012f }) {
            if (!reducedMotion) { droplets[0].vy -= .25f; wob.velocity += .25f }
        }
        val lean = if (pointerIn && drag < 0 && state.ordinal in 2..9 && hypot(pointerX - droplets[0].x, pointerY - droplets[0].y) < 1.4f) .12f else 0f
        droplets.forEachIndexed { i, b ->
            val t = target(i, state, visualTime, low, playback)
            val x = t.x + pointerX * lean
            val y = t.y + pointerY * lean
            var ax = (x - b.x) * t.stiffness - b.vx * t.damping
            var ay = (y - b.y) * t.stiffness - b.vy * t.damping
            var az = (t.z - b.z) * t.stiffness - b.vz * t.damping
            if (i > 0 && state != OrganismState.PROCESSING && state != OrganismState.EXECUTING_TOOLS) {
                ax += (droplets[0].x - b.x) * 9f
                ay += (droplets[0].y - b.y) * 9f
                az += (droplets[0].z - b.z) * 9f
            }
            if (i == drag) {
                ax = (pointerX - b.x) * 260f - b.vx * 20f
                ay = (pointerY - b.y) * 260f - b.vy * 20f
            } else if (drag >= 0) {
                ax += (droplets[drag].x - b.x) * 22f
                ay += (droplets[drag].y - b.y) * 22f
            }
            b.vx += ax * h; b.vy += ay * h; b.vz += az * h
            b.x += b.vx * h; b.y += b.vy * h; b.z += b.vz * h
            b.vr += ((t.radius - b.r) * 90f - b.vr * 9f) * h
            b.r = max(.01f, b.r + b.vr * h)
        }
        val off = state == OrganismState.DORMANT || state == OrganismState.DISMISSAL
        val wobTarget = if (off || reducedMotion) 0f else .012f + if (state == OrganismState.LISTENING) mid.coerceIn(0f, 1f) * .10f else 0f
        wob.step(wobTarget, 160f, 5f, h)
        hi.step(if (state == OrganismState.LISTENING && !reducedMotion) high.coerceIn(0f, 1f) * .13f else 0f, 220f, 14f, h)
        crystal.step(if (state == OrganismState.UNDERSTANDING) 1f else 0f, 70f, 9f, h)
        glow.step(if (off) 0f else 1f, 30f, 9f, h)
        val goal = goalColor()
        for (i in color.indices) color[i] += (goal[i] - color[i]) * h * 3f
    }

    fun needsFrame(): Boolean {
        if (state == OrganismState.DORMANT) return dormantGrace > 0f
        if (!reducedMotion) return true
        if (words.hasPending()) return true
        val visualTime = 0f
        if (drag >= 0) return true
        return droplets.indices.any { i ->
            val b = droplets[i]
            val t = target(i, state, visualTime, low, playback)
            val cohesion = if (i > 0 && state != OrganismState.PROCESSING && state != OrganismState.EXECUTING_TOOLS) 9f else 0f
            val ex = (t.x * t.stiffness + droplets[0].x * cohesion) / (t.stiffness + cohesion)
            val ey = (t.y * t.stiffness + droplets[0].y * cohesion) / (t.stiffness + cohesion)
            val ez = (t.z * t.stiffness + droplets[0].z * cohesion) / (t.stiffness + cohesion)
            abs(ex - b.x) + abs(ey - b.y) + abs(ez - b.z) + abs(t.radius - b.r) > .003f || abs(b.vx) + abs(b.vy) + abs(b.vz) + abs(b.vr) > .01f
        } || abs(wob.value) + abs(wob.velocity) + abs(hi.value) + abs(hi.velocity) > .002f ||
            abs(crystal.value - if (state == OrganismState.UNDERSTANDING) 1f else 0f) > .002f || abs(glow.value - 1f) > .002f ||
            color.indices.any { abs(color[it] - goalColor()[it]) > .5f }
    }

    fun warmup() { repeat(240) { step(FIXED_STEP) } }

    private fun goalColor(): IntArray = if (state == OrganismState.ERROR || recording) ERROR_COLOR else when (state) {
        OrganismState.LISTENING -> theme.colors[1]
        OrganismState.PROCESSING, OrganismState.EXECUTING_TOOLS -> theme.colors[2]
        else -> theme.colors[0]
    }

    companion object {
        const val STAGE_HEIGHT = 440f
        const val FIXED_STEP = 1f / 120f
        const val MAX_FRAME_DELTA = .05f
        val ERROR_COLOR = intArrayOf(232, 70, 56)
        private val clearStates = setOf(OrganismState.DORMANT, OrganismState.WAKING, OrganismState.LISTENING, OrganismState.PROCESSING, OrganismState.INTERRUPTED, OrganismState.DISMISSAL, OrganismState.EXECUTING_TOOLS, OrganismState.SPEAKING)
    }
}

/** Frame deltas are clamped before the fixed 120 Hz accumulator; no wall-clock access. */
class FixedStepper(private val step: (Float) -> Unit) {
    var accumulator = 0f
        private set
    fun advance(delta: Float) {
        accumulator += delta.coerceIn(0f, LiquidPhysics.MAX_FRAME_DELTA)
        while (accumulator + 0.000001f > LiquidPhysics.FIXED_STEP) {
            step(LiquidPhysics.FIXED_STEP)
            accumulator = (accumulator - LiquidPhysics.FIXED_STEP).coerceAtLeast(0f)
        }
    }
}

/** The four approved palettes, in reference order. */
enum class Theme(val label: String, val colors: Array<IntArray>) {
    BRASS("Brass", arrayOf(intArrayOf(216,170,88), intArrayOf(244,214,150), intArrayOf(190,128,60))),
    EMBER("Ember", arrayOf(intArrayOf(232,128,72), intArrayOf(246,184,128), intArrayOf(196,84,52))),
    VERDIGRIS("Verdigris", arrayOf(intArrayOf(88,176,152), intArrayOf(158,216,194), intArrayOf(52,128,116))),
    PEARL("Pearl", arrayOf(intArrayOf(214,210,200), intArrayOf(244,240,230), intArrayOf(160,164,168)));
}
