package com.example.vwg_christmas_special.mainmenu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Covers one-shot cleanup independently of Android and the physical robot. */
class CancellationScopeTest {
    @Test
    fun cancelInvalidatesBeforeReleasingEveryResourceOnce() {
        val scope = CancellationScope { throw AssertionError(it) }
        val released = mutableListOf<String>()
        listOf("speech", "movement", "timer", "video", "operation").forEach { resource ->
            scope.register {
                assertFalse(scope.isActive)
                released += resource
            }
        }

        scope.cancel()
        scope.cancel()

        assertEquals(listOf("operation", "video", "timer", "movement", "speech"), released)
    }

    @Test
    fun lateRegistrationIsImmediatelyCancelled() {
        val scope = CancellationScope { throw AssertionError(it) }
        var calls = 0
        scope.cancel()
        scope.register { calls++ }
        scope.cancel()
        assertEquals(1, calls)
    }

    @Test
    fun completedWorkCanUnregister() {
        val scope = CancellationScope { throw AssertionError(it) }
        var calls = 0
        val unregister = scope.register { calls++ }
        unregister()
        unregister()
        scope.cancel()
        assertEquals(0, calls)
    }

    @Test
    fun cleanupFailureIsReportedWithoutSkippingOtherResources() {
        val errors = mutableListOf<Exception>()
        val scope = CancellationScope { errors += it }
        var released = false
        val failure = IllegalStateException("Test cleanup failure")
        scope.register { released = true }
        scope.register { throw failure }
        scope.cancel()

        assertEquals(listOf(failure), errors)
        assertEquals(true, released)
    }
}
