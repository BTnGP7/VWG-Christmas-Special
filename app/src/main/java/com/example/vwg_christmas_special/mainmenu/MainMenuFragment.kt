package com.example.vwg_christmas_special.mainmenu

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewConfiguration
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.vwg_christmas_special.R

/** Tablet menu; introductions and presence greetings run only while this destination is resumed. */
class MainMenuFragment : Fragment(R.layout.fragment_main_menu) {

    private val state by lazy {
        ViewModelProvider(requireActivity())[MainMenuViewModel::class.java]
    }
    private val handler = Handler(Looper.getMainLooper())

    // Separate from [handler]: stopMenuWork() clears every callback of that one, even on focus changes.
    private val tapHandler = Handler(Looper.getMainLooper())
    private var musicButtonTaps: DoubleTapClickListener? = null
    private var observer: HumanPresenceObserver? = null
    private var menuSpeechActive = false
    private val host: FeatureHost
        get() = requireActivity() as FeatureHost
    private val speechCheck = Runnable { maybeSpeak() }
    private val focusListener = PepperSession.FocusListener { focused ->
        stopMenuWork()
        if (focused && isResumed) {
            observer = host.pepperSession.observeHumans(
                onPresence = { present ->
                    state.greetings.update(present, SystemClock.elapsedRealtime())
                    maybeSpeak()
                },
                onFailure = {
                    observer?.close()
                    observer = null
                    state.greetings.stopObserving()
                    showStatus(R.string.main_menu_detection_failed)
                },
            )
            maybeSpeak()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        FEATURE_BUTTONS.forEach { (buttonId, feature) ->
            view.findViewById<View>(buttonId).setOnClickListener { host.openFeature(feature) }
        }
        // One tap opens the music; two taps open the hidden music instead, never both.
        val musicTaps = DoubleTapClickListener(
            scheduler = DoubleTapClickListener.TapScheduler(::scheduleTap),
            windowMs = (ViewConfiguration.getDoubleTapTimeout() + ViewConfiguration.getTapTimeout()).toLong(),
            onSingleTap = { host.openFeature(Feature.MUSIC) },
            onDoubleTap = { host.openFeature(Feature.HIDDEN_MUSIC) },
        )
        musicButtonTaps = musicTaps
        view.findViewById<View>(R.id.main_menu_music).setOnClickListener(musicTaps)
    }

    private fun scheduleTap(delayMs: Long, action: () -> Unit): () -> Unit {
        val task = Runnable { action() }
        tapHandler.postDelayed(task, delayMs)
        return { tapHandler.removeCallbacks(task) }
    }

    override fun onResume() {
        super.onResume()
        host.pepperSession.addFocusListener(focusListener)
    }

    override fun onPause() {
        host.pepperSession.removeFocusListener(focusListener)
        musicButtonTaps?.cancelPending()
        stopMenuWork()
        super.onPause()
    }

    override fun onDestroyView() {
        musicButtonTaps?.cancelPending()
        musicButtonTaps = null
        super.onDestroyView()
    }

    /** Retry only pending menu speech; an occupied action lane is never cancelled by a greeting. */
    private fun maybeSpeak() {
        handler.removeCallbacks(speechCheck)
        if (!isResumed || !host.pepperSession.hasFocus || menuSpeechActive) return
        val introduction = !state.introductionStarted
        if (!introduction && !state.greetings.shouldGreet) return
        val text = getString(
            if (introduction) R.string.main_menu_introduction else R.string.main_menu_greeting,
        )
        val accepted = host.pepperSession.sayIfIdle(text) { result ->
            menuSpeechActive = false
            if (result == PepperSession.ActionResult.FAILED) {
                showStatus(R.string.main_menu_speech_failed)
            }
            maybeSpeak()
        }
        if (accepted) {
            menuSpeechActive = true
            if (introduction) state.introductionStarted = true else state.greetings.markGreeted()
        } else {
            handler.postDelayed(speechCheck, 500L)
        }
    }

    /** Stops observation, pending greetings and owned speech before navigating or losing focus. */
    private fun stopMenuWork() {
        handler.removeCallbacksAndMessages(null)
        observer?.close()
        observer = null
        state.greetings.stopObserving()
        if (menuSpeechActive) host.pepperSession.stopAll()
        menuSpeechActive = false
    }

    private fun showStatus(@androidx.annotation.StringRes message: Int) {
        view?.findViewById<TextView>(R.id.main_menu_status)?.apply {
            setText(message)
            visibility = View.VISIBLE
        }
    }

    private companion object {
        val FEATURE_BUTTONS = mapOf(
            R.id.main_menu_stories to Feature.STORIES,
            R.id.main_menu_quiz to Feature.QUIZ,
            R.id.main_menu_jokes to Feature.JOKES,
            R.id.main_menu_moves to Feature.MOVES,
            R.id.main_menu_infofeier to Feature.INFOFEIER,
        )
    }
}
