package com.example.vwg_christmas_special.cstories

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vwg_christmas_special.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Uses Android's real AssetManager and JSON parser, not JVM JSON stubs. */
@RunWith(AndroidJUnit4::class)
class StoryRepositoryTest {
    @Test
    fun packagedStoriesHaveVerifiedIconsAndOriginalParagraphOrder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val result = StoryRepository(context.assets).load()
        assertTrue(result.failedPaths.isEmpty())
        assertEquals(
            listOf("der_besondere_besuch", "schnee_kekse_und_kakao", "weihnachtsmarkt_auf_dem_campus"),
            result.stories.map { it.id },
        )
        result.stories.forEach { story ->
            assertFalse(story.title.isBlank())
            assertTrue(story.paragraphs.isNotEmpty())
            assertEquals("cs_${story.id}_icon", context.resources.getResourceEntryName(story.icon))
            context.resources.openRawResource(story.icon).use { assertTrue(it.read() >= 0) }
        }
        assertEquals(
            "Es war der letzte Arbeitstag vor Weihnachten bei Arvato Systems.",
            result.stories.first().paragraphs.first(),
        )
        assertEquals(
            "dass der Auditor bald wiederkommt.",
            result.stories.first().paragraphs.last(),
        )
    }

    @Test
    fun linesAlternativePreservesOrder() {
        val story = parse("""["Zweiter Satz.", "Erster Satz."]""", "lines")
        assertEquals(listOf("Zweiter Satz.", "Erster Satz."), story.paragraphs)
    }

    @Test
    fun malformedOrEmptyParagraphsAreRejected() {
        listOf("[]", """[""]""", """[" "]""", "[42]", "[null]", "{}").forEach { paragraphs ->
            assertRejected { parse(paragraphs) }
        }
        assertRejected { parse("""["Text"]""", "absent") }
    }

    @Test
    fun requiredFieldsAndIdentityAreValidated() {
        val valid = document("""["Text"]""")
        listOf(
            valid.replace("der_besondere_besuch", "unknown"),
            valid.replace("\"Geschichte\"", "42"),
            valid.replace("\"Geschichte\"", "\"\""),
            valid.replace("cs_der_besondere_besuch_icon", "missing_icon"),
            valid.replace("\"iconDrawable\"", "\"missing\""),
            "{",
            "[]",
            "$valid trailing",
        ).forEach { json ->
            assertRejected {
                StoryRepository.parse(json, "der_besondere_besuch", R.drawable.cs_der_besondere_besuch_icon)
            }
        }
    }

    @Test
    fun missingAssetsAreReportedWithoutThrowing() {
        // The instrumentation APK does not contain the application's stories.
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val result = StoryRepository(assets).load()
        assertEquals(3, result.failedPaths.size)
        assertTrue(result.stories.isEmpty())
    }

    private fun parse(paragraphs: String, key: String = "paragraphs"): ChristmasStory =
        StoryRepository.parse(
            document(paragraphs, key), "der_besondere_besuch", R.drawable.cs_der_besondere_besuch_icon,
        )

    private fun document(paragraphs: String, key: String = "paragraphs"): String =
        """{"id":"der_besondere_besuch","title":"Geschichte","$key":$paragraphs,"iconDrawable":"cs_der_besondere_besuch_icon"}"""

    private fun assertRejected(block: () -> Unit) {
        val error = runCatching(block).exceptionOrNull()
        assertTrue(
            "Expected JSON validation failure, got $error",
            error is IllegalArgumentException || error is org.json.JSONException,
        )
    }
}
