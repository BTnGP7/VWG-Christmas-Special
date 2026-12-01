package com.example.vwg_christmas_special.cquiz

import kotlin.random.Random

data class QuizQuestion(
    val id: String,
    val question: String,
    val answers: List<String>,
    val correctAnswerIndex: Int,
)

internal const val QUIZ_SIZE = 5
internal const val RECENT_LIMIT = 5

internal fun selectQuestions(
    valid: List<QuizQuestion>,
    recent: List<String>,
    random: Random = Random.Default,
): List<QuizQuestion> {
    val (fresh, cooling) = valid.partition { it.id !in recent }
    return (fresh.shuffled(random) + cooling.shuffled(random)).take(QUIZ_SIZE)
}

internal class QuizRound(
    val questions: List<QuizQuestion>,
    position: Int = 0,
    score: Int = 0,
    selectedIndex: Int? = null,
) {
    var position = position
        private set
    var score = score
        private set
    var selectedIndex = selectedIndex
        private set

    val current: QuizQuestion? get() = questions.getOrNull(position)

    fun answer(index: Int): Boolean {
        val question = current ?: return false
        if (selectedIndex != null || index !in question.answers.indices) return false
        selectedIndex = index
        if (index == question.correctAnswerIndex) score++
        return true
    }

    fun advance(): Boolean {
        if (selectedIndex == null) return false
        selectedIndex = null
        position++
        return true
    }
}
