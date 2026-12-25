package com.zeno.assistant.core.organism

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** 0=user, 1=reply, 2=tool, matching the reference palette indexing. */
data class QueuedWord(val text: String, val kind: Int, val delivery: Delivery = Delivery.NORMAL, val toolId: String? = null)

enum class Delivery { NORMAL, TRANSCRIPT, TOOL }
enum class ToolStatus { PENDING, RUNNING, SUCCESS, FAILED }
data class ToolStep(val id: String, val label: String, val status: ToolStatus, val detail: String = "")

class Word(
    var text: String,
    val kind: Int,
    val color: IntArray,
    val toolId: String?,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var scale: Float,
    var scaleVelocity: Float,
    val phase: Float,
) {
    var age = 0f
    var width = 0f
    var targetX = 0f
    var targetY = 0f
}

class Spark(val x0: Float, val y0: Float, val vx0: Float, val vy0: Float, val color: IntArray) {
    var x = x0
    var y = y0
    var vx = vx0
    var vy = vy0
    var time = 0f
}

/** Whole-word token buffering. Incomplete final fragments are held until finish(). */
class TokenBuffer(private val onWord: (String) -> Unit) {
    private val pending = StringBuilder()
    fun append(token: String) {
        for (character in token) {
            if (character.isWhitespace() || character == '\u00A0') flush()
            else pending.append(character)
        }
    }
    fun finish() { flush() }
    fun reset() { pending.setLength(0) }
    private fun flush() {
        if (pending.isNotEmpty()) {
            onWord(pending.toString())
            pending.setLength(0)
        }
    }
}

/** Reference word springs, layout, birth rings and sparks, plus explicit streaming/transcript APIs. */
class WordEngine(private val random: Random = Random.Default) {
    val words = mutableListOf<Word>()
    val sparks = mutableListOf<Spark>()
    val queue = ArrayDeque<QueuedWord>()
    var width = 440f
        private set
    var measure: (String) -> Float = { it.length * 8.5f }
        private set
    var replyText = ""
        private set
    var replyOverflow = false
        private set
    var reducedMotion = false
    private var timer = 0f
    private var backlogGap = 0f
    private val toolWords = linkedMapOf<String, String>()
    private val replyBuffer = TokenBuffer { enqueue(it, 1, Delivery.NORMAL) }
    private val transcriptBuffer = TokenBuffer { enqueue(it, 0, Delivery.TRANSCRIPT) }

    fun setWidth(value: Float) {
        width = value.coerceAtLeast(1f)
        layout()
    }

    fun setMeasure(measurer: (String) -> Float) {
        measure = measurer
        layout()
    }

    fun emit(text: String, kind: Int) {
        text.split(WHITESPACE).filter { it.isNotEmpty() }.forEach { enqueue(it, kind, Delivery.NORMAL) }
        if (kind == 1) replyText = text
    }

    fun appendReplyToken(token: String) {
        replyText += token
        replyBuffer.append(token)
    }

    fun finishReply() { replyBuffer.finish() }

    fun emitTranscript(text: String) {
        text.split(WHITESPACE).filter { it.isNotEmpty() }.forEach { enqueue(it, 0, Delivery.TRANSCRIPT) }
    }

    fun appendTranscriptToken(token: String) { transcriptBuffer.append(token) }
    fun finishTranscript() { transcriptBuffer.finish() }

    fun toolStep(step: ToolStep) {
        val old = toolWords[step.id]
        val text = if (step.status == ToolStatus.SUCCESS) {
            if (step.detail.isEmpty()) "${step.label}✓" else "${step.label}✓${step.detail}"
        } else step.label
        if (old == text) return
        toolWords[step.id] = text
        val visible = words.firstOrNull { it.toolId == step.id }
        if (visible != null) {
            visible.text = text
            layout()
            return
        }
        queue.removeAll { it.toolId == step.id }
        enqueue(text, 2, Delivery.TOOL, step.id)
    }

    fun clear() {
        words.forEach { burst(it) }
        words.clear(); queue.clear(); timer = 0f; backlogGap = 0f
        toolWords.clear(); replyText = ""; replyOverflow = false; replyBuffer.reset(); transcriptBuffer.reset()
    }

    fun hasLongReply(): Boolean = replyOverflow || replyText.trim().length > 160 || replyText.split(WHITESPACE).count { it.isNotEmpty() } > 24

    fun hit(x: Float, y: Float): Boolean {
        val hit = words.firstOrNull { abs(x - it.x) < it.width / 2f && abs(y - it.y) < 16f } ?: return false
        burst(hit); words.remove(hit); layout(); return true
    }

    fun hasPending(): Boolean = queue.isNotEmpty() || words.any { abs(it.scale - 1f) > .002f || abs(it.x - it.targetX) > .1f || abs(it.y - it.targetY) > .1f } || sparks.isNotEmpty()

    fun step(h: Float, time: Float, coreX: Float, coreY: Float, theme: Theme, reducedMotion: Boolean, eaten: () -> Unit, born: () -> Unit) {
        this.reducedMotion = reducedMotion
        timer -= h
        if (queue.isEmpty()) { timer = 0f; backlogGap = 0f }
        while (queue.isNotEmpty() && timer <= 0f) {
            val queued = queue.removeFirst()
            val color = theme.colors[queued.kind % 3]
            val word = Word(queued.text, queued.kind, color, queued.toolId, coreX, coreY,
                if (reducedMotion) 0f else (random.nextFloat() - .5f) * 200f,
                if (reducedMotion) 0f else -220f,
                if (reducedMotion) 1f else .1f, 0f, random.nextFloat() * 6f)
            words.add(word)
            timer += when (queued.delivery) {
                Delivery.TOOL -> .5f
                Delivery.TRANSCRIPT -> .035f + random.nextFloat() * .02f
                Delivery.NORMAL -> {
                    val normal = .09f + random.nextFloat() * .12f
                    if (backlogGap > 0f) min(normal, backlogGap) else normal
                }
            }
            layout()
            if (reducedMotion) { word.x = word.targetX; word.y = word.targetY }
            born()
        }
        if (queue.isEmpty()) backlogGap = 0f
        for (word in words) {
            word.age += h
            val fx = word.targetX + if (reducedMotion) 0f else sin(time * 1.4f + word.phase) * 2f
            val fy = word.targetY + if (reducedMotion) 0f else sin(time * 1.9f + word.phase) * 3f
            word.vx += ((fx - word.x) * 90f - word.vx * 11f) * h
            word.vy += ((fy - word.y) * 90f - word.vy * 11f) * h
            word.x += word.vx * h; word.y += word.vy * h
            word.scaleVelocity += ((1f - word.scale) * 220f - word.scaleVelocity * 13f) * h
            word.scale += word.scaleVelocity * h
        }
        val iterator = sparks.iterator()
        while (iterator.hasNext()) {
            val spark = iterator.next()
            spark.time += h
            val pull = max(0f, spark.time - .25f) * 60f
            spark.vx += ((coreX - spark.x) * pull - spark.vx * 3f) * h
            spark.vy += ((coreY - spark.y) * pull - spark.vy * 3f) * h
            spark.x += spark.vx * h; spark.y += spark.vy * h
            val consumed = spark.time > .35f && hypot(spark.x - coreX, spark.y - coreY) < 30f
            if (consumed) eaten()
            if (consumed || spark.time >= 2f) iterator.remove()
        }
    }

    fun layout() {
        val lines = mutableListOf(mutableListOf<Word>())
        var lineWidth = 0f
        for (word in words) {
            word.width = measure(word.text) + 20f
            if (lineWidth + word.width > width - 40f && lineWidth > 0f) {
                lines.add(mutableListOf()); lineWidth = 0f
            }
            lines.last().add(word); lineWidth += word.width + 6f
        }
        while (lines.size > 4) {
            replyOverflow = true
            lines.removeAt(0).forEach { word -> burst(word); words.remove(word) }
        }
        lines.forEachIndexed { j, line ->
            var x = width / 2f - line.fold(-6f) { total, word -> total + word.width + 6f } / 2f
            line.forEach { word ->
                word.targetX = x + word.width / 2f
                word.targetY = 165f - (lines.size - 1 - j) * 38f
                if (reducedMotion) { word.x = word.targetX; word.y = word.targetY }
                x += word.width + 6f
            }
        }
    }

    private fun enqueue(text: String, kind: Int, delivery: Delivery, toolId: String? = null) {
        if (text.isEmpty()) return
        queue.addLast(QueuedWord(text, kind, delivery, toolId))
        if (delivery == Delivery.NORMAL && queue.size > 3) {
            val candidate = .240f / queue.size
            backlogGap = if (backlogGap == 0f) candidate else min(backlogGap, candidate)
        }
    }

    private fun burst(word: Word) {
        if (reducedMotion) return
        for (i in 0 until 9) {
            val a = i * .7f + random.nextFloat()
            sparks.add(Spark(word.x + (random.nextFloat() - .5f) * word.width, word.y,
                cos(a) * (80f + random.nextFloat() * 120f), sin(a) * (80f + random.nextFloat() * 120f), word.color))
        }
    }

    private companion object { val WHITESPACE = Regex("[\\s\\p{Z}]+") }
}
