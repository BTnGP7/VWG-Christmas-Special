package com.example.vwg_christmas_special.cjokes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JokeSelectionTest {
    private val jokes = (1..6).map { Joke("en:$it", "Joke $it", JokeLanguage.ENGLISH) }

    @Test
    fun sixthJokeIsAlwaysSelectedWhenTheOtherFiveAreRecent() {
        assertEquals(jokes.last(), chooseJoke(jokes, jokes.take(5).map { it.id }))
    }

    @Test
    fun smallPoolUsesOldestLastUseEvenWithRepeatedIdsInHistory() {
        val (a, b, c) = jokes
        assertEquals(b, chooseJoke(listOf(a, b, c), listOf(a.id, c.id, b.id, c.id, a.id)))
        assertEquals(b, chooseJoke(listOf(a, b), listOf(b.id, a.id)))
    }

    @Test
    fun singletonMayRepeatAndEmptyCatalogReturnsNoJoke() {
        val only = jokes.first()
        assertEquals(only, chooseJoke(listOf(only), listOf(only.id)))
        assertNull(chooseJoke(emptyList(), listOf(only.id)))
    }
}
