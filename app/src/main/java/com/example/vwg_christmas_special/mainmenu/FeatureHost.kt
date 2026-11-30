package com.example.vwg_christmas_special.mainmenu

/**
 * Contract between the host Activity and its fragments: shared Pepper access and the single
 * navigation path between the main menu and the features.
 */
interface FeatureHost {

    val pepperSession: PepperSession

    /** Opens [feature]. Ignored while another feature is shown, so repeated taps open it only once. */
    fun openFeature(feature: Feature)

    /**
     * Cancels the visible feature and shows the main menu: stops Pepper's actions, lets the feature
     * stop its media and timers, then removes it together with its state. Ignored on the main menu.
     */
    fun returnToMainMenu()
}
