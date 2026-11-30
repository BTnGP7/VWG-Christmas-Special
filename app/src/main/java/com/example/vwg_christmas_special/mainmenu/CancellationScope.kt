package com.example.vwg_christmas_special.mainmenu

/**
 * One-shot cleanup registry, confined to its owning thread. Late registrations are cleaned up
 * immediately; one failed cleanup cannot prevent the remaining resources from being released.
 */
class CancellationScope(private val onFailure: (Exception) -> Unit) {
    private val cleanups = linkedSetOf<() -> Unit>()

    var isActive: Boolean = true
        private set

    /** Registers cleanup and returns an unregister function for work that finishes normally. */
    fun register(cleanup: () -> Unit): () -> Unit {
        if (isActive) cleanups += cleanup else runCleanup(cleanup)
        return { cleanups -= cleanup }
    }

    /** Invalidates callbacks before cleaning up resources. Repeated calls have no effect. */
    fun cancel() {
        if (!isActive) return
        isActive = false
        val pending = cleanups.toList().asReversed()
        cleanups.clear()
        pending.forEach(::runCleanup)
    }

    private fun runCleanup(cleanup: () -> Unit) {
        try {
            cleanup()
        } catch (error: Exception) {
            onFailure(error)
        }
    }
}
