package com.example.vwg_christmas_special.mainmenu

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import com.aldebaran.qi.sdk.QiContext
import com.aldebaran.qi.sdk.`object`.humanawareness.HumanAwareness
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * QiSDK 1.7.5 presence subscription with its own off-main-thread setup and teardown.
 * Only presence booleans reach the UI; human objects are never retained. Closing drops late events
 * immediately and removes exactly this listener, even if registration is still in progress.
 */
class HumanPresenceObserver internal constructor(
    context: QiContext,
    private val onPresence: (Boolean) -> Unit,
    private val onFailure: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val closed = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor()
    private val eventLock = Any()
    private var receivedEvent = false
    private var awareness: HumanAwareness? = null
    private val listener = HumanAwareness.OnHumansAroundChangedListener { humans ->
        synchronized(eventLock) {
            receivedEvent = true
            publish(humans.isNotEmpty())
        }
    }

    init {
        worker.execute {
            try {
                if (!closed.get()) {
                    val service = context.humanAwareness
                    awareness = service
                    if (!closed.get()) {
                        service.async().addOnHumansAroundChangedListener(listener).get()
                        if (!closed.get()) {
                            val initialHumans = service.async().humansAround.get()
                            synchronized(eventLock) {
                                // An event received during setup is newer than the initial snapshot.
                                if (!receivedEvent) publish(initialHumans.isNotEmpty())
                            }
                        }
                    }
                }
            } catch (error: Exception) {
                Log.e(TAG, "Cannot observe humans", error)
                handler.post { if (!closed.get()) onFailure() }
            }
        }
    }

    /** Idempotently detaches the listener without blocking the Android main thread. */
    @MainThread
    fun close() {
        if (!closed.compareAndSet(false, true)) return
        handler.removeCallbacksAndMessages(null)
        worker.execute {
            try {
                awareness?.async()?.removeOnHumansAroundChangedListener(listener)?.get()
            } catch (error: Exception) {
                Log.e(TAG, "Cannot remove human-awareness listener", error)
            } finally {
                awareness = null
            }
        }
        worker.shutdown()
    }

    private fun publish(present: Boolean) {
        handler.post { if (!closed.get()) onPresence(present) }
    }

    private companion object {
        const val TAG = "HumanPresenceObserver"
    }
}
