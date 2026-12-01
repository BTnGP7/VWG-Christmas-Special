package com.example.vwg_christmas_special.infofeier

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.Feature
import com.example.vwg_christmas_special.mainmenu.MainMenuActivity
import com.example.vwg_christmas_special.mainmenu.MainMenuFragment
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Device checks for the flyer: real [android.graphics.pdf.PdfRenderer] output, layout, cancellation and recreation. */
@RunWith(AndroidJUnit4::class)
class JahresabschlussfeierTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun bundledFlyerRendersLetterboxedAndLeavesNoTemporaryFileBehind() {
        val pages = PdfPageRenderer.render(context, JahresabschlussfeierFragment.FLYER_ASSET_PATH, 1000, 600)

        assertTrue(pages.isNotEmpty())
        for (page in pages) {
            assertTrue("${page.width}x${page.height}", page.width <= 1000 && page.height <= 600)
            assertTrue("${page.width}x${page.height}", page.width == 1000 || page.height == 600)
            assertTrue("The flyer page is blank", hasNonWhitePixel(page))
        }
        // The worker of an earlier screen may still be finishing its own file.
        assertTrue("A temporary PDF copy was left behind", waitUntil { temporaryFiles().isEmpty() })
    }

    @Test
    fun flyerIsShownBelowTheMainMenuButtonAndTheButtonClosesTheScreen() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { it.openFeature(Feature.INFOFEIER) }
            assertTrue("The flyer was not rendered in time", scenario.awaitFlyerPages() > 0)

            scenario.onActivity { activity ->
                val screen = flyerFragment(activity).requireView()
                val page = screen.findViewById<LinearLayout>(R.id.infofeier_pages).getChildAt(0) as ImageView
                val bitmap = (page.drawable as BitmapDrawable).bitmap
                assertTrue("The flyer is a landscape page", bitmap.width > bitmap.height)
                assertEquals(ImageView.ScaleType.FIT_CENTER, page.scaleType)
                assertNotNull(page.contentDescription)
                assertFalse(screen.findViewById<TextView>(R.id.infofeier_status).isShown)

                val button = screen.findViewById<View>(R.id.feature_main_menu_button)
                val viewer = screen.findViewById<View>(R.id.infofeier_viewer)
                assertTrue(button.isShown)
                assertTrue("The button must be above the PDF", button.bottomInWindow() <= viewer.topInWindow())
                // A page is as tall as the viewport, so a single page is shown completely.
                assertEquals(viewer.height, page.layoutParams.height)

                button.performClick()
                assertEquals(0, activity.supportFragmentManager.backStackEntryCount)
                assertTrue(activity.supportFragmentManager.findFragmentById(R.id.main_container) is MainMenuFragment)
            }
        }
    }

    @Test
    fun closingWhileTheFlyerIsStillLoadingIsSafeAndLeavesNothingBehind() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.openFeature(Feature.INFOFEIER)
                flyerFragment(activity).requireView().findViewById<View>(R.id.feature_main_menu_button)
                    .performClick()
                assertTrue(activity.supportFragmentManager.findFragmentById(R.id.main_container) is MainMenuFragment)
            }

            assertTrue("A temporary PDF copy was left behind", waitUntil { temporaryFiles().isEmpty() })
            scenario.onActivity { activity ->
                assertTrue(activity.supportFragmentManager.findFragmentById(R.id.main_container) is MainMenuFragment)
            }
        }
    }

    @Test
    fun recreatedScreenShowsTheFlyerAgainButStartsNoExplanationOrTimer() {
        ActivityScenario.launch(MainMenuActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.openFeature(Feature.INFOFEIER)
                assertTrue(flyerFragment(activity).hasAnnouncement)
            }
            assertTrue(scenario.awaitFlyerPages() > 0)

            scenario.recreate()

            scenario.onActivity { activity ->
                assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
                assertFalse("A recreated screen must not start a second run", flyerFragment(activity).hasAnnouncement)
            }
            assertTrue("The flyer was not shown again", scenario.awaitFlyerPages() > 0)
        }
    }

    private fun flyerFragment(activity: MainMenuActivity): JahresabschlussfeierFragment =
        activity.supportFragmentManager.findFragmentById(R.id.main_container) as JahresabschlussfeierFragment

    /** Waits for the background rendering and returns the number of page views that are shown. */
    private fun ActivityScenario<MainMenuActivity>.awaitFlyerPages(): Int {
        var pages = 0
        waitUntil {
            onActivity { pages = it.findViewById<LinearLayout>(R.id.infofeier_pages)?.childCount ?: 0 }
            pages > 0
        }
        return pages
    }

    private fun waitUntil(condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MILLIS
        while (!condition()) {
            if (SystemClock.elapsedRealtime() > deadline) return false
            Thread.sleep(POLL_MILLIS)
        }
        return true
    }

    private fun temporaryFiles(): List<String> =
        File(context.cacheDir, "infofeier").list()?.toList().orEmpty()

    private fun hasNonWhitePixel(bitmap: Bitmap): Boolean {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.any { it != Color.WHITE }
    }

    private fun View.topInWindow(): Int {
        val location = IntArray(2)
        getLocationInWindow(location)
        return location[1]
    }

    private fun View.bottomInWindow() = topInWindow() + height

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
        const val POLL_MILLIS = 100L
    }
}
