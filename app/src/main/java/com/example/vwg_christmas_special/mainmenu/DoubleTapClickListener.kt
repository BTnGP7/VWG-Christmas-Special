package com.example.vwg_christmas_special.mainmenu

import android.view.View

/**
 * Click listener that reports either a single tap or a double tap, never both for one gesture.
 *
 * The first click is held back for [windowMs]. A second click inside that window cancels the held
 * tap and reports a double tap; without one, the held tap is reported as a single tap. Because a
 * click is only delivered when the finger is lifted, [windowMs] is measured from one lift to the
 * next. Timing is delegated to [scheduler] so the logic stays independent of Android's Handler.
 */
class DoubleTapClickListener(
    private val scheduler: TapScheduler,
    private val windowMs: Long,
    private val onSingleTap: () -> Unit,
    private val onDoubleTap: () -> Unit,
) : View.OnClickListener {

    /** Runs delayed actions. [schedule] returns a function that cancels the action if it has not run yet. */
    fun interface TapScheduler {
        fun schedule(delayMs: Long, action: () -> Unit): () -> Unit
    }

    private var cancelHeldTap: (() -> Unit)? = null

    override fun onClick(v: View?) {
        val cancelHeld = cancelHeldTap
        if (cancelHeld == null) {
            cancelHeldTap = scheduler.schedule(windowMs) {
                cancelHeldTap = null
                onSingleTap()
            }
        } else {
            cancelHeld()
            cancelHeldTap = null
            onDoubleTap()
        }
    }

    /** Drops a held-back single tap, for example when the screen is left before the window ended. */
    fun cancelPending() {
        cancelHeldTap?.invoke()
        cancelHeldTap = null
    }
}
