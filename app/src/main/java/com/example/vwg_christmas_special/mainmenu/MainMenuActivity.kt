package com.example.vwg_christmas_special.mainmenu

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.aldebaran.qi.sdk.QiSDK
import com.example.vwg_christmas_special.R

/**
 * Single host Activity of the app.
 *
 * Holds Pepper's robot focus for its whole lifetime through [PepperSession] and shows either
 * [MainMenuFragment] or exactly one [FeatureFragment]. The theme draws `m_background` behind every
 * screen; fullscreen features cover it with an opaque layout.
 */
class MainMenuActivity : AppCompatActivity(), FeatureHost {

    override val pepperSession = PepperSession()

    private val navigationState by lazy {
        ViewModelProvider(this)[NavigationState::class.java]
    }

    private var mainMenuPending: Boolean
        get() = navigationState.mainMenuPending
        set(value) { navigationState.mainMenuPending = value }

    /** Retains cancellation requested after state saving until a resumed host can navigate safely. */
    class NavigationState : ViewModel() {
        var mainMenuPending = false
    }

    private val backToMainMenu = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = returnToMainMenu()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main_menu)

        mainMenuPending = mainMenuPending ||
            (savedInstanceState?.getBoolean(MAIN_MENU_PENDING) == true)
        QiSDK.register(this, pepperSession)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .add(R.id.main_container, MainMenuFragment())
                .commitNow()
        }
        supportFragmentManager.addOnBackStackChangedListener { updateBackHandling() }
        onBackPressedDispatcher.addCallback(this, backToMainMenu)
        updateBackHandling()
    }

    override fun onPostResume() {
        super.onPostResume()
        if (mainMenuPending) popToMainMenu()
    }

    override fun onStart() {
        super.onStart()
        pepperSession.setForeground(true)
    }

    override fun onStop() {
        pepperSession.setForeground(false)
        currentFeature()?.cancelFeatureWork()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(MAIN_MENU_PENDING, mainMenuPending)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        currentFeature()?.cancelFeatureWork()
        pepperSession.release()
        QiSDK.unregister(this, pepperSession)
        super.onDestroy()
    }

    /** Opens one registered destination; all subsequent taps are ignored until it is closed. */
    override fun openFeature(feature: Feature) {
        val fragmentManager = supportFragmentManager
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            fragmentManager.isStateSaved || mainMenuPending || currentFeature() != null
        ) return
        val fragment = feature.createFragment()

        pepperSession.stopAll()
        fragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .replace(R.id.main_container, fragment, FEATURE_TAG)
            .addToBackStack(FEATURE_BACK_STACK)
            .commit()
        // Applied immediately so that a second fast tap already finds the open feature.
        fragmentManager.executePendingTransactions()
    }

    /** Shared path for both the feature's main-menu button and Android Back. */
    override fun returnToMainMenu() {
        if (mainMenuPending) return
        val feature = currentFeature() ?: return
        mainMenuPending = true
        pepperSession.stopAll()
        feature.cancelFeatureWork()
        popToMainMenu()
    }

    private fun popToMainMenu() {
        if (supportFragmentManager.isStateSaved) {
            mainMenuPending = true
            return
        }
        mainMenuPending = false
        supportFragmentManager.popBackStackImmediate(
            FEATURE_BACK_STACK,
            FragmentManager.POP_BACK_STACK_INCLUSIVE,
        )
    }

    private fun currentFeature(): FeatureFragment? =
        supportFragmentManager.findFragmentByTag(FEATURE_TAG) as? FeatureFragment

    private fun updateBackHandling() {
        backToMainMenu.isEnabled = supportFragmentManager.backStackEntryCount > 0
    }

    private companion object {
        const val FEATURE_TAG = "feature"
        const val FEATURE_BACK_STACK = "feature"
        const val MAIN_MENU_PENDING = "main_menu_pending"
    }
}
