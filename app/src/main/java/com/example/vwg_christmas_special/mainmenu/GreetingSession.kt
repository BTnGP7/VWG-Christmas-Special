package com.example.vwg_christmas_special.mainmenu

/**
 * One greeting per occupied detection session, independent of changing human IDs or group size.
 * Only ten continuously observed empty seconds rearm it; unobserved time never counts as absence.
 */
class GreetingSession {
    private var greeted = false
    private var present = false
    private var absentSince: Long? = null

    val shouldGreet: Boolean
        get() = present && !greeted

    /** Applies a detection sample using a monotonic clock in milliseconds. */
    fun update(hasHumans: Boolean, nowMillis: Long) {
        if (hasHumans) {
            if (absentSince?.let { nowMillis - it >= ABSENCE_MILLIS } == true) {
                greeted = false
            }
            absentSince = null
        } else if (absentSince == null) {
            absentSince = nowMillis
        }
        present = hasHumans
    }

    /** Consumes the greeting only when the robot actually accepts its speech request. */
    fun markGreeted() {
        greeted = true
    }

    /** Keeps the session latch across navigation/recreation but invalidates unobserved absence. */
    fun stopObserving() {
        present = false
        absentSince = null
    }

    private companion object {
        const val ABSENCE_MILLIS = 10_000L
    }
}
