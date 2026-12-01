package com.example.vwg_christmas_special.moves

import com.example.vwg_christmas_special.mainmenu.PepperSession.ActionResult

/**
 * Pepper's body movement that accompanies a move video.
 *
 * Implementations must run every robot action through `PepperSession.runAction`, so that it is
 * serialized and cancelled together with all other robot work, and must only play animations
 * that were created and tested on Pepper for the given [Move].
 */
internal interface MovementController {

    /**
     * Starts the movement of [move]; called when its video is prepared, right before playback begins.
     *
     * @return `false` without moving Pepper if no movement can run (no animation, no robot focus);
     * the video then plays alone. Otherwise [onFinished] is called once with the result reported by
     * `PepperSession.runAction`, asynchronously on the main thread, unless [cancel] is called first.
     */
    fun start(move: Move, onFinished: (ActionResult) -> Unit): Boolean

    /** Stops a running movement and drops its callback. Safe to call repeatedly and when idle. */
    fun cancel()
}

/** Stand-in until the animation assets listed in the README exist; never touches Pepper. */
internal object DisabledMovementController : MovementController {
    override fun start(move: Move, onFinished: (ActionResult) -> Unit): Boolean = false

    override fun cancel() = Unit
}
