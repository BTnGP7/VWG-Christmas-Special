package com.example.vwg_christmas_special.cmusic

import android.os.Bundle
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment

/**
 * Base of the music screens. Starts at most one [TrackPlayer] session per screen, shows playback
 * errors and returns to the main menu two seconds after the audio has ended.
 *
 * A session is never resumed. When it is interrupted by focus loss, backgrounding or recreation, the
 * screen leaves for the main menu instead of restarting the song or staying silent.
 */
abstract class MusicPlaybackFragment(
    @LayoutRes contentLayoutId: Int,
    @StringRes title: Int,
) : FeatureFragment(contentLayoutId, title) {

    /** True once a session has started, also across recreation, so that a song never restarts. */
    protected var playbackStarted = false
        private set

    private var sessionActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playbackStarted = savedInstanceState?.getBoolean(KEY_PLAYBACK_STARTED) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PLAYBACK_STARTED, playbackStarted)
    }

    override fun onStart() {
        super.onStart()
        if (playbackStarted && !sessionActive) leaveAfterInterruption()
    }

    /**
     * Plays [track] unless a session was already started on this screen. A [clipLengthMs] limits the
     * song to a clip at a random position; without it the whole song plays from its start.
     */
    protected fun beginPlayback(track: MusicTrack, clipLengthMs: Int? = null) {
        if (playbackStarted) return
        playbackStarted = true
        sessionActive = true
        val work = featureWork
        // Registered before the player, so a cancellation silences the audio before this runs.
        work.onCancel {
            sessionActive = false
            leaveAfterInterruption()
        }
        TrackPlayer(requireContext().assets, work).play(track, clipLengthMs) { end ->
            val failed = end == PlaybackEnd.FAILED
            if (failed) showPlaybackError()
            work.postDelayed(if (failed) ERROR_DISPLAY_MS else RETURN_DELAY_MS) {
                featureHost.returnToMainMenu()
            }
        }
    }

    /**
     * Cancelled work cannot post delayed callbacks, and navigating inside a fragment or Activity
     * callback is unsafe, so the way back is posted to the view. If the screen is already closing,
     * [isAdded] is false or the host ignores the request, which makes this harmless.
     */
    private fun leaveAfterInterruption() {
        view?.post { if (isAdded) featureHost.returnToMainMenu() }
    }

    private fun showPlaybackError() {
        view?.findViewById<TextView>(R.id.cmusic_status)?.apply {
            setText(R.string.cmusic_playback_failed)
            isVisible = true
        }
    }

    private companion object {
        const val KEY_PLAYBACK_STARTED = "playbackStarted"
        const val RETURN_DELAY_MS = 2_000L
        const val ERROR_DISPLAY_MS = 4_000L
    }
}
