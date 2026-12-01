package com.example.vwg_christmas_special.cmusic

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.vwg_christmas_special.R

/**
 * Normal Christmas music: plays a random clip of a randomly chosen song for at most 14 seconds and
 * returns to the main menu two seconds after the clip ended.
 */
class ChristmasMusicFragment : MusicPlaybackFragment(
    R.layout.fragment_christmas_music, R.string.main_menu_music,
) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // A recreated screen does not know its song; the base class sends it back to the menu.
        if (savedInstanceState != null) return
        val track = MusicCatalog.pickRandom()
        view.findViewById<TextView>(R.id.cmusic_title).setText(track.title)
        view.findViewById<TextView>(R.id.cmusic_artist).apply {
            track.artist?.let(::setText)
            isVisible = track.artist != null
        }
        beginPlayback(track, CLIP_LENGTH_MS)
    }

    private companion object {
        const val CLIP_LENGTH_MS = 14_000
    }
}
