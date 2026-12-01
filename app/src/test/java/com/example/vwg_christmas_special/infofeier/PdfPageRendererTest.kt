package com.example.vwg_christmas_special.infofeier

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PdfPageRendererTest {
    @Test
    fun landscapeFlyerFillsTheHeightOfAWiderViewportWithBarsAtTheSides() {
        assertEquals(PageSize(1132, 800), PdfPageRenderer.fitInside(842, 595, 1280, 800))
    }

    @Test
    fun landscapeFlyerFillsTheWidthOfATallerViewportWithBarsAboveAndBelow() {
        assertEquals(PageSize(800, 565), PdfPageRenderer.fitInside(842, 595, 800, 1280))
    }

    @Test
    fun portraitPageIsFittedInsideALandscapeViewport() {
        assertEquals(PageSize(565, 800), PdfPageRenderer.fitInside(595, 842, 1280, 800))
    }

    @Test
    fun smallPagesAreScaledUpToTheViewport() {
        assertEquals(PageSize(200, 400), PdfPageRenderer.fitInside(100, 200, 400, 400))
    }

    @Test
    fun aspectRatioIsPreservedAndTheViewportIsNeverExceeded() {
        val viewports = listOf(1280 to 800, 1280 to 704, 1920 to 1080, 800 to 1280, 480 to 320, 333 to 777)
        for ((maxWidth, maxHeight) in viewports) {
            val size = PdfPageRenderer.fitInside(842, 595, maxWidth, maxHeight)
            assertTrue("$size exceeds ${maxWidth}x$maxHeight", size.width <= maxWidth && size.height <= maxHeight)
            assertTrue(
                "$size is stretched in ${maxWidth}x$maxHeight",
                abs(size.width.toDouble() / size.height - 842.0 / 595.0) < 0.01,
            )
            assertTrue(
                "$size does not fill ${maxWidth}x$maxHeight in either direction",
                size.width == maxWidth || size.height == maxHeight,
            )
        }
    }

    @Test
    fun anEmptyViewportStillYieldsARenderableBitmapSize() {
        assertEquals(PageSize(1, 1), PdfPageRenderer.fitInside(842, 595, 0, 0))
        assertEquals(PageSize(1, 1), PdfPageRenderer.fitInside(842, 595, -5, 800))
    }

    @Test
    fun anInvalidPageSizeIsRejected() {
        for ((width, height) in listOf(0 to 595, 842 to 0, -1 to -1)) {
            try {
                PdfPageRenderer.fitInside(width, height, 1280, 800)
                fail("A page of ${width}x$height must be rejected")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }
}
