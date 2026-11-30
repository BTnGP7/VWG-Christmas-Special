package com.example.vwg_christmas_special.mainmenu

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

/** Activity-owned menu state survives both view replacement and configuration changes. */
class MainMenuViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    val greetings = GreetingSession()

    var introductionStarted: Boolean
        get() = savedState[INTRODUCTION_STARTED] ?: false
        set(value) { savedState[INTRODUCTION_STARTED] = value }

    private companion object {
        const val INTRODUCTION_STARTED = "main_menu_introduction_started"
    }
}
