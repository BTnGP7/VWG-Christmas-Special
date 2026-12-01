package com.example.vwg_christmas_special.infofeier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FlyerAnnouncementTest {
    private var robotHasFocus = false
    private var speechAttempts = 0
    private var speechStarts = 0
    private var speechEnded: (() -> Unit)? = null
    private var timerStarts = 0
    private var timerElapsed: (() -> Unit)? = null
    private var finishes = 0

    private val announcement = FlyerAnnouncement(
        speak = { onSpeechEnded ->
            speechAttempts++
            if (robotHasFocus) {
                speechStarts++
                speechEnded = onSpeechEnded
            }
            robotHasFocus
        },
        startDisplayTimer = { onElapsed ->
            timerStarts++
            timerElapsed = onElapsed
        },
        finish = { finishes++ },
    )

    private fun gainFocus() {
        robotHasFocus = true
        announcement.onRobotFocusChanged(true)
    }

    private fun endSpeech() = checkNotNull(speechEnded).invoke()

    private fun elapseTimer() = checkNotNull(timerElapsed).invoke()

    @Test
    fun nothingHappensWithoutRobotFocus() {
        announcement.onRobotFocusChanged(false)
        announcement.onRobotFocusChanged(false)

        assertEquals(0, speechAttempts)
        assertEquals(0, timerStarts)
        assertEquals(0, finishes)
    }

    @Test
    fun speechStartsOnlyOnceFocusIsAvailableAndNeverRestarts() {
        announcement.onRobotFocusChanged(false)
        assertEquals(0, speechAttempts)

        gainFocus()
        announcement.onRobotFocusChanged(true)
        announcement.onRobotFocusChanged(false)
        announcement.onRobotFocusChanged(true)

        assertEquals(1, speechStarts)
        assertEquals(1, speechAttempts)
    }

    @Test
    fun speechIsRetriedWhenItCouldNotStartDespiteReportedFocus() {
        announcement.onRobotFocusChanged(true)
        assertEquals(1, speechAttempts)
        assertEquals(0, speechStarts)

        gainFocus()

        assertEquals(2, speechAttempts)
        assertEquals(1, speechStarts)
    }

    @Test
    fun displayTimerStartsOnlyAfterSpeechEndsAndOnlyOnce() {
        gainFocus()
        assertEquals(0, timerStarts)
        assertNull(timerElapsed)

        endSpeech()
        endSpeech()
        announcement.onRobotFocusChanged(true)

        assertEquals(1, timerStarts)
        assertEquals(0, finishes)
    }

    @Test
    fun runFinishesExactlyOnceWhenTheTimerRunsOut() {
        gainFocus()
        endSpeech()

        elapseTimer()
        elapseTimer()

        assertEquals(1, finishes)
        assertEquals(1, timerStarts)
    }

    @Test
    fun cancelledBeforeFocusNeverSpeaks() {
        announcement.cancel()

        gainFocus()

        assertEquals(0, speechAttempts)
    }

    @Test
    fun cancelledWhileSpeakingIgnoresTheSpeechEndAndStartsNoTimer() {
        gainFocus()
        assertNotNull(speechEnded)

        announcement.cancel()
        endSpeech()

        assertEquals(0, timerStarts)
        assertEquals(0, finishes)
    }

    @Test
    fun cancelledWhileDisplayingIgnoresTheTimerAndNeverFinishes() {
        gainFocus()
        endSpeech()

        announcement.cancel()
        elapseTimer()

        assertEquals(0, finishes)
    }

    @Test
    fun cancelledRunStaysDeadWhenFocusIsRegained() {
        gainFocus()
        announcement.cancel()

        announcement.onRobotFocusChanged(false)
        announcement.onRobotFocusChanged(true)
        endSpeech()

        assertEquals(1, speechAttempts)
        assertEquals(0, timerStarts)
        assertEquals(0, finishes)
    }

    @Test
    fun cancelAfterFinishChangesNothing() {
        gainFocus()
        endSpeech()
        elapseTimer()

        announcement.cancel()
        announcement.cancel()

        assertEquals(1, finishes)
    }
}
