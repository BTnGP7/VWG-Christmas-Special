package com.example.vwg_christmas_special.mainmenu

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boundary tests for occupied sessions, brief detection gaps and unobserved time. */
class GreetingSessionTest {
    @Test
    fun firstArrivalWaitsUntilSpeechIsAcceptedAndDoesNotRepeat() {
        val session = GreetingSession()
        assertFalse(session.shouldGreet)
        session.update(true, 0)
        assertTrue(session.shouldGreet)
        session.update(true, 1_000)
        assertTrue(session.shouldGreet)
        session.markGreeted()
        session.update(true, 60_000)
        assertFalse(session.shouldGreet)
    }

    @Test
    fun gapShorterThanTenSecondsDoesNotRearm() {
        val session = greetedSession()
        session.update(false, 1_000)
        session.update(true, 10_999)
        assertFalse(session.shouldGreet)
    }

    @Test
    fun exactlyTenEmptySecondsRearmsOnArrivalNotWhileEmpty() {
        val session = greetedSession()
        session.update(false, 1_000)
        session.update(false, 8_000)
        assertFalse(session.shouldGreet)
        session.update(true, 11_000)
        assertTrue(session.shouldGreet)
        session.markGreeted()
        session.update(true, 90_000)
        assertFalse(session.shouldGreet)
    }

    @Test
    fun briefReappearanceRestartsTheAbsenceWindow() {
        val session = greetedSession()
        session.update(false, 1_000)
        session.update(true, 8_000)
        session.update(false, 9_000)
        session.update(true, 18_999)
        assertFalse(session.shouldGreet)
    }

    @Test
    fun navigationAndRecreationDoNotCountAsDetectedAbsence() {
        val session = greetedSession()
        session.update(false, 1_000)
        session.stopObserving()
        session.update(true, 90_000)
        assertFalse(session.shouldGreet)
        session.update(false, 91_000)
        session.update(true, 101_000)
        assertTrue(session.shouldGreet)
    }

    private fun greetedSession() = GreetingSession().apply {
        update(true, 0)
        markGreeted()
    }
}
