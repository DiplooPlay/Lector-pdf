package com.pdfreader.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class PdfDocumentManager(private val context: Context) {

    private val lock = Any()
    private var renderer: PdfRenderer? = null
    private var fd: ParcelFileDescriptor? = null
    private var pdfBoxDoc: PDDocument? = null
    private var currentUri: Uri? = null

    val pageCount: Int
        get() = synchronized(lock) { renderer?.pageCount ?: 0 }

    suspend fun open(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        runCatching {
            synchronized(lock) {
                closeLocked()
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException("Could not open file descriptor")
                try {
                    val pdfRenderer = PdfRenderer(descriptor)
                    fd = descriptor
                    renderer = pdfRenderer
                    currentUri = uri
                    pdfRenderer.pageCount
                } catch (t: Throwable) {
                    runCatching { descriptor.close() }
                    throw t
                }
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun renderPage(
        pageIndex: Int,
        width: Int,
        height: Int,
        qualityScale: Float = 1f
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        runCatching {
            synchronized(lock) {
                val r = renderer ?: throw IllegalStateException("No document open")
                r.openPage(pageIndex).use { page ->
                    val pageW = page.width.toFloat()
                    val pageH = page.height.toFloat()
                    val targetW = width * qualityScale
                    val targetH = height * qualityScale
                    val scale = minOf(targetW / pageW, targetH / pageH)
                    val bmpW = (pageW * scale).toInt().coerceAtLeast(1)
                    val bmpH = (pageH * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun extractText(pageIndex: Int): Result<String> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        runCatching {
            synchronized(lock) {
                if (pdfBoxDoc == null) {
                    val uri = currentUri ?: throw IllegalStateException("No document open")
                    val inputStream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open input stream")
                    pdfBoxDoc = inputStream.use { PDDocument.load(it) }
                }
                val stripper = PDFTextStripper().apply {
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                }
                stripper.getText(pdfBoxDoc)
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    fun close() {
        synchronized(lock) {
            closeLocked()
        }
    }

    private fun closeLocked() {
        runCatching { renderer?.close() }
        renderer = null
        runCatching { fd?.close() }
        fd = null
        runCatching { pdfBoxDoc?.close() }
        pdfBoxDoc = null
        currentUri = null
    }
}
