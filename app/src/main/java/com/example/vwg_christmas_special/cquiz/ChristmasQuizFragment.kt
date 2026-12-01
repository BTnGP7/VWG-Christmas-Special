package com.example.vwg_christmas_special.cquiz

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment
import com.example.vwg_christmas_special.mainmenu.PepperSession

class ChristmasQuizFragment : FeatureFragment(
    R.layout.fragment_christmas_quiz, R.string.main_menu_quiz,
) {
    private lateinit var store: QuizQuestionStore
    private var round: QuizRound? = null
    private var lastDisplayed: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = QuizQuestionStore(requireContext())
        val pool = store.load()
        if (pool.size < QUIZ_SIZE) return

        val byId = pool.associateBy { it.id }
        val restored = savedInstanceState?.getStringArrayList("questions")?.mapNotNull(byId::get)
        if (savedInstanceState != null && restored?.size == QUIZ_SIZE) {
            round = QuizRound(
                restored, savedInstanceState.getInt("position"), savedInstanceState.getInt("score"),
                savedInstanceState.getInt("selection", -1).takeIf { it >= 0 },
            )
            lastDisplayed = savedInstanceState.getString("lastDisplayed")
        } else {
            round = QuizRound(selectQuestions(pool, store.recentIds()))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        round?.let {
            outState.putStringArrayList("questions", ArrayList(it.questions.map(QuizQuestion::id)))
            outState.putInt("position", it.position)
            outState.putInt("score", it.score)
            outState.putInt("selection", it.selectedIndex ?: -1)
            outState.putString("lastDisplayed", lastDisplayed)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<Button>(R.id.feature_main_menu_button).setText(R.string.cquiz_cancel)
        ANSWER_IDS.forEachIndexed { index, id ->
            view.findViewById<Button>(id).setOnClickListener { answer(view, index) }
        }
        view.findViewById<Button>(R.id.cquiz_continue).setOnClickListener { advance(view) }
        render(view, canContinue = round?.selectedIndex != null)
    }

    private fun render(view: View, canContinue: Boolean = false) {
        val game = round
        val question = game?.current
        view.findViewById<TextView>(R.id.cquiz_prompt).text = when {
            game == null -> getString(R.string.cquiz_unavailable)
            question == null -> getString(R.string.cquiz_result, game.score)
            else -> question.question
        }
        view.findViewById<TextView>(R.id.cquiz_progress).apply {
            isVisible = question != null
            if (question != null) text = getString(R.string.cquiz_progress, game.position + 1)
        }
        ANSWER_IDS.forEachIndexed { index, id ->
            view.findViewById<Button>(id).apply {
                isVisible = question != null
                isEnabled = question != null && game.selectedIndex == null
                if (question != null) text = question.answers[index]
            }
        }
        view.findViewById<TextView>(R.id.cquiz_feedback).apply {
            isVisible = question != null && game.selectedIndex != null
            if (isVisible && question != null) {
                text = if (game.selectedIndex == question.correctAnswerIndex) {
                    getString(R.string.cquiz_correct)
                } else {
                    getString(R.string.cquiz_incorrect, question.answers[question.correctAnswerIndex])
                }
            }
        }
        view.findViewById<Button>(R.id.cquiz_continue).isVisible = canContinue
        view.findViewById<ScrollView>(R.id.cquiz_scroll).scrollTo(0, 0)
        if (question != null && question.id != lastDisplayed) {
            store.recordDisplayed(question.id)
            lastDisplayed = question.id
        }
    }

    private fun answer(view: View, index: Int) {
        if (round?.answer(index) != true) return
        render(view)
        val message = view.findViewById<TextView>(R.id.cquiz_feedback).text.toString()
        val work = featureWork
        // Interrupted feedback stays locked; only an explicit tap may resume the round.
        val unregister = work.onCancel { view.findViewById<Button>(R.id.cquiz_continue).isVisible = true }
        speakThen(message, visualDelay = 2_000L) {
            unregister()
            advance(view)
        }
    }

    private fun advance(view: View) {
        val game = round ?: return
        if (!game.advance()) return
        render(view)
        if (game.current == null) {
            val work = featureWork
            speakThen(getString(R.string.cquiz_result, game.score), visualDelay = 0L) {
                work.postDelayed(5_000L) { featureHost.returnToMainMenu() }
            }
        }
    }

    private fun speakThen(message: String, visualDelay: Long, next: () -> Unit) {
        val work = featureWork
        val session = pepperSession
        val unregister = work.onCancel { session.stopAll() }
        val started = session.say(message) { result ->
            unregister()
            work.postDelayed(if (result == PepperSession.ActionResult.COMPLETED) 0L else visualDelay, next)
        }
        if (!started) {
            unregister()
            work.postDelayed(visualDelay, next)
        }
    }

    private companion object {
        val ANSWER_IDS = listOf(R.id.cquiz_a, R.id.cquiz_b, R.id.cquiz_c, R.id.cquiz_d)
    }
}
