package com.example.vwg_christmas_special.moves

import android.content.res.Resources
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.VideoView
import androidx.annotation.StringRes
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment
import com.example.vwg_christmas_special.mainmenu.PepperSession
import java.io.IOException

/**
 * Plays the next move of the rotation as a fullscreen, letterboxed video, together with Pepper's
 * movement. The feature ends when both have finished.
 */
class MoveFragment : FeatureFragment(
    R.layout.fragment_move, R.string.main_menu_moves,
) {
    // Replace with a PepperSession-backed controller once tested animations exist (see README).
    private val movement: MovementController = DisabledMovementController

    private var move: Move? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.move_replay).setOnClickListener {
            move?.let { play(view, it) }
        }
        if (savedInstanceState == null) {
            val selected = MoveRotation(requireContext()).takeNext()
            move = selected
            play(view, selected)
        } else {
            // Recreation never restarts playback or advances the rotation.
            move = Move.entries.getOrNull(savedInstanceState.getInt(MOVE_ORDINAL, -1))
            showStopped(view, R.string.move_interrupted)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(MOVE_ORDINAL, move?.ordinal ?: -1)
    }

    private fun play(view: View, move: Move) {
        if (!videoExists(move)) {
            Log.e(TAG, "Video resource of $move is missing")
            showStopped(view, R.string.move_video_failed)
            return
        }
        val work = featureWork
        val video = view.findViewById<VideoView>(R.id.move_video)
        var started = false
        var videoDone = false
        var movementDone = false
        // Set once a final screen is decided, so the cancellation that follows keeps it.
        var ended = false

        fun returnWhenBothDone() {
            if (ended || !work.isActive || !videoDone || !movementDone) return
            ended = true
            featureHost.returnToMainMenu()
        }

        view.findViewById<View>(R.id.move_status).isVisible = false
        view.findViewById<View>(R.id.move_replay).isVisible = false
        setFullscreen(view, true)
        work.onCancel {
            setFullscreen(view, false)
            movement.cancel()
            if (!ended) showStopped(view, R.string.move_interrupted)
        }
        work.track(video)
        // Runs before track's stopPlayback, which would be a no-op afterwards.
        work.onCancel { releaseVideo(video) }

        video.setOnPreparedListener {
            if (started || !work.isActive) return@setOnPreparedListener
            started = true
            val movementStarted = movement.start(move) { result ->
                if (result == PepperSession.ActionResult.FAILED) Log.w(TAG, "Movement of $move failed")
                movementDone = true
                returnWhenBothDone()
            }
            if (!movementStarted) {
                Log.i(TAG, "No movement available for $move; playing the video only")
                movementDone = true
            }
            video.start()
        }
        video.setOnCompletionListener {
            if (!work.isActive) return@setOnCompletionListener
            releaseVideo(video)
            videoDone = true
            returnWhenBothDone()
        }
        video.setOnErrorListener { _, what, extra ->
            Log.e(TAG, "Video of $move failed: what=$what, extra=$extra")
            if (work.isActive && !ended) {
                ended = true
                cancelFeatureWork()
                showStopped(view, R.string.move_video_failed)
            }
            true
        }
        video.isVisible = true
        video.setVideoURI("android.resource://${requireContext().packageName}/${move.videoRes}".toUri())
    }

    /**
     * suspend() releases the player in any state, even while preparing or after an error. VideoView
     * keeps its URI and would reopen a new, never-released player when its surface is recreated;
     * hiding it destroys the surface and prevents that until the next [play].
     */
    private fun releaseVideo(video: VideoView) {
        video.suspend()
        video.isVisible = false
    }

    private fun videoExists(move: Move): Boolean = try {
        resources.openRawResourceFd(move.videoRes).close()
        true
    } catch (e: Resources.NotFoundException) {
        false
    } catch (e: IOException) {
        false
    }

    private fun showStopped(view: View, @StringRes message: Int) {
        view.findViewById<TextView>(R.id.move_status).apply {
            setText(message)
            isVisible = true
        }
        view.findViewById<View>(R.id.move_replay).isVisible = move != null
    }

    private fun setFullscreen(view: View, enabled: Boolean) {
        view.keepScreenOn = enabled
        val window = activity?.window ?: return
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private companion object {
        const val TAG = "MoveFragment"
        const val MOVE_ORDINAL = "move_ordinal"
    }
}
