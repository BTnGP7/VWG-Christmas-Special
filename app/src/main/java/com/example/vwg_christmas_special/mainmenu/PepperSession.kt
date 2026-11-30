package com.example.vwg_christmas_special.mainmenu

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import com.aldebaran.qi.Future
import com.aldebaran.qi.sdk.QiContext
import com.aldebaran.qi.sdk.RobotLifecycleCallbacks
import com.aldebaran.qi.sdk.builder.SayBuilder
import com.aldebaran.qi.sdk.`object`.locale.Language
import com.aldebaran.qi.sdk.`object`.locale.Locale
import com.aldebaran.qi.sdk.`object`.locale.Region
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Owns Pepper's robot focus and runs every robot action of the app.
 *
 * Actions run one at a time on a single worker thread, because QiSDK's blocking calls must not
 * run on the main thread. Starting a new action, [stopAll], focus loss and [release] cancel the
 * running action and discard queued ones, so robot actions never overlap. New actions are refused
 * while Pepper has no robot focus.
 *
 * All callbacks given to this class are delivered on the main thread and are dropped if the
 * action was cancelled in the meantime.
 */
class PepperSession : RobotLifecycleCallbacks {

    /** Receives robot focus changes on the main thread. */
    fun interface FocusListener {
        fun onRobotFocusChanged(hasFocus: Boolean)
    }

    /** Outcome of a robot action that was not cancelled. */
    enum class ActionResult { COMPLETED, FAILED }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val focusListeners = mutableListOf<FocusListener>()
    private val lock = Any()

    // The following fields are guarded by [lock].
    private var qiContext: QiContext? = null
    private var runningAction: Future<*>? = null
    // Incremented on every cancellation; work and callbacks tagged with an older value are discarded.
    private var generation = 0L
    private var released = false
    private var foreground = false
    private var actionPending = false

    val hasFocus: Boolean
        get() = synchronized(lock) { canActLocked() }

    override fun onRobotFocusGained(qiContext: QiContext) {
        synchronized(lock) {
            if (released) return
            cancelLocked()
            this.qiContext = qiContext
            dispatchFocusChanged(canActLocked())
        }
        Log.i(TAG, "Robot focus gained")
    }

    override fun onRobotFocusLost() {
        synchronized(lock) {
            qiContext = null
            cancelLocked()
            dispatchFocusChanged(false)
        }
        Log.i(TAG, "Robot focus lost")
    }

    override fun onRobotFocusRefused(reason: String?) {
        synchronized(lock) {
            qiContext = null
            cancelLocked()
            dispatchFocusChanged(false)
        }
        Log.w(TAG, "Robot focus refused: $reason")
    }

    /** Backgrounding immediately closes the action gate, without waiting for a QiSDK callback. */
    @MainThread
    fun setForeground(isForeground: Boolean) {
        synchronized(lock) {
            foreground = isForeground
            if (!foreground) {
                qiContext = null
                cancelLocked()
            }
            dispatchFocusChanged(canActLocked())
        }
    }

    /**
     * Cancels any running robot action and lets Pepper say [text] in German.
     *
     * @param onFinished called on the main thread when the speech ends; not called if it is cancelled.
     * @return `false` without doing anything if Pepper has no robot focus.
     */
    fun say(text: String, onFinished: (ActionResult) -> Unit = {}): Boolean {
        return runAction(
            prepare = { context ->
                SayBuilder.with(context).withText(text).withLocale(GERMAN).buildAsync()
            },
            start = { say -> say.async().run() },
            onFinished = onFinished,
        )
    }

    /** Admits menu speech atomically only when idle; never interrupts another robot action. */
    fun sayIfIdle(text: String, onFinished: (ActionResult) -> Unit = {}): Boolean =
        synchronized(lock) {
            if (actionPending || !canActLocked()) return false
            say(text, onFinished)
        }

    /** Observes presence without using the action lane. The caller must close it on menu exit. */
    @MainThread
    fun observeHumans(
        onPresence: (Boolean) -> Unit,
        onFailure: () -> Unit,
    ): HumanPresenceObserver? {
        val context = synchronized(lock) {
            if (canActLocked()) qiContext else null
        } ?: return null
        return HumanPresenceObserver(context, onPresence, onFailure)
    }

    /**
     * Shared lane for speech, animation and movement. Both factories must return QiSDK async futures
     * without blocking. Preparation and execution are tracked separately and cancelled by [stopAll].
     * The final focus/generation check and action start are atomic with respect to cancellation.
     * No actions are restarted on focus regain.
     */
    fun <T> runAction(
        prepare: (QiContext) -> Future<T>,
        start: (T) -> Future<Void>,
        onFinished: (ActionResult) -> Unit = {},
    ): Boolean {
        synchronized(lock) {
            if (!canActLocked()) {
                Log.w(TAG, "Robot action rejected: no foreground robot focus")
                return false
            }
            cancelLocked()
            val actionGeneration = generation
            actionPending = true
            worker.execute { runPreparedAction(actionGeneration, prepare, start, onFinished) }
        }
        return true
    }

    /** Cancels the running robot action, discards queued actions and drops their pending callbacks. */
    fun stopAll() {
        synchronized(lock) { cancelLocked() }
    }

    /**
     * Registers [listener] and immediately reports the current focus state to it.
     * Remove it with [removeFocusListener] before its owner is destroyed.
     */
    @MainThread
    fun addFocusListener(listener: FocusListener) {
        focusListeners += listener
        listener.onRobotFocusChanged(hasFocus)
    }

    /** Removes a view-owned listener before its owner is destroyed. */
    @MainThread
    fun removeFocusListener(listener: FocusListener) {
        focusListeners -= listener
    }

    /** Cancels all robot work and stops the worker thread. Call once when the host Activity is destroyed. */
    @MainThread
    fun release() {
        synchronized(lock) {
            released = true
            qiContext = null
            cancelLocked()
            worker.shutdown()
        }
        mainHandler.removeCallbacksAndMessages(null)
        focusListeners.clear()
    }

    /** Waits only on the worker; stale queued actions cannot even start their preparation. */
    private fun <T> runPreparedAction(
        actionGeneration: Long,
        prepare: (QiContext) -> Future<T>,
        start: (T) -> Future<Void>,
        onFinished: (ActionResult) -> Unit,
    ) {
        var future: Future<*>? = null
        val result = try {
            val preparation = synchronized(lock) {
                if (!canActLocked() || actionGeneration != generation) return
                prepare(checkNotNull(qiContext)).also {
                    future = it
                    runningAction = it
                }
            }
            val prepared = preparation.get()
            val execution = synchronized(lock) {
                if (!canActLocked() || actionGeneration != generation) return
                start(prepared).also {
                    future = it
                    runningAction = it
                }
            }
            execution.get()
            ActionResult.COMPLETED
        } catch (e: CancellationException) {
            return
        } catch (e: Exception) {
            Log.e(TAG, "Robot action failed", e)
            ActionResult.FAILED
        } finally {
            synchronized(lock) {
                if (runningAction === future) runningAction = null
                if (actionGeneration == generation) actionPending = false
            }
        }
        postIfCurrent(actionGeneration) { onFinished(result) }
    }

    private fun canActLocked(): Boolean = !released && foreground && qiContext != null

    private fun cancelLocked() {
        generation++
        actionPending = false
        try {
            runningAction?.requestCancellation()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Robot cancellation request failed", error)
        } finally {
            runningAction = null
        }
    }

    private fun postIfCurrent(actionGeneration: Long, block: () -> Unit) {
        mainHandler.post {
            val isCurrent = synchronized(lock) { !released && actionGeneration == generation }
            if (isCurrent) block()
        }
    }

    // Capture each transition instead of sampling later; rapid loss/regain must not hide a loss.
    private fun dispatchFocusChanged(focused: Boolean) {
        mainHandler.post {
            val closed = synchronized(lock) { released }
            if (!closed) focusListeners.toList().forEach { it.onRobotFocusChanged(focused) }
        }
    }

    private companion object {
        const val TAG = "PepperSession"
        val GERMAN = Locale(Language.GERMAN, Region.GERMANY)
    }
}
