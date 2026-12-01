package com.example.vwg_christmas_special.cmusic

import java.security.MessageDigest

/** Outcome of one password submission. */
internal enum class PasswordResult {
    ACCEPTED,

    /** Wrong password, but at least one more attempt is left. */
    REJECTED,

    /** All attempts are used up; the gate never accepts anything again. */
    LOCKED_OUT,
}

/**
 * Attempt-limited password check for the hidden music, independent of any UI.
 *
 * Only a SHA-256 digest of the password is stored, so the password is not readable in the source or
 * the APK. This is a local access gate, not a security boundary: anyone who can inspect the APK can
 * still bypass or guess it. A new instance starts with all attempts available, which is how the
 * attempts reset when the hidden feature is reopened. The password is never logged.
 *
 * To change the password, replace the digest constant with the lowercase hex SHA-256 of the new
 * password's UTF-8 bytes, e.g. computed with `Get-FileHash` on a temporary file or any SHA-256 tool.
 */
internal class PasswordGate(
    private val expectedDigest: ByteArray = DEFAULT_DIGEST,
    val maxAttempts: Int = MAX_ATTEMPTS,
    failedAttempts: Int = 0,
) {
    /** Number of wrong submissions so far, capped at [maxAttempts]. */
    var failedAttempts: Int = failedAttempts.coerceIn(0, maxAttempts)
        private set

    /**
     * Compares [input] exactly, including case and special characters. Every submission counts as an
     * attempt, even an empty one. The submission that uses up the last attempt already returns
     * [PasswordResult.LOCKED_OUT].
     */
    fun check(input: CharSequence): PasswordResult {
        if (failedAttempts >= maxAttempts) return PasswordResult.LOCKED_OUT
        if (MessageDigest.isEqual(sha256(input), expectedDigest)) return PasswordResult.ACCEPTED
        failedAttempts++
        return if (failedAttempts >= maxAttempts) PasswordResult.LOCKED_OUT else PasswordResult.REJECTED
    }

    companion object {
        const val MAX_ATTEMPTS = 3

        private const val DEFAULT_DIGEST_HEX =
            "eebfa3819ae24e10c727e543ab7684776d11bf74ce819e9fc4e5237f108273d1"

        private val DEFAULT_DIGEST: ByteArray =
            DEFAULT_DIGEST_HEX.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        /** SHA-256 of the UTF-8 encoding of [text]. */
        fun sha256(text: CharSequence): ByteArray =
            MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray(Charsets.UTF_8))
    }
}
