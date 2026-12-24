package com.zeno.assistant.core.organism

/** The twelve physical configurations of a single organism, not twelve animations. */
enum class OrganismState(
    val label: String,
    val description: String,
    val profile: StateProfile,
    val haptic: HapticSignature,
) {
    DORMANT("Dormant", "Folded to mineral. Rendering stops when the geometry settles.",
        StateProfile(fold = 0.96f, aperture = 0.07f, spread = 0.34f, tension = 0.13f, filaments = 0f, signal = 0f, detail = 0.08f), HapticSignature.NONE),
    WAKING("Waking", "Fragments separate. The aperture opens under tension.",
        StateProfile(fold = 0.12f, aperture = 0.85f, spread = 1.04f, tension = 0.76f, filaments = 0.82f, signal = 0.72f, detail = 0.58f), HapticSignature.WAKE),
    READY("Ready", "A stable aperture. The organism is present, not performing.",
        StateProfile(fold = 0.08f, aperture = 0.88f, spread = 1f, tension = 0.48f, filaments = 0.76f, signal = 0.34f, detail = 0.42f), HapticSignature.READY),
    LISTENING("Listening", "Low, mid and high microphone energy deform separate anatomy.",
        StateProfile(fold = 0.04f, aperture = 0.98f, spread = 1.07f, tension = 0.68f, filaments = 0.86f, signal = 0.54f, detail = 0.76f), HapticSignature.LISTENING),
    UNDERSTANDING("Understanding", "Membranes draw inward. The pathways reorganize.",
        StateProfile(fold = 0.16f, aperture = 0.72f, spread = 0.91f, tension = 0.82f, filaments = 0.93f, signal = 0.62f, detail = 0.58f, alignment = 0.18f), HapticSignature.UNDERSTANDING),
    PROCESSING("Processing", "Internal pathways carry only real computational activity.",
        StateProfile(fold = 0.10f, aperture = 0.78f, spread = 0.97f, tension = 0.72f, filaments = 0.98f, signal = 0.66f, detail = 0.88f, alignment = 0.34f), HapticSignature.PROCESSING),
    EXECUTING_TOOLS("Executing tools", "Branches represent actual tool lifecycle events. None are running here.",
        StateProfile(fold = 0.06f, aperture = 0.89f, spread = 1.08f, tension = 0.58f, filaments = 0.95f, signal = 0.62f, detail = 0.62f, toolReach = 0.75f), HapticSignature.TOOLS),
    SPEAKING("Speaking", "Playback amplitude drives traveling waves, not generated text.",
        StateProfile(fold = 0.07f, aperture = 0.91f, spread = 1.02f, tension = 0.78f, filaments = 0.88f, signal = 0.72f, detail = 0.83f), HapticSignature.SPEAKING),
    INTERRUPTED("Interrupted", "Propagation stops immediately. The last meaningful shape settles.",
        StateProfile(fold = 0.23f, aperture = 0.75f, spread = 0.86f, tension = 0.33f, filaments = 0.42f, signal = 0.18f, detail = 0.24f, alignment = -0.12f), HapticSignature.INTERRUPTION),
    COMPLETED("Completed", "One restrained resolution pulse; connections return to order.",
        StateProfile(fold = 0.05f, aperture = 0.86f, spread = 0.96f, tension = 0.42f, filaments = 0.88f, signal = 0.48f, detail = 0.34f, alignment = 0.55f), HapticSignature.COMPLETION),
    ERROR("Error", "A fragment falls out of alignment; a connection becomes discontinuous.",
        StateProfile(fold = 0.14f, aperture = 0.81f, spread = 0.94f, tension = 0.54f, filaments = 0.58f, signal = 0.40f, detail = 0.48f, alignment = -0.66f, distortion = 0.84f), HapticSignature.ERROR),
    DISMISSAL("Dismissal", "Filaments retract. Membranes fold. The aperture closes.",
        StateProfile(fold = 0.94f, aperture = 0.09f, spread = 0.38f, tension = 0.18f, filaments = 0.04f, signal = 0f, detail = 0.10f), HapticSignature.DISMISSAL),
}

data class StateProfile(
    val fold: Float = 0f,
    val aperture: Float = 0f,
    val spread: Float = 1f,
    val tension: Float = 0f,
    val filaments: Float = 0f,
    val signal: Float = 0f,
    val detail: Float = 0f,
    val alignment: Float = 0f,
    val toolReach: Float = 0f,
    val distortion: Float = 0f,
) {
    fun value(index: Int): Float = when (index) {
        0 -> fold; 1 -> aperture; 2 -> spread; 3 -> tension; 4 -> filaments
        5 -> signal; 6 -> detail; 7 -> alignment; 8 -> toolReach; 9 -> distortion
        else -> error("Unknown profile field $index")
    }

    companion object {
        const val SIZE = 10
    }
}

enum class HapticSignature { NONE, WAKE, READY, LISTENING, UNDERSTANDING, PROCESSING, TOOLS, SPEAKING, INTERRUPTION, COMPLETION, ERROR, DISMISSAL }
