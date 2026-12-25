package com.zeno.assistant.core.organism

/** Diagnostics and conservative automatic lowering; 60 fps is a target, never a claim. */
class ShaderQuality {
    var automatic = true
        private set
    var scale = 1f
        private set
    var marchSteps = 80
        private set
    var slowFrames = 0
        private set
    var reductions = 0
        private set
    private var cooldown = 0

    fun frame(intervalMs: Float) {
        if (!automatic || intervalMs <= 0f || intervalMs > 250f) return
        if (cooldown > 0) { cooldown--; return }
        if (intervalMs > 22f) slowFrames++ else slowFrames = (slowFrames - 1).coerceAtLeast(0)
        if (slowFrames < 60) return
        slowFrames = 0
        when {
            scale > .75f -> scale = .75f
            marchSteps > 64 -> marchSteps = 64
            scale > .5f -> scale = .5f
            marchSteps > 48 -> marchSteps = 48
            else -> return
        }
        reductions++
        cooldown = 90
    }

    fun setAutomatic(enabled: Boolean) {
        automatic = enabled
        slowFrames = 0
        cooldown = 0
    }

    fun setScale(value: Float) {
        require(value in setOf(1f, .75f, .5f)) { "Unsupported shader resolution scale" }
        scale = value
        automatic = false
        slowFrames = 0
    }

    fun setMarchSteps(value: Int) {
        require(value in setOf(80, 64, 48)) { "Unsupported shader march-step setting" }
        marchSteps = value
        automatic = false
        slowFrames = 0
    }

    fun reset() {
        automatic = true; scale = 1f; marchSteps = 80; slowFrames = 0; reductions = 0; cooldown = 0
    }
}
