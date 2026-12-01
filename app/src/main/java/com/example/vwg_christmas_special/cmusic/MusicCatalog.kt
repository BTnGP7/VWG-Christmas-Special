package com.example.vwg_christmas_special.cmusic

import androidx.annotation.StringRes
import com.example.vwg_christmas_special.R
import kotlin.random.Random

/**
 * A song bundled in `assets/cmusic`. [title] and [artist] are string resources so that all
 * user-visible text lives in `res/values/cmusic.xml`. [artist] is shown below the title when it is
 * set; the requirements name titles only, so no artist is set yet.
 */
data class MusicTrack(
    @param:StringRes val title: Int,
    @param:StringRes val artist: Int?,
    val assetPath: String,
)

/** The songs of the Christmas music feature. Asset names are case-sensitive on the device. */
internal object MusicCatalog {

    /** Songs of the normal feature; one of them is drawn at random for every visit. */
    val tracks: List<MusicTrack> = listOf(
        MusicTrack(
            R.string.cmusic_title_all_i_want_for_christmas,
            null,
            "cmusic/cm_all_i_want_for_Christmas_is_you.mp3",
        ),
        MusicTrack(
            R.string.cmusic_title_in_der_weihnachtsbaeckerei,
            null,
            "cmusic/cm_in_der_weihnachtsbäckerei.mp3",
        ),
        MusicTrack(R.string.cmusic_title_marys_boy_child, null, "cmusic/cm_marys_boy_child.mp3"),
        MusicTrack(R.string.cmusic_title_o_du_froehliche, null, "cmusic/cm_o_du_fröhliche.mp3"),
        MusicTrack(
            R.string.cmusic_title_rocking_around_the_christmas_tree,
            null,
            "cmusic/cm_rocking_around_the_christmas_tree.mp3",
        ),
    )

    /** Song behind the password gate. It is deliberately not part of [tracks]. */
    val hiddenTrack = MusicTrack(
        R.string.cmusic_title_glow_of_the_christmas_tree,
        null,
        "cmusic/cm_glow_of_the_Christmas_Tree.mp3",
    )

    /** Draws one of [tracks] with equal probability; there is no cooldown between visits. */
    fun pickRandom(random: Random = Random.Default): MusicTrack = tracks.random(random)
}

/**
 * Random start position for a clip of [clipLengthMs] in a song of [durationMs], chosen so that the
 * whole clip still fits into the song. Returns 0 when the song is not longer than the clip or its
 * duration is unknown (zero or negative).
 */
internal fun randomClipStartMs(durationMs: Int, clipLengthMs: Int, random: Random = Random.Default): Int {
    val latestStartMs = durationMs - clipLengthMs
    return if (latestStartMs > 0) random.nextInt(latestStartMs + 1) else 0
}
