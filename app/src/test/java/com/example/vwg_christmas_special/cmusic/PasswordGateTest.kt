package com.example.vwg_christmas_special.cmusic

import org.junit.Assert.assertEquals
import org.junit.Test

class PasswordGateTest {
    // A test-only password; the real one is never written to the sources, only its digest.
    private val password = "Test-Pässwörd-4-ever!"

    private fun gate(failedAttempts: Int = 0) =
        PasswordGate(PasswordGate.sha256(password), failedAttempts = failedAttempts)

    @Test
    fun correctPasswordIsAcceptedWithoutCountingAsAFailure() {
        val gate = gate()
        assertEquals(PasswordResult.ACCEPTED, gate.check(password))
        assertEquals(0, gate.failedAttempts)
    }

    @Test
    fun thirdWrongAttemptLocksTheGateAndLaterCorrectPasswordsAreRefused() {
        val gate = gate()
        assertEquals(PasswordResult.REJECTED, gate.check("falsch 1"))
        assertEquals(PasswordResult.REJECTED, gate.check("falsch 2"))
        assertEquals(PasswordResult.LOCKED_OUT, gate.check("falsch 3"))
        assertEquals(PasswordResult.LOCKED_OUT, gate.check(password))
        assertEquals(3, gate.failedAttempts)
    }

    @Test
    fun correctPasswordOnTheThirdAttemptIsStillAccepted() {
        val gate = gate()
        assertEquals(PasswordResult.REJECTED, gate.check("falsch 1"))
        assertEquals(PasswordResult.REJECTED, gate.check("falsch 2"))
        assertEquals(PasswordResult.ACCEPTED, gate.check(password))
    }

    @Test
    fun comparisonIsExactIncludingCaseWhitespaceAndSpecialCharacters() {
        listOf(
            password.lowercase(),
            password.uppercase(),
            "$password ",
            " $password",
            password.dropLast(1),
            password.replace("-", "_"),
            password.replace("ä", "a"),
        ).forEach { wrong ->
            assertEquals(wrong, PasswordResult.REJECTED, gate().check(wrong))
        }
    }

    @Test
    fun anEmptySubmissionIsAnAttemptToo() {
        val gate = gate()
        assertEquals(PasswordResult.REJECTED, gate.check(""))
        assertEquals(1, gate.failedAttempts)
    }

    @Test
    fun anyCharSequenceIsComparedByItsText() {
        assertEquals(PasswordResult.ACCEPTED, gate().check(StringBuilder(password)))
    }

    @Test
    fun restoredAttemptsAreKeptAndCappedToTheAllowedRange() {
        assertEquals(PasswordResult.LOCKED_OUT, gate(failedAttempts = 2).check("falsch"))
        assertEquals(PasswordResult.ACCEPTED, gate(failedAttempts = 2).check(password))
        assertEquals(3, gate(failedAttempts = 99).failedAttempts)
        assertEquals(PasswordResult.LOCKED_OUT, gate(failedAttempts = 99).check(password))
        assertEquals(0, gate(failedAttempts = -4).failedAttempts)
    }

    @Test
    fun aNewGateHasAllThreeAttemptsAgain() {
        val locked = gate()
        repeat(3) { locked.check("falsch") }
        assertEquals(PasswordResult.LOCKED_OUT, locked.check(password))
        assertEquals(PasswordResult.ACCEPTED, gate().check(password))
        assertEquals(3, PasswordGate.MAX_ATTEMPTS)
    }

    @Test
    fun defaultDigestIsWellFormedAndRejectsOrdinaryGuesses() {
        val gate = PasswordGate()
        assertEquals(PasswordResult.REJECTED, gate.check("password"))
        assertEquals(PasswordResult.REJECTED, gate.check(""))
        assertEquals(PasswordResult.LOCKED_OUT, gate.check("1234"))
    }
}
