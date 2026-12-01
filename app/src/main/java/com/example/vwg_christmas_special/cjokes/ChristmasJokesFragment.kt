package com.example.vwg_christmas_special.cjokes

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.aldebaran.qi.sdk.builder.SayBuilder
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment
import com.example.vwg_christmas_special.mainmenu.PepperSession

class ChristmasJokesFragment : FeatureFragment(
    R.layout.fragment_christmas_jokes, R.string.main_menu_jokes,
) {
    private var displayedText: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        displayedText = savedInstanceState?.getString(DISPLAYED_TEXT) ?: displayedText
        displayedText?.let { showJoke(view, it) }
        view.findViewById<View>(R.id.cjokes_german).setOnClickListener { play(view, JokeLanguage.GERMAN) }
        view.findViewById<View>(R.id.cjokes_english).setOnClickListener { play(view, JokeLanguage.ENGLISH) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(DISPLAYED_TEXT, displayedText)
    }

    private fun play(view: View, language: JokeLanguage) {
        if (displayedText != null) return
        val status = view.findViewById<TextView>(R.id.cjokes_status)
        val joke = JokeStore(requireContext()).draw(language)
        if (joke == null) {
            status.setText(R.string.cjokes_no_jokes)
            status.isVisible = true
            return
        }
        displayedText = joke.text
        showJoke(view, joke.text)

        val work = featureWork
        val session = pepperSession
        val unregister = work.onCancel(session::stopAll)
        fun speechUnavailable() {
            status.setText(R.string.cjokes_no_speech)
            status.isVisible = true
        }
        val started = session.runAction(
            prepare = { context ->
                SayBuilder.with(context).withText(joke.text).withLocale(joke.language.speechLocale).buildAsync()
            },
            start = { say -> say.async().run() },
            onFinished = { result ->
                unregister()
                if (work.isActive) {
                    if (result == PepperSession.ActionResult.COMPLETED) {
                        work.postDelayed(3_000L) { featureHost.returnToMainMenu() }
                    } else {
                        speechUnavailable()
                    }
                }
            },
        )
        if (!started) {
            unregister()
            speechUnavailable()
        }
    }

    private fun showJoke(view: View, text: String) {
        view.findViewById<View>(R.id.cjokes_languages).isVisible = false
        view.findViewById<View>(R.id.cjokes_status).isVisible = false
        view.findViewById<TextView>(R.id.cjokes_text).apply {
            this.text = text
            isVisible = true
        }
    }

    private companion object {
        const val DISPLAYED_TEXT = "displayed_joke"
    }
}
