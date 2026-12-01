package com.example.vwg_christmas_special.cquiz

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuizQuestionStoreTest {
    @Test
    fun invalidRowsDoNotPreventLaterValidRowsFromLoading() {
        fun row(id: String, correct: String = "0", answers: String = """["a","b","c","d"]""") =
            """{"id":"$id","question":"?","answers":$answers,"correctAnswerIndex":$correct}"""
        val rows = listOf(
            "null", row(" "), row("first", "-1"), row("first", "3"), row("first"),
            row("outside", "4"), row("fraction", "0.5"), row("string", "\"0\""),
            row("short", answers = """["a","b","c"]"""),
            row("long", answers = """["a","b","c","d","e"]"""),
            row("bad-choice", answers = """["a","b","c",null]"""), row("last"),
        )
        val parsed = QuizQuestionStore.parsePool("""{"question":[${rows.joinToString(",")}]}""")
        assertEquals(listOf("first", "last"), parsed.map { it.id })
        assertEquals(listOf(3, 0), parsed.map { it.correctAnswerIndex })
    }

    @Test
    fun reopenedStoreRemembersLastFiveDisplaysInOrder() {
        // Use the test APK's preferences, not the player's quiz history.
        val context = InstrumentationRegistry.getInstrumentation().context
        val store = QuizQuestionStore(context)
        val shown = listOf("1", "2", "3", "4", "5", "2", "6")
        shown.forEach(store::recordDisplayed)
        assertEquals(shown.takeLast(5), QuizQuestionStore(context).recentIds())
    }
}
