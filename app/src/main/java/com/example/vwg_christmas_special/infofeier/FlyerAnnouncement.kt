package com.example.vwg_christmas_special.infofeier

/**
 * One run of the flyer explanation: Pepper speaks once robot focus is available, the flyer then
 * stays on screen for a fixed period, and the run finishes exactly once.
 *
 * A run is terminal. After [cancel] it never speaks, starts a timer or finishes again, and a
 * recreated screen simply starts no run, so no second display timer can ever exist.
 *
 * Speech and timer are injected so the ordering rules can be tested without Pepper. All calls and
 * callbacks must happen on the main thread.
 */
internal class FlyerAnnouncement(
    /** Starts the speech; returns `false` without side effects if Pepper has no robot focus. */
    private val speak: (onSpeechEnded: () -> Unit) -> Boolean,
    /** Starts the one display timer, which must call [onElapsed] when it runs out. */
    private val startDisplayTimer: (onElapsed: () -> Unit) -> Unit,
    private val finish: () -> Unit,
) {
    private enum class Phase { WAITING_FOR_FOCUS, SPEAKING, DISPLAYING, DONE }

    private var phase = Phase.WAITING_FOR_FOCUS

    /** Reports the current robot focus. Speech starts the first time focus is available. */
    fun onRobotFocusChanged(hasFocus: Boolean) {
        if (!hasFocus || phase != Phase.WAITING_FOR_FOCUS) return
        phase = Phase.SPEAKING
        if (!speak(::onSpeechEnded)) phase = Phase.WAITING_FOR_FOCUS
    }

    /** Ends the run for good; pending speech and timer callbacks are ignored afterwards. */
    fun cancel() {
        phase = Phase.DONE
    }

    private fun onSpeechEnded() {
        if (phase != Phase.SPEAKING) return
        phase = Phase.DISPLAYING
        startDisplayTimer(::onDisplayTimeElapsed)
    }

    private fun onDisplayTimeElapsed() {
        if (phase != Phase.DISPLAYING) return
        phase = Phase.DONE
        finish()
    }
}
