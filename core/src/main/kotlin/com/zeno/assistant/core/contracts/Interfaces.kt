package com.zeno.assistant.core.contracts

/** These are deliberately small boundaries; implementations are added only when verified. */
interface SpeechRecognizer {
    suspend fun transcribe(samples: ShortArray, sampleRate: Int): String
    fun close()
}

interface SpeechSynthesizer {
    suspend fun synthesize(text: String, speed: Float): ShortArray
    fun cancel()
    fun close()
}

interface LanguageModel {
    suspend fun stream(prompt: String, onToken: (String) -> Unit)
    fun cancel()
}

interface WakeWordEngine {
    fun feed(samples: ShortArray, sampleRate: Int): WakeDetection?
    fun close()
}

data class WakeDetection(val phrase: String, val confidence: Float, val sampleOffset: Int)

interface IntentRouter {
    fun route(text: String): String?
}

interface AppResolver {
    fun resolve(name: String): String?
}

interface Capability {
    val id: String
    val description: String
    val risk: Risk
    val inputSchema: String get() = "{}"
    val outputSchema: String get() = "{}"
    val timeoutMillis: Long get() = 10_000L
    val permissions: List<String> get() = emptyList()
    suspend fun execute(input: Map<String, String>): Map<String, String>
    fun cancel()
}

interface ToolRegistry {
    fun find(id: String): Capability?
    fun all(): List<Capability>
}

enum class Risk { LOW, MODERATE, HIGH }

interface TaskPlanner {
    fun plan(request: String): List<String>
}

interface MemoryStore {
    fun search(query: String, limit: Int): List<String>
    fun save(value: String)
    fun delete(id: String)
}

interface AudioArbiter {
    val state: AudioResourceState
    fun acquire(owner: String): Boolean
    fun release(owner: String)
}

enum class AudioResourceState { AVAILABLE, OWNED, PREEMPTED, SUSPENDED, RECOVERING }

interface DspProcessor {
    fun process(samples: ShortArray, sampleRate: Int): FloatArray
}

interface OverlayController {
    fun showCompact()
    fun expand()
    fun dismiss()
}

interface AnimationEngine {
    fun transitionTo(state: String)
    fun suspend()
    fun resume()
}

interface Haptics {
    fun play(signature: String)
}

interface NotificationController {
    fun stopEverything()
    fun startEverything()
}

interface PowerManager {
    val screenOn: Boolean
    val charging: Boolean
}

interface Diagnostics {
    fun snapshot(): Map<String, String>
}
