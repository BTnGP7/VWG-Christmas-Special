package com.example.vwg_christmas_special.cmusic

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.annotation.MainThread
import com.example.vwg_christmas_special.mainmenu.FeatureWork
import java.io.IOException
import kotlin.random.Random

/** How a [TrackPlayer] playback ended. */
internal enum class PlaybackEnd {
    /** The song played to its end. */
    COMPLETED,

    /** A clip reached its time limit and was stopped. */
    TIME_LIMIT,

    /** The song could not be loaded or the player reported an error. */
    FAILED,
}

/**
 * Plays one bundled song with a single [MediaPlayer] and reports how it ended.
 *
 * The player is registered with [work] before it is configured, so cancelling the feature releases
 * it in whatever state it is in. It is also released as soon as playback ends, so nothing keeps
 * playing while the screen waits to close. An instance plays once; later [play] calls are ignored.
 */
@MainThread
internal class TrackPlayer(
    private val assets: AssetManager,
    private val work: FeatureWork,
    private val random: Random = Random.Default,
) {
    private var player: MediaPlayer? = null
    private var used = false
    private var ended = false

    /**
     * Starts [track]. With a [clipLengthMs] the song starts at a random position that leaves room for
     * the whole clip and is stopped after that time; without one it plays from the start to its end.
     * [onEnd] runs on the main thread at most once and never after the work was cancelled.
     */
    fun play(track: MusicTrack, clipLengthMs: Int?, onEnd: (PlaybackEnd) -> Unit) {
        if (used) return
        used = true
        val mediaPlayer = MediaPlayer()
        player = mediaPlayer
        work.track(mediaPlayer)
        try {
            mediaPlayer.setAudioAttributes(MUSIC_ATTRIBUTES)
            assets.openFd(track.assetPath).use {
                mediaPlayer.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mediaPlayer.isLooping = false
            mediaPlayer.setOnPreparedListener { onPrepared(it, track, clipLengthMs, onEnd) }
            mediaPlayer.setOnCompletionListener { finish(PlaybackEnd.COMPLETED, onEnd) }
            mediaPlayer.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "Playback of ${track.assetPath} failed: what=$what extra=$extra")
                finish(PlaybackEnd.FAILED, onEnd)
                true
            }
            mediaPlayer.prepareAsync()
        } catch (e: IOException) {
            fail(track, e, onEnd)
        } catch (e: IllegalStateException) {
            fail(track, e, onEnd)
        } catch (e: IllegalArgumentException) {
            fail(track, e, onEnd)
        }
    }

    private fun onPrepared(
        mediaPlayer: MediaPlayer,
        track: MusicTrack,
        clipLengthMs: Int?,
        onEnd: (PlaybackEnd) -> Unit,
    ) {
        if (ended) return
        try {
            if (clipLengthMs == null) {
                mediaPlayer.start()
                return
            }
            val durationMs = mediaPlayer.duration
            val startMs = randomClipStartMs(durationMs, clipLengthMs, random)
            Log.i(TAG, "Clip of ${track.assetPath} starts at $startMs ms of $durationMs ms")
            if (startMs > 0) mediaPlayer.seekTo(startMs)
            mediaPlayer.start()
            work.postDelayed(clipLengthMs.toLong()) { finish(PlaybackEnd.TIME_LIMIT, onEnd) }
        } catch (e: IllegalStateException) {
            fail(track, e, onEnd)
        }
    }

    private fun fail(track: MusicTrack, error: Exception, onEnd: (PlaybackEnd) -> Unit) {
        Log.e(TAG, "Cannot play ${track.assetPath}", error)
        finish(PlaybackEnd.FAILED, onEnd)
    }

    /** Releases the player first, so the audio is already silent when [onEnd] starts the countdown. */
    private fun finish(end: PlaybackEnd, onEnd: (PlaybackEnd) -> Unit) {
        if (ended || !work.isActive) return
        ended = true
        player?.release()
        player = null
        onEnd(end)
    }

    private companion object {
        const val TAG = "TrackPlayer"

        val MUSIC_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }
}
