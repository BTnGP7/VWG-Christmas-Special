package com.example.vwg_christmas_special.cquiz

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

internal class QuizQuestionStore(context: Context) {
    private val assets = context.assets
    private val prefs = context.getSharedPreferences("christmas_quiz", Context.MODE_PRIVATE)

    fun load(): List<QuizQuestion> = try {
        val json = assets.open(ASSET).bufferedReader().use { it.readText() }
        parsePool(json)
    } catch (e: IOException) {
        Log.e(TAG, "Cannot read $ASSET", e)
        emptyList()
    } catch (e: JSONException) {
        Log.e(TAG, "Invalid quiz pool in $ASSET", e)
        emptyList()
    }

    fun recentIds(): List<String> = try {
        val array = JSONArray(prefs.getString(RECENT, "[]"))
        List(array.length()) { array.getString(it) }.takeLast(RECENT_LIMIT)
    } catch (e: JSONException) {
        Log.w(TAG, "Discarding unreadable quiz history", e)
        emptyList()
    }

    fun recordDisplayed(id: String) {
        val queue = (recentIds() + id).takeLast(RECENT_LIMIT)
        prefs.edit().putString(RECENT, JSONArray(queue).toString()).apply()
    }

    companion object {
        private const val TAG = "ChristmasQuiz"
        private const val ASSET = "cquiz/christmas_quiz_pool.json"
        private const val RECENT = "recent_ids"

        internal fun parsePool(json: String): List<QuizQuestion> {
            val rows = JSONObject(json).getJSONArray("question")
            val seen = mutableSetOf<String>()
            return buildList {
                for (i in 0 until rows.length()) {
                    try {
                        val row = requireNotNull(rows.optJSONObject(i)) { "expected a question object" }
                        val id = row.opt("id") as? String
                        require(!id.isNullOrBlank()) { "blank or missing id" }
                        val prompt = row.opt("question") as? String
                        requireNotNull(prompt) { "question must be a string" }
                        val answers = row.optJSONArray("answers")
                        require(answers != null && answers.length() == 4) { "expected four answers" }
                        val choices = List(4) { n ->
                            requireNotNull(answers.opt(n) as? String) { "answer $n must be a string" }
                        }
                        val correct = row.opt("correctAnswerIndex") as? Int
                        require(correct != null && correct in 0..3) { "invalid correctAnswerIndex" }
                        require(seen.add(id)) { "duplicate id '$id'" }
                        add(QuizQuestion(id, prompt, choices, correct))
                    } catch (e: IllegalArgumentException) {
                        Log.w(TAG, "Skipping question[$i]: ${e.message}")
                    }
                }
            }
        }
    }
}
