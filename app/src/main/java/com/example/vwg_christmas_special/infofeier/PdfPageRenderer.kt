package com.example.vwg_christmas_special.infofeier

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.annotation.WorkerThread
import androidx.core.graphics.createBitmap
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/** Pixel size of a rendered page. */
internal data class PageSize(val width: Int, val height: Int)

/**
 * Renders a bundled PDF with the platform [PdfRenderer] (API 21+): no PDF library and no external
 * PDF application are needed, and the app size does not change.
 */
internal object PdfPageRenderer {
    private const val CACHE_DIRECTORY = "infofeier"

    /**
     * Scales a page to the largest size that fits inside [maxWidth] x [maxHeight] with its aspect
     * ratio preserved, so the page is letterboxed rather than stretched.
     */
    fun fitInside(pageWidth: Int, pageHeight: Int, maxWidth: Int, maxHeight: Int): PageSize {
        require(pageWidth > 0 && pageHeight > 0) { "Invalid page size ${pageWidth}x$pageHeight" }
        val scale = min(maxWidth.toFloat() / pageWidth, maxHeight.toFloat() / pageHeight)
        return PageSize(
            (pageWidth * scale).roundToInt().coerceAtLeast(1),
            (pageHeight * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /**
     * Renders every page of the asset [assetPath], each scaled by [fitInside]. Blocking: call it
     * from a worker thread. It stops with [InterruptedException] once the thread is interrupted.
     *
     * [PdfRenderer] needs a seekable file, which a compressed asset is not, and it is not
     * thread-safe. The asset is therefore copied to a private temporary file that only this call
     * uses. Descriptor, renderer and file are released before returning, also on failure, so only
     * the returned bitmaps outlive the call.
     */
    @WorkerThread
    fun render(context: Context, assetPath: String, maxWidth: Int, maxHeight: Int): List<Bitmap> {
        val directory = File(context.cacheDir, CACHE_DIRECTORY).apply { mkdirs() }
        val file = File.createTempFile("flyer", ".pdf", directory)
        try {
            context.assets.open(assetPath).use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    List(renderer.pageCount) { index ->
                        if (Thread.currentThread().isInterrupted) {
                            throw InterruptedException("PDF rendering was cancelled")
                        }
                        renderPage(renderer, index, maxWidth, maxHeight)
                    }
                }
            }
        } finally {
            file.delete()
        }
    }

    private fun renderPage(renderer: PdfRenderer, index: Int, maxWidth: Int, maxHeight: Int): Bitmap =
        renderer.openPage(index).use { page ->
            val size = fitInside(page.width, page.height, maxWidth, maxHeight)
            // The bitmap has the page's aspect ratio, so rendering without a transform does not distort it.
            createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
}
