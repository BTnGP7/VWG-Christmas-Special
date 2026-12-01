package com.example.vwg_christmas_special.cjokes

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

internal class JokeStore(context: Context) {
    private val assets = context.assets
    private val prefs = context.getSharedPreferences("christmas_jokes", Context.MODE_PRIVATE)

    fun draw(language: JokeLanguage): Joke? {
        val jokes = try {
            val json = assets.open(language.asset).bufferedReader().use { it.readText() }
            parseJokes(json, language)
        } catch (e: IOException) {
            Log.e(TAG, "Cannot read ${language.asset}", e)
            return null
        } catch (e: JSONException) {
            Log.e(TAG, "Invalid catalog ${language.asset}", e)
            return null
        }

        val key = "recent_${language.code}"
        val recent = try {
            val ids = JSONArray(prefs.getString(key, "[]"))
            List(ids.length()) { ids.getString(it) }.takeLast(HISTORY_SIZE)
        } catch (e: JSONException) {
            Log.w(TAG, "Discarding unreadable history for ${language.code}", e)
            emptyList()
        }
        val joke = chooseJoke(jokes, recent) ?: return null
        val updated = (recent + joke.id).takeLast(HISTORY_SIZE)
        prefs.edit().putString(key, JSONArray(updated).toString()).apply()
        return joke
    }

    companion object {
        private const val TAG = "ChristmasJokes"
        private const val HISTORY_SIZE = 5

        internal fun parseJokes(json: String, language: JokeLanguage): List<Joke> {
            val rows = JSONObject(json).getJSONArray(language.listKey)
            val seen = mutableSetOf<String>()
            return buildList {
                for (i in 0 until rows.length()) {
                    try {
                        val row = rows.getJSONObject(i)
                        val id = (row.opt("id") as? String)?.trim()
                        require(!id.isNullOrEmpty()) { "missing joke id" }
                        val lines = row.getJSONArray(language.textKey)
                        require(lines.length() > 0) { "empty joke" }
                        val text = (0 until lines.length()).joinToString(" ") { n ->
                            val line = lines.opt(n) as? String
                            require(!line.isNullOrBlank()) { "invalid joke text at line $n" }
                            line.trim()
                        }
                        require(seen.add(id)) { "duplicate joke id '$id'" }
                        add(Joke("${language.code}:$id", text, language))
                    } catch (e: JSONException) {
                        Log.w(TAG, "Skipping ${language.asset}[$i]: ${e.message}")
                    } catch (e: IllegalArgumentException) {
                        Log.w(TAG, "Skipping ${language.asset}[$i]: ${e.message}")
                    }
                }
            }
        }
    }
}
