package com.example.vwg_christmas_special.cmusic

import androidx.annotation.StringRes
import com.example.vwg_christmas_special.R
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicCatalogTest {
    // Gradle runs unit tests with the module directory as working directory.
    private val assetNames = File("src/main/assets/cmusic").list()?.toSet()
        ?: error("src/main/assets/cmusic not found from ${File("").absolutePath}")

    /** Unit tests have no Android resources, so the text is read from `cmusic.xml` by resource name. */
    private fun titleText(@StringRes id: Int): String {
        val name = R.string::class.java.fields.single { it.getInt(null) == id }.name
        val file = listOf(File("src/main/res/values/cmusic.xml"), File("app/src/main/res/values/cmusic.xml"))
            .firstOrNull { it.isFile } ?: error("Missing src/main/res/values/cmusic.xml")
        return Regex("""<string name="$name">(.*?)</string>""")
            .find(file.readText(Charsets.UTF_8))?.groupValues?.get(1)
            ?: error("$name is not defined in cmusic.xml")
    }

    @Test
    fun titlesMatchTheRequirementsInOrder() {
        assertEquals(
            listOf(
                "All I want for Christmas",
                "In der Weihnachtsbäckerei",
                "Marys Boy Child",
                "O du Fröhliche",
                "Rocking around the Christmas Tree",
            ),
            MusicCatalog.tracks.map { titleText(it.title) },
        )
        assertEquals("Glow of the Christmas Tree", titleText(MusicCatalog.hiddenTrack.title))
    }

    @Test
    fun everyTrackPathNamesAnExistingAssetWithExactSpelling() {
        // The asset lookup on the device is case-sensitive and compares the exact characters.
        (MusicCatalog.tracks + MusicCatalog.hiddenTrack).forEach { track ->
            assertTrue(track.assetPath.startsWith("cmusic/"))
            assertTrue(track.assetPath.endsWith(".mp3"))
            assertTrue(
                "${track.assetPath} does not match a file in assets/cmusic: $assetNames",
                track.assetPath.removePrefix("cmusic/") in assetNames,
            )
        }
    }

    @Test
    fun trackPathsAreUniqueAndTheHiddenTrackIsNotPlayableWithoutThePassword() {
        val all = MusicCatalog.tracks + MusicCatalog.hiddenTrack
        assertEquals(all.size, all.map { it.assetPath }.distinct().size)
        assertTrue(MusicCatalog.hiddenTrack !in MusicCatalog.tracks)
        assertEquals(5, MusicCatalog.tracks.size)
    }

    @Test
    fun randomSelectionReturnsOnlyCatalogTracksAndReachesEveryOne() {
        val picked = (0 until 500).map { MusicCatalog.pickRandom(Random(it)) }.toSet()
        assertEquals(MusicCatalog.tracks.toSet(), picked)
    }

    @Test
    fun clipStartLeavesRoomForTheWholeClipAndIsSpreadOverTheSong() {
        val starts = (0 until 2_000).map { randomClipStartMs(100_000, 14_000, Random(it)) }
        assertTrue(starts.all { it in 0..86_000 })
        assertTrue("starts are not spread: ${starts.min()}..${starts.max()}", starts.min() < 5_000)
        assertTrue("starts are not spread: ${starts.min()}..${starts.max()}", starts.max() > 81_000)
    }

    @Test
    fun clipStartReachesBothEndsOfTheValidRange() {
        val starts = (0 until 50).map { randomClipStartMs(14_001, 14_000, Random(it)) }.toSet()
        assertEquals(setOf(0, 1), starts)
    }

    @Test
    fun clipStartIsZeroWhenTheSongIsNotLongerThanTheClipOrItsLengthIsUnknown() {
        assertEquals(0, randomClipStartMs(14_000, 14_000))
        assertEquals(0, randomClipStartMs(9_000, 14_000))
        assertEquals(0, randomClipStartMs(0, 14_000))
        assertEquals(0, randomClipStartMs(-1, 14_000))
    }
}
