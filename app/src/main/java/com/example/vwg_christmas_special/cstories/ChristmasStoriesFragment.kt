package com.example.vwg_christmas_special.cstories

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.aldebaran.qi.sdk.builder.SayBuilder
import com.aldebaran.qi.sdk.`object`.conversation.BodyLanguageOption
import com.aldebaran.qi.sdk.`object`.locale.Language
import com.aldebaran.qi.sdk.`object`.locale.Locale
import com.aldebaran.qi.sdk.`object`.locale.Region
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment
import com.example.vwg_christmas_special.mainmenu.FeatureWork
import com.example.vwg_christmas_special.mainmenu.PepperSession
import com.google.android.material.button.MaterialButton
import java.util.concurrent.Executors

/**
 * Asset-backed story selection and sequential narration. Only an explicit tap starts a story;
 * focus loss, backgrounding and recreation never resume narration automatically.
 */
class ChristmasStoriesFragment : FeatureFragment(
    R.layout.fragment_christmas_stories, R.string.main_menu_stories,
) {
    private var stories = emptyList<ChristmasStory>()
    private var failedPaths = emptyList<String>()
    private var busy = false
    private var loading = false
    private var playbackWork: FeatureWork? = null
    private var removePlaybackCleanup: (() -> Unit)? = null
    private val focusListener = PepperSession.FocusListener { focused ->
        if (view != null) {
            updateButtons()
            if (!focused && !busy && !loading) showStatus(R.string.stories_focus_required)
            if (focused && !busy && !loading) showMenuStatus()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.stories_retry).setOnClickListener { loadStories() }
        loadStories()
        pepperSession.addFocusListener(focusListener)
    }

    override fun onDestroyView() {
        pepperSession.removeFocusListener(focusListener)
        super.onDestroyView()
        removePlaybackCleanup = null
        stories = emptyList()
    }

    /** Reads assets on a cancellable worker; late load results cannot reach a destroyed view. */
    private fun loadStories() {
        if (loading || busy) return
        loading = true
        showStatus(R.string.stories_loading)
        requireView().findViewById<View>(R.id.stories_retry).isVisible = false
        val work = featureWork
        val worker = Executors.newSingleThreadExecutor()
        val unregisterCleanup = work.onCancel {
            worker.shutdownNow()
            loading = false
            if (view != null) {
                requireView().findViewById<View>(R.id.stories_retry).isVisible = true
                showStatus(R.string.stories_interrupted)
            }
        }
        val repository = StoryRepository(requireContext().assets)
        val operation = worker.submit {
            val result = repository.load()
            work.postDelayed {
                unregisterCleanup()
                loading = false
                stories = result.stories
                failedPaths = result.failedPaths
                renderChoices()
                showMenuStatus()
            }
        }
        work.track(operation)
        worker.shutdown()
    }

    private fun renderChoices() {
        val container = requireView().findViewById<LinearLayout>(R.id.stories_choices)
        container.removeAllViews()
        stories.forEach { story ->
            val button = (layoutInflater.inflate(
                R.layout.item_christmas_story, container, false,
            ) as MaterialButton).apply {
                text = story.title
                setIconResource(story.icon)
                setOnClickListener { startStory(story) }
            }
            container.addView(button)
        }
        container.isVisible = true
        requireView().findViewById<View>(R.id.stories_retry).isVisible = failedPaths.isNotEmpty()
        updateButtons()
    }

    /** Reserves playback before preparing speech, preventing two fast taps from starting stories. */
    private fun startStory(story: ChristmasStory) {
        if (busy || loading || !isResumed) return
        if (!pepperSession.hasFocus) {
            showStatus(R.string.stories_focus_required)
            return
        }
        busy = true
        val work = FeatureWork()
        playbackWork = work
        removePlaybackCleanup = featureWork.onCancel { work.cancel() }
        work.onCancel {
            pepperSession.stopAll()
            val interrupted = busy
            busy = false
            playbackWork = null
            if (interrupted && view != null) showMenu(R.string.stories_interrupted)
        }
        requireView().findViewById<TextView>(R.id.stories_title).text = story.title
        requireView().findViewById<View>(R.id.stories_choices).isVisible = false
        requireView().findViewById<View>(R.id.stories_retry).isVisible = false
        showStatus(R.string.stories_preparing)
        speakParagraph(story, 0, work)
    }

    /** Advances only after completion; the actual QiSDK started event updates the paragraph. */
    private fun speakParagraph(story: ChristmasStory, index: Int, work: FeatureWork) {
        if (!work.isActive) return
        val accepted = speak(
            story.paragraphs[index], work,
            onStarted = {
                requireView().findViewById<TextView>(R.id.stories_paragraph).apply {
                    text = story.paragraphs[index]
                    isVisible = true
                }
                requireView().findViewById<TextView>(R.id.stories_status).text =
                    getString(R.string.stories_progress, index + 1, story.paragraphs.size)
                requireView().findViewById<ScrollView>(R.id.stories_scroll).scrollTo(0, 0)
            },
            onFinished = { result ->
                if (result != PepperSession.ActionResult.COMPLETED) {
                    finishPlayback(R.string.stories_speech_failed)
                } else if (index + 1 < story.paragraphs.size) {
                    speakParagraph(story, index + 1, work)
                } else {
                    showMenu(R.string.stories_another)
                    // Keep the reservation until the closing question finishes.
                    if (!speak(getString(R.string.stories_another), work, onStarted = {}) {
                            finishPlayback(
                                if (it == PepperSession.ActionResult.COMPLETED) R.string.stories_another
                                else R.string.stories_speech_failed,
                            )
                        }) finishPlayback(R.string.stories_focus_required)
                }
            },
        )
        if (!accepted) finishPlayback(R.string.stories_focus_required)
    }

    /** Uses only verified QiSDK 1.7.5 async APIs through the shared, focus-gated action lane. */
    private fun speak(
        text: String,
        work: FeatureWork,
        onStarted: () -> Unit,
        onFinished: (PepperSession.ActionResult) -> Unit,
    ): Boolean = pepperSession.runAction(
        prepare = { context ->
            SayBuilder.with(context)
                .withText(text)
                .withLocale(Locale(Language.GERMAN, Region.GERMANY))
                .withBodyLanguageOption(BodyLanguageOption.DISABLED)
                .buildAsync()
                .andThenCompose { say ->
                    say.async().addOnStartedListener {
                        work.postDelayed { onStarted() }
                    }.andThenApply { say }
                }
        },
        start = { it.async().run() },
        onFinished = { result -> work.postDelayed { onFinished(result) } },
    )

    private fun finishPlayback(@StringRes message: Int) {
        removePlaybackCleanup?.invoke()
        removePlaybackCleanup = null
        busy = false
        playbackWork?.cancel()
        showMenu(message)
    }

    private fun showMenu(@StringRes message: Int) {
        requireView().findViewById<TextView>(R.id.stories_title).setText(R.string.main_menu_stories)
        requireView().findViewById<TextView>(R.id.stories_paragraph).apply {
            text = ""
            isVisible = false
        }
        requireView().findViewById<View>(R.id.stories_choices).isVisible = true
        requireView().findViewById<View>(R.id.stories_retry).isVisible =
            !busy && failedPaths.isNotEmpty()
        updateButtons()
        showStatus(message)
    }

    private fun updateButtons() {
        val container = requireView().findViewById<LinearLayout>(R.id.stories_choices)
        for (index in 0 until container.childCount) {
            container.getChildAt(index).isEnabled = !busy && !loading && pepperSession.hasFocus
        }
    }

    private fun showMenuStatus() {
        when {
            failedPaths.isNotEmpty() -> requireView().findViewById<TextView>(R.id.stories_status).text =
                getString(R.string.stories_load_failed, failedPaths.joinToString(", "))
            !pepperSession.hasFocus -> showStatus(R.string.stories_focus_required)
            else -> showStatus(R.string.stories_choose)
        }
    }

    private fun showStatus(@StringRes message: Int) {
        requireView().findViewById<TextView>(R.id.stories_status).setText(message)
    }
}
