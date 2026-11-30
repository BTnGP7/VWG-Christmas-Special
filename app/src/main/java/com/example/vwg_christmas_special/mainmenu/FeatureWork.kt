package com.example.vwg_christmas_special.mainmenu

import android.media.MediaPlayer
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.VideoView
import androidx.annotation.AnyThread
import androidx.annotation.MainThread
import java.util.concurrent.Future

/**
 * View-owned work cancelled on exit, focus loss or view destruction. Register every resource before
 * starting it. Worker completions must use [postDelayed] to discard results after cancellation.
 * A cancelled instance is never reactivated, including when Pepper regains focus.
 */
@MainThread
class FeatureWork {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CancellationScope { Log.e("FeatureWork", "Feature cleanup failed", it) }
    private val callbackLock = Any()
    private var acceptingCallbacks = true

    val isActive: Boolean
        get() = scope.isActive

    /** Registers other feature-specific cleanup, such as clearing pending requests or UI state. */
    fun onCancel(cleanup: () -> Unit): () -> Unit {
        checkMainThread()
        return scope.register(cleanup)
    }

    /** Owns a timer. Its callbacks must also check [isActive] if they enqueue additional work. */
    fun track(timer: CountDownTimer) {
        onCancel { timer.cancel() }
    }

    /** Cancels an executor operation; late results must still be delivered through [postDelayed]. */
    fun track(operation: Future<*>) {
        onCancel { operation.cancel(true) }
    }

    /** Stops playback and releases the MediaPlayer owned internally by VideoView. */
    fun track(video: VideoView) {
        onCancel {
            try {
                video.setOnPreparedListener(null)
                video.setOnCompletionListener(null)
                video.setOnErrorListener(null)
            } finally {
                video.stopPlayback()
            }
        }
    }

    /** Releases a directly owned player; release stops playback in any MediaPlayer state. */
    fun track(player: MediaPlayer) {
        onCancel {
            try {
                player.setOnPreparedListener(null)
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
            } finally {
                player.release()
            }
        }
    }

    /** Posts a main-thread callback which cannot run after cancellation. Safe from worker threads. */
    @AnyThread
    fun postDelayed(delayMillis: Long = 0, block: () -> Unit) {
        synchronized(callbackLock) {
            if (acceptingCallbacks) {
                handler.postDelayed({ if (scope.isActive) block() }, delayMillis)
            }
        }
    }

    /** Stops owned work once and removes queued callbacks. */
    fun cancel() {
        checkMainThread()
        synchronized(callbackLock) {
            acceptingCallbacks = false
            handler.removeCallbacksAndMessages(null)
        }
        scope.cancel()
    }

    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) { "Feature work must be owned on the main thread" }
    }
}
