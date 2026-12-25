package com.zeno.assistant.core.organism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WordEngineTest {
    @Test fun tokenBufferHoldsPartialWordsUntilWhitespaceOrFinish() {
        val words = mutableListOf<String>()
        val buffer = TokenBuffer { words.add(it) }
        buffer.append("hel"); buffer.append("lo "); buffer.append("wor")
        assertEquals(listOf("hello"), words)
        buffer.finish()
        assertEquals(listOf("hello", "wor"), words)
    }

    @Test fun wordsAreBornAtCoreAndSpringUpwardWithOvershoot() {
        val engine = WordEngine(Random(1))
        engine.emit("hello", 1)
        engine.step(.008333f, 0f, 123f, 234f, Theme.BRASS, false, {}, {})
        assertEquals(1, engine.words.size)
        val word = engine.words.single()
        assertEquals(123f, word.x, 2f); assertEquals(234f, word.y, 3f)
        assertTrue(word.vy < 0f); assertEquals(.1f, word.scale, .02f)
        repeat(60) { engine.step(.008333f, it / 120f, 123f, 234f, Theme.BRASS, false, {}, {}) }
        assertTrue(word.scale > .9f)
    }

    @Test fun fourLineLimitEvictsWithNineSparksPerWord() {
        val engine = WordEngine(Random(2))
        engine.setWidth(100f); engine.setMeasure { 50f }
        repeat(6) { engine.emit("word$it", 1) }
        repeat(60) { engine.step(.008333f, it / 120f, 0f, 0f, Theme.BRASS, false, {}, {}) }
        assertTrue(engine.words.size <= 4)
        assertTrue(engine.replyOverflow)
        assertEquals(18, engine.sparks.size)
    }

    @Test fun tappingWordPopsItAndEmitsNineSparks() {
        val engine = WordEngine(Random(3))
        engine.emit("tap", 0)
        engine.step(.008333f, 0f, 0f, 0f, Theme.BRASS, false, {}, {})
        val word = engine.words.single(); word.x = 100f; word.y = 100f; word.width = 40f
        assertTrue(engine.hit(100f, 100f)); assertTrue(engine.words.isEmpty()); assertEquals(9, engine.sparks.size)
    }

    @Test fun toolChipIsOnePerStepAndTickOnlyOnSuccess() {
        val engine = WordEngine(Random(4))
        engine.toolStep(ToolStep("a", "Flashlight", ToolStatus.PENDING))
        engine.step(.008333f, 0f, 0f, 0f, Theme.BRASS, false, {}, {})
        assertEquals("Flashlight", engine.words.single().text)
        engine.toolStep(ToolStep("a", "Flashlight", ToolStatus.SUCCESS))
        assertEquals(1, engine.words.size); assertEquals("Flashlight✓", engine.words.single().text)
        engine.toolStep(ToolStep("b", "Timer", ToolStatus.FAILED))
        repeat(70) { engine.step(.008333f, it / 120f, 0f, 0f, Theme.BRASS, false, {}, {}) }
        assertEquals(2, engine.words.size); assertFalse(engine.words.last().text.contains('✓'))
    }

    @Test fun transcriptUsesQuickStaggerAndBacklogDrainsWithinAbout300ms() {
        val engine = WordEngine(Random(5))
        engine.emitTranscript("one two three")
        repeat(18) { engine.step(.008333f, it / 120f, 0f, 0f, Theme.BRASS, false, {}, {}) }
        assertEquals(3, engine.words.size)
        val backlog = WordEngine(Random(6))
        backlog.emit((1..30).joinToString(" "), 1)
        repeat(42) { backlog.step(.008333f, it / 120f, 0f, 0f, Theme.BRASS, false, {}, {}) }
        assertTrue(backlog.queue.isEmpty())
    }

    @Test fun reducedMotionHasNoSparksAndLongReplyIsDetected() {
        val engine = WordEngine(Random(7)); engine.reducedMotion = true
        engine.emit("one", 1); engine.step(.008333f, 0f, 0f, 0f, Theme.BRASS, true, {}, {})
        engine.clear(); assertTrue(engine.sparks.isEmpty())
        engine.emit("word ".repeat(30), 1); assertTrue(engine.hasLongReply())
    }
}
