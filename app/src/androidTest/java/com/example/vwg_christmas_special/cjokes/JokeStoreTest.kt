package com.example.vwg_christmas_special.cjokes

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aldebaran.qi.sdk.`object`.locale.Language
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JokeStoreTest {
    @Test
    fun catalogsKeepCompleteTextWithStableDistinctIdsAndMatchingLocales() {
        fun catalog(language: JokeLanguage): Joke {
            val row = """{"id":"1","${language.textKey}":["First line.","Second line."]}"""
            val json = """{"${language.listKey}":[null,{"id":"bad"},$row,$row]}"""
            return JokeStore.parseJokes(json, language).single()
        }
        val german = catalog(JokeLanguage.GERMAN)
        val english = catalog(JokeLanguage.ENGLISH)
        assertEquals("de:1", german.id)
        assertEquals("en:1", english.id)
        assertEquals("First line. Second line.", english.text)
        assertEquals(Language.GERMAN, german.language.speechLocale.language)
        assertEquals(Language.ENGLISH, english.language.speechLocale.language)
    }

    @Test
    fun alternatingDrawsFromReopenedStoresKeepFiveIdsPerLanguage() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Production assets with isolated test APK preferences.
        val context = object : ContextWrapper(instrumentation.context) {
            override fun getAssets() = instrumentation.targetContext.assets
        }
        val prefs = context.getSharedPreferences("christmas_jokes", 0)
        prefs.edit().clear().commit()
        val played = JokeLanguage.entries.associateWith { mutableListOf<String>() }
        repeat(8) {
            for ((language, ids) in played) {
                val joke = checkNotNull(JokeStore(context).draw(language))
                assertFalse(joke.id in ids.takeLast(5))
                assertEquals(language, joke.language)
                ids += joke.id
                val persisted = JSONArray(prefs.getString("recent_${language.code}", null))
                assertEquals(ids.takeLast(5), List(persisted.length()) { persisted.getString(it) })
            }
        }
    }
}
