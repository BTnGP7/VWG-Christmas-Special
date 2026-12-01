package com.example.vwg_christmas_special.mainmenu

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DoubleTapClickListenerTest {
    private class FakeScheduler : DoubleTapClickListener.TapScheduler {
        class Task(val delayMs: Long, val action: () -> Unit) {
            var cancelled = false
            var ran = false
        }

        val tasks = mutableListOf<Task>()

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            val task = Task(delayMs, action)
            tasks += task
            return { task.cancelled = true }
        }

        /** Lets the clock reach the deadline of every task that was neither cancelled nor run. */
        fun advance() {
            tasks.filter { !it.cancelled && !it.ran }.forEach {
                it.ran = true
                it.action()
            }
        }
    }

    private val scheduler = FakeScheduler()
    private var singleTaps = 0
    private var doubleTaps = 0
    private lateinit var listener: DoubleTapClickListener

    @Before
    fun createListener() {
        listener = DoubleTapClickListener(scheduler, WINDOW_MS, { singleTaps++ }, { doubleTaps++ })
    }

    @Test
    fun singleClickIsReportedOnlyWhenTheWindowHasPassed() {
        listener.onClick(null)
        assertEquals(0, singleTaps + doubleTaps)
        assertEquals(listOf(WINDOW_MS), scheduler.tasks.map { it.delayMs })
        scheduler.advance()
        assertEquals(1, singleTaps)
        assertEquals(0, doubleTaps)
    }

    @Test
    fun secondClickInsideTheWindowReportsOnlyADoubleTap() {
        listener.onClick(null)
        listener.onClick(null)
        assertEquals(1, doubleTaps)
        scheduler.advance()
        assertEquals(0, singleTaps)
        assertEquals(1, doubleTaps)
    }

    @Test
    fun aFurtherClickAfterADoubleTapStartsAFreshSequence() {
        repeat(3) { listener.onClick(null) }
        assertEquals(1, doubleTaps)
        scheduler.advance()
        assertEquals(1, singleTaps)
        assertEquals(1, doubleTaps)
    }

    @Test
    fun clicksAfterTheWindowAreIndependentSingleTaps() {
        listener.onClick(null)
        scheduler.advance()
        listener.onClick(null)
        scheduler.advance()
        assertEquals(2, singleTaps)
        assertEquals(0, doubleTaps)
    }

    @Test
    fun cancelPendingDropsTheHeldTapAndTheListenerKeepsWorking() {
        listener.onClick(null)
        listener.cancelPending()
        scheduler.advance()
        assertEquals(0, singleTaps + doubleTaps)

        listener.onClick(null)
        scheduler.advance()
        assertEquals(1, singleTaps)
    }

    @Test
    fun cancelPendingWithoutAHeldTapIsHarmless() {
        listener.cancelPending()
        listener.onClick(null)
        listener.onClick(null)
        assertEquals(1, doubleTaps)
        assertEquals(0, singleTaps)
    }

    private companion object {
        const val WINDOW_MS = 400L
    }
}
