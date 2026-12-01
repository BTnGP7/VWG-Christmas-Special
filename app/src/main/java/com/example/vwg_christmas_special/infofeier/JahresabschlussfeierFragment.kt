package com.example.vwg_christmas_special.infofeier

import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.example.vwg_christmas_special.R
import com.example.vwg_christmas_special.mainmenu.FeatureFragment
import com.example.vwg_christmas_special.mainmenu.FeatureWork
import com.example.vwg_christmas_special.mainmenu.PepperSession
import java.util.concurrent.Executors

/**
 * Shows the event flyer fullscreen, letterboxed, while Pepper explains it in German.
 *
 * Pepper starts speaking once robot focus is available. When the speech has ended, the flyer stays
 * visible for [DISPLAY_MILLIS] and the screen then returns to the main menu. The control bar with the
 * main-menu button is always above the PDF. Cancelling stops the speech and the timer and closes the
 * screen, which also releases the PDF rendering and the page bitmaps.
 *
 * Only a freshly opened screen starts the explanation and its timer. A recreated screen (after a
 * configuration change or process death) just shows the flyer again, so no second timer can run.
 */
class JahresabschlussfeierFragment : FeatureFragment(
    R.layout.fragment_jahresabschlussfeier, R.string.main_menu_infofeier,
) {
    // Owns the PDF rendering for the lifetime of the view. Unlike featureWork it is not cancelled by
    // focus loss or backgrounding, so a screen that stays open never loses its flyer.
    private var viewerWork: FeatureWork? = null
    private var announcement: FlyerAnnouncement? = null
    private val announcementFocusListener = PepperSession.FocusListener { hasFocus ->
        announcement?.onRobotFocusChanged(hasFocus)
    }

    /** `true` only on the screen instance that was freshly opened; a recreated screen has no run. */
    @get:VisibleForTesting
    internal val hasAnnouncement: Boolean
        get() = announcement != null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setFullscreen(true)
        showFlyer(view)
        if (savedInstanceState == null && announcement == null) announce()
    }

    override fun onDestroyView() {
        pepperSession.removeFocusListener(announcementFocusListener)
        viewerWork?.cancel()
        viewerWork = null
        setFullscreen(false)
        super.onDestroyView()
    }

    private fun announce() {
        val session = pepperSession
        val host = featureHost
        val work = featureWork
        val explanation = resources.getStringArray(R.array.infofeier_explanation).joinToString(" ")
        val run = FlyerAnnouncement(
            speak = { onSpeechEnded -> session.say(explanation) { onSpeechEnded() } },
            startDisplayTimer = { onElapsed -> work.postDelayed(DISPLAY_MILLIS, onElapsed) },
            finish = host::returnToMainMenu,
        )
        work.onCancel {
            run.cancel()
            session.stopAll()
        }
        announcement = run
        // Reports the current focus at once, so speech starts immediately if Pepper already has it.
        session.addFocusListener(announcementFocusListener)
    }

    private fun showFlyer(view: View) {
        val work = FeatureWork()
        viewerWork = work
        val scroll = view.findViewById<ScrollView>(R.id.infofeier_scroll)
        val pages = view.findViewById<LinearLayout>(R.id.infofeier_pages)
        // Keeps every page as tall as the viewport when that changes, e.g. after the system bars hide.
        scroll.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) scroll.post { fitPagesToViewport(scroll, pages) }
        }
        work.onCancel { clearPages(pages) }
        view.findViewById<View>(R.id.infofeier_viewer).doOnLayout { renderFlyer(view, work, it) }
    }

    private fun renderFlyer(view: View, work: FeatureWork, viewer: View) {
        if (!work.isActive) return
        // The window is never smaller than the viewer, even after the system bars have been hidden,
        // so pages rendered for it stay sharp; FIT_CENTER then fits them into the viewer.
        val window = viewer.rootView
        val width = window.width
        val height = window.height
        if (width <= 0 || height <= 0) {
            // Rendering into an empty window would leave a blurry page, so wait for a real size.
            viewer.doOnLayout { renderFlyer(view, work, it) }
            return
        }
        val appContext = requireContext().applicationContext
        val executor = Executors.newSingleThreadExecutor()
        try {
            work.track(executor.submit(Runnable {
                val rendered = try {
                    PdfPageRenderer.render(appContext, FLYER_ASSET_PATH, width, height)
                } catch (cancelled: InterruptedException) {
                    Log.d(TAG, "Flyer rendering was cancelled", cancelled)
                    return@Runnable
                } catch (error: Exception) {
                    Log.e(TAG, "The flyer could not be rendered", error)
                    emptyList<Bitmap>()
                } catch (error: OutOfMemoryError) {
                    Log.e(TAG, "Not enough memory to render the flyer", error)
                    emptyList<Bitmap>()
                }
                work.postDelayed { showPages(view, rendered) }
            }))
        } finally {
            // Lets the worker thread end after its single task instead of idling forever.
            executor.shutdown()
        }
    }

    private fun showPages(view: View, bitmaps: List<Bitmap>) {
        val status = view.findViewById<TextView>(R.id.infofeier_status)
        if (bitmaps.isEmpty()) {
            status.setText(R.string.infofeier_unavailable)
            return
        }
        status.isVisible = false
        val scroll = view.findViewById<ScrollView>(R.id.infofeier_scroll)
        val pages = view.findViewById<LinearLayout>(R.id.infofeier_pages)
        bitmaps.forEachIndexed { index, bitmap ->
            val page = ImageView(view.context).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription =
                    context.getString(R.string.infofeier_page_description, index + 1, bitmaps.size)
            }
            pages.addView(page, LinearLayout.LayoutParams(MATCH_PARENT, scroll.height))
        }
    }

    private fun fitPagesToViewport(scroll: View, pages: LinearLayout) {
        for (page in pages.children) {
            if (page.layoutParams.height != scroll.height) {
                page.updateLayoutParams { height = scroll.height }
            }
        }
    }

    private fun clearPages(pages: LinearLayout) {
        for (page in pages.children) (page as? ImageView)?.setImageDrawable(null)
        pages.removeAllViews()
    }

    private fun setFullscreen(enabled: Boolean) {
        val window = activity?.window ?: return
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    internal companion object {
        /** The flyer, loaded from the app's assets. */
        const val FLYER_ASSET_PATH = "infofeier/if_flyer.pdf"

        /** How long the flyer stays visible after the explanation has been spoken. */
        const val DISPLAY_MILLIS = 60_000L

        private const val TAG = "JahresabschlussfeierFragment"
    }
}
