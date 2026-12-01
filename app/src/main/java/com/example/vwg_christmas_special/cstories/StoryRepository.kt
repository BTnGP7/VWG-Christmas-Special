package com.example.vwg_christmas_special.cstories

import android.content.res.AssetManager
import android.util.Log
import androidx.annotation.DrawableRes
import com.example.vwg_christmas_special.R
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException

/** Validated asset content; paragraph order is identical to the source JSON. */
data class ChristmasStory(
    val id: String,
    val title: String,
    val paragraphs: List<String>,
    @param:DrawableRes val icon: Int,
)

/** Loads each story independently so a broken asset does not hide the remaining stories. */
class StoryRepository(private val assets: AssetManager) {
    /** Includes failed asset paths so the UI can report incomplete data explicitly. */
    data class Result(val stories: List<ChristmasStory>, val failedPaths: List<String>)

    /** Reads packaged assets off the UI thread. No drawable name is resolved dynamically. */
    fun load(): Result {
        val stories = mutableListOf<ChristmasStory>()
        val failures = mutableListOf<String>()
        SOURCES.forEach { (id, icon) ->
            val path = "cstories/$id.json"
            try {
                val json = assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
                stories += parse(json, id, icon)
            } catch (error: IOException) {
                Log.e(TAG, "Cannot read $path", error)
                failures += path
            } catch (error: JSONException) {
                Log.e(TAG, "Malformed story $path", error)
                failures += path
            } catch (error: IllegalArgumentException) {
                Log.e(TAG, "Invalid story $path", error)
                failures += path
            }
        }
        return Result(stories, failures)
    }

    companion object {
        private const val TAG = "StoryRepository"
        private val SOURCES = linkedMapOf(
            "der_besondere_besuch" to R.drawable.cs_der_besondere_besuch_icon,
            "schnee_kekse_und_kakao" to R.drawable.cs_schnee_kekse_und_kakao_icon,
            "weihnachtsmarkt_auf_dem_campus" to R.drawable.cs_weihnachtsmarkt_auf_dem_campus_icon,
        )

        /** Strictly checks field types, nonempty text, asset identity and its verified icon mapping. */
        internal fun parse(json: String, expectedId: String, @DrawableRes icon: Int): ChristmasStory {
            val tokens = JSONTokener(json)
            val root = tokens.nextValue()
            require(root is JSONObject && tokens.nextClean() == '\u0000') { "Invalid JSON document" }
            fun text(key: String): String {
                val value = root.get(key)
                require(value is String && value.isNotBlank()) { "Invalid $key" }
                return value
            }
            val id = text("id")
            require(id == expectedId) { "Story ID does not match asset" }
            val title = text("title")
            require(text("iconDrawable") == "cs_${expectedId}_icon") { "Unexpected story icon" }
            val key = if (root.has("paragraphs")) "paragraphs" else "lines"
            val array = root.getJSONArray(key)
            require(array.length() > 0) { "Empty story" }
            val paragraphs = List(array.length()) { index ->
                val value = array.get(index)
                require(value is String && value.isNotBlank()) { "Invalid paragraph $index" }
                value
            }
            return ChristmasStory(id, title, paragraphs, icon)
        }
    }
}
