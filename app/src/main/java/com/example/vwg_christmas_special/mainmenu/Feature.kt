package com.example.vwg_christmas_special.mainmenu

import com.example.vwg_christmas_special.cjokes.ChristmasJokesFragment
import com.example.vwg_christmas_special.cquiz.ChristmasQuizFragment
import com.example.vwg_christmas_special.cstories.ChristmasStoriesFragment
import com.example.vwg_christmas_special.infofeier.JahresabschlussfeierFragment
import com.example.vwg_christmas_special.moves.MoveFragment

/**
 * Registered menu destinations. Their contents remain placeholders until implemented separately.
 */
enum class Feature(
    val createFragment: () -> FeatureFragment,
) {
    STORIES(::ChristmasStoriesFragment),
    QUIZ(::ChristmasQuizFragment),
    JOKES(::ChristmasJokesFragment),
    MOVES(::MoveFragment),
    INFOFEIER(::JahresabschlussfeierFragment);
}
