package com.example.vwg_christmas_special.moves

import androidx.annotation.RawRes
import com.example.vwg_christmas_special.R

/** The moves in rotation order, each with the video shown for it. */
internal enum class Move(@param:RawRes val videoRes: Int) {
    DECORATING(R.raw.moves_pepper_decorating),
    ROCKING(R.raw.moves_pepper_rocking_into_sleep),
    CALCULATING(R.raw.moves_pepper_calculating),
}
