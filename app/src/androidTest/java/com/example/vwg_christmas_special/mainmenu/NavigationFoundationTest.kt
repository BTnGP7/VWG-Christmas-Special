package com.example.vwg_christmas_special.mainmenu

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.cmusic.ChristmasMusicFragment
import com.example.vwg_christmas_special.cmusic.HiddenMusicFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Device checks for destinations, duplicate taps, resource ownership and recreation. */
@RunWith(AndroidJUnit4::class)
class NavigationFoundationTest {
    /** Exercises the real menu buttons, including protection against repeated feature taps. */
    @Test
    fun everyDestinationOpensOnlyOnceAndReturnsThroughSharedButton() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val buttons = mapOf(
                    R.id.main_menu_stories to Feature.STORIES,
                    R.id.main_menu_quiz to Feature.QUIZ,
                    R.id.main_menu_jokes to Feature.JOKES,
                    R.id.main_menu_moves to Feature.MOVES,
                    R.id.main_menu_infofeier to Feature.INFOFEIER,
                )
                buttons.forEach { (buttonId, destination) ->
                    val button = activity.findViewById<android.view.View>(buttonId)
                    assertTrue(button.isEnabled)
                    button.performClick()
                    val manager = activity.supportFragmentManager
                    val fragment = manager.findFragmentById(R.id.main_container)
                    assertEquals(destination.createFragment().javaClass, fragment?.javaClass)
                    activity.openFeature(destination)
                    assertEquals(1, manager.backStackEntryCount)
                    assertTrue(fragment === manager.findFragmentById(R.id.main_container))

                    fragment!!.requireView().findViewById<android.view.View>(
                        R.id.feature_main_menu_button,
                    ).performClick()
                    assertEquals(0, manager.backStackEntryCount)
                    assertTrue(manager.findFragmentById(R.id.main_container) is MainMenuFragment)
                }
            }
        }
    }

    @Test
    fun introductionStateSurvivesNavigationAndConfigurationChange() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                ViewModelProvider(activity)[MainMenuViewModel::class.java].introductionStarted = true
                activity.openFeature(Feature.JOKES)
                activity.returnToMainMenu()
                assertTrue(ViewModelProvider(activity)[MainMenuViewModel::class.java].introductionStarted)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(ViewModelProvider(activity)[MainMenuViewModel::class.java].introductionStarted)
            }
        }
    }

    @Test
    fun backCancelsFeatureAndRecreationDoesNotDuplicateDestination() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { it.openFeature(Feature.QUIZ) }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
                activity.onBackPressedDispatcher.onBackPressed()
                assertTrue(
                    activity.supportFragmentManager.findFragmentById(R.id.main_container)
                        is MainMenuFragment,
                )
            }
        }
    }

    /** A cancellation after state saving must survive the old Activity being destroyed. */
    @Test
    fun deferredReturnSurvivesRecreation() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { it.openFeature(Feature.STORIES) }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { it.returnToMainMenu() }
            scenario.recreate()
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity {
                assertEquals(0, it.supportFragmentManager.backStackEntryCount)
                assertTrue(
                    it.supportFragmentManager.findFragmentById(R.id.main_container)
                        is MainMenuFragment,
                )
            }
        }
    }

    @Test
    fun cancelledWorkDropsCallbacksAndCancelsLateResources() {
        var called = false
        var released = 0
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val work = FeatureWork()
            work.onCancel { released++ }
            work.postDelayed { called = true }
            work.cancel()
            work.onCancel { released++ }
            work.postDelayed { called = true }
            work.cancel()
            assertFalse(work.isActive)
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertFalse(called)
        assertEquals(2, released)
    }

    @Test
    fun robotFactoriesAreNotCalledWithoutFocusOrAfterRelease() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val session = PepperSession()
            session.setForeground(true)
            assertFalse(session.sayIfIdle("Darf ohne Fokus nicht gesprochen werden"))
            assertFalse(session.runAction<Void>(
                prepare = { error("Must not prepare without focus") },
                start = { error("Must not run without focus") },
            ))
            session.onRobotFocusRefused("Test")
            assertFalse(session.hasFocus)
            session.release()
            assertFalse(session.say("Darf nicht gesprochen werden"))
        }
    }

    /** A single tap on the music button must wait out the double-tap window before opening the music. */
    @Test
    fun musicSingleTapOpensTheNormalMusicOnlyAfterTheDoubleTapWindow() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<android.view.View>(R.id.main_menu_music).performClick()
                assertTrue(currentDestination(activity) is MainMenuFragment)
            }
            waitForDoubleTapWindow()
            scenario.onActivity { activity ->
                assertTrue(currentDestination(activity) is ChristmasMusicFragment)
                assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
                activity.returnToMainMenu()
                assertTrue(currentDestination(activity) is MainMenuFragment)
            }
        }
    }

    /** A double tap opens the hidden music alone; the held-back single tap must not open the music too. */
    @Test
    fun musicDoubleTapOpensOnlyTheHiddenMusic() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val button = activity.findViewById<android.view.View>(R.id.main_menu_music)
                button.performClick()
                button.performClick()
                assertTrue(currentDestination(activity) is HiddenMusicFragment)
            }
            waitForDoubleTapWindow()
            scenario.onActivity { activity ->
                assertTrue(currentDestination(activity) is HiddenMusicFragment)
                assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
                activity.returnToMainMenu()
            }
        }
    }

    /** Three wrong passwords return to the menu; reopening the hidden music grants three attempts again. */
    @Test
    fun hiddenMusicAllowsThreeAttemptsAndResetsWhenReopened() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { it.openFeature(Feature.HIDDEN_MUSIC) }
            repeat(2) {
                scenario.onActivity { activity ->
                    submitWrongPassword(activity)
                    assertTrue(currentDestination(activity) is HiddenMusicFragment)
                }
            }
            scenario.onActivity { activity ->
                submitWrongPassword(activity)
                assertTrue(currentDestination(activity) is MainMenuFragment)
                activity.openFeature(Feature.HIDDEN_MUSIC)
                assertTrue(currentDestination(activity) is HiddenMusicFragment)
            }
            repeat(2) {
                scenario.onActivity { activity ->
                    submitWrongPassword(activity)
                    assertTrue(currentDestination(activity) is HiddenMusicFragment)
                }
            }
            scenario.onActivity { it.returnToMainMenu() }
        }
    }

    private fun currentDestination(activity: MainMenuActivity) =
        activity.supportFragmentManager.findFragmentById(R.id.main_container)

    private fun submitWrongPassword(activity: MainMenuActivity) {
        val screen = currentDestination(activity)!!.requireView()
        screen.findViewById<android.widget.EditText>(R.id.cmusic_password_input).setText(WRONG_PASSWORD)
        screen.findViewById<android.view.View>(R.id.cmusic_password_submit).performClick()
    }

    private fun waitForDoubleTapWindow() {
        Thread.sleep(DOUBLE_TAP_WAIT_MS)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private companion object {
        const val WRONG_PASSWORD = "falsches Passwort"
        const val DOUBLE_TAP_WAIT_MS = 1_000L
    }
}
