package com.example.vwg_christmas_special.mainmenu

import com.example.vwg_christmas_special.cjokes.ChristmasJokesFragment
import com.example.vwg_christmas_special.cmusic.ChristmasMusicFragment
import com.example.vwg_christmas_special.cmusic.HiddenMusicFragment
import com.example.vwg_christmas_special.cquiz.ChristmasQuizFragment
import com.example.vwg_christmas_special.cstories.ChristmasStoriesFragment
import com.example.vwg_christmas_special.infofeier.JahresabschlussfeierFragment
import com.example.vwg_christmas_special.moves.MoveFragment

/**
 * Registered destinations: one per main-menu button, each a [FeatureFragment] shown in the single
 * Activity. [HIDDEN_MUSIC] has no menu button of its own: it is opened by double-tapping the music button.
 */
enum class Feature(
    val createFragment: () -> FeatureFragment,
) {
    STORIES(::ChristmasStoriesFragment),
    QUIZ(::ChristmasQuizFragment),
    JOKES(::ChristmasJokesFragment),
    MOVES(::MoveFragment),
    INFOFEIER(::JahresabschlussfeierFragment),
    MUSIC(::ChristmasMusicFragment),
    HIDDEN_MUSIC(::HiddenMusicFragment);
}
