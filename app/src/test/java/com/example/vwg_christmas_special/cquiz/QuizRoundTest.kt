package com.example.vwg_christmas_special.cquiz

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizRoundTest {
    // Equal answer text at different indices must never affect scoring.
    private val pool = (1..12).map {
        QuizQuestion("q$it", "Frage $it", List(4) { "Antwort" }, it % 4)
    }

    @Test
    fun fiveDistinctQuestionsExcludeRecentIdsAndVaryBetweenDraws() {
        val recent = pool.take(5).map { it.id }
        val draws = (0..20).map { seed -> selectQuestions(pool, recent, Random(seed)) }
        for (draw in draws) {
            assertEquals(5, draw.map { it.id }.distinct().size)
            assertTrue(draw.none { it.id in recent })
        }
        assertTrue(draws.distinct().size > 1)
    }

    @Test
    fun cooldownOnlyFillsMissingSlotsEvenWhenAllQuestionsAreRecent() {
        val recent = pool.take(5).map { it.id }
        for (size in 5..9) {
            val draw = selectQuestions(pool.take(size), recent)
            assertEquals(5, draw.distinctBy { it.id }.size)
            assertEquals(size - 5, draw.count { it.id !in recent })
        }
    }

    @Test
    fun scoreChangesOnlyOncePerQuestionAndOnlyForTheCorrectIndex() {
        val round = QuizRound(pool.take(5))
        repeat(5) { n ->
            val correct = pool[n].correctAnswerIndex
            assertFalse(round.advance())
            assertTrue(round.answer(if (n % 2 == 0) correct else (correct + 1) % 4))
            assertFalse(round.answer(correct))
            assertTrue(round.advance())
        }
        assertEquals(3, round.score)
        assertNull(round.current)
        assertFalse(round.answer(0))
        assertFalse(round.advance())
    }
}
