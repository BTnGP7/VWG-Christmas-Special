package com.example.vwg_christmas_special.mainmenu

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.example.vwg_christmas_special.R

/**
 * Base class for every feature screen shown by [FeatureHost].
 *
 * The feature layout must include `@layout/include_main_menu_button`; the button is wired to
 * [FeatureHost.returnToMainMenu] here. Subclasses overriding [onViewCreated] must call `super`.
 *
 * Register media, timers and pending operations with [featureWork] before starting them. Work is
 * cancelled on focus loss, backgrounding and view destruction and never restarts automatically.
 * After a cancellation [featureWork] refers to a fresh, empty instance, so a later user action can
 * start new work; read it when starting work instead of caching it. Subclasses must not start
 * robot actions, videos or timers automatically when `savedInstanceState` is not null.
 * Returning to the menu removes the fragment and its fragment-scoped ViewModel state.
 */
abstract class FeatureFragment(
    @LayoutRes contentLayoutId: Int,
    @param:StringRes private val destinationTitle: Int,
) : Fragment(contentLayoutId) {

    protected lateinit var featureWork: FeatureWork
        private set

    private var hadRobotFocus = false
    private val focusListener = PepperSession.FocusListener { focused ->
        if (!focused && hadRobotFocus) cancelFeatureWork()
        hadRobotFocus = focused
    }

    protected val featureHost: FeatureHost
        get() = requireActivity() as FeatureHost

    protected val pepperSession: PepperSession
        get() = featureHost.pepperSession

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        featureWork = FeatureWork()
        hadRobotFocus = false
        view.findViewById<TextView>(R.id.feature_destination_title)?.setText(destinationTitle)
        val mainMenuButton = checkNotNull(view.findViewById<View>(R.id.feature_main_menu_button)) {
            "${javaClass.simpleName} must include @layout/include_main_menu_button"
        }
        mainMenuButton.setOnClickListener { featureHost.returnToMainMenu() }
        pepperSession.addFocusListener(focusListener)
    }

    override fun onStop() {
        cancelFeatureWork()
        super.onStop()
    }

    override fun onDestroyView() {
        pepperSession.removeFocusListener(focusListener)
        if (::featureWork.isInitialized) featureWork.cancel()
        super.onDestroyView()
    }

    /**
     * Invalidates feature callbacks and releases registered resources; safe to call repeatedly.
     * While the view exists, a fresh [FeatureWork] replaces the cancelled one.
     */
    fun cancelFeatureWork() {
        if (!::featureWork.isInitialized) return
        featureWork.cancel()
        if (view != null) featureWork = FeatureWork()
    }
}
