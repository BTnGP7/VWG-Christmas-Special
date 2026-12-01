package com.example.vwg_christmas_special.cjokes

import com.aldebaran.qi.sdk.`object`.locale.Language
import com.aldebaran.qi.sdk.`object`.locale.Locale
import com.aldebaran.qi.sdk.`object`.locale.Region

internal enum class JokeLanguage(
    val code: String,
    val asset: String,
    val listKey: String,
    val textKey: String,
    val speechLocale: Locale,
) {
    GERMAN("de", "cjokes/witze_de.json", "witze", "witz", Locale(Language.GERMAN, Region.GERMANY)),
    ENGLISH("en", "cjokes/jokes_en.json", "jokes", "joke", Locale(Language.ENGLISH, Region.UNITED_STATES)),
}

internal data class Joke(val id: String, val text: String, val language: JokeLanguage)

internal fun chooseJoke(jokes: List<Joke>, recent: List<String>): Joke? {
    val fresh = jokes.filterNot { it.id in recent }
    // If all are cooling down, the least recently used cannot be the last joke unless it is alone.
    return fresh.randomOrNull() ?: jokes.minByOrNull { recent.lastIndexOf(it.id) }
}
