package com.pdfreader.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PdfDocumentManager(private val context: Context) {

    private var renderer: PdfRenderer? = null
    private var fd: ParcelFileDescriptor? = null
    private var pdfBoxDoc: PDDocument? = null

    val pageCount: Int
        get() = renderer?.pageCount ?: 0

    private var currentUri: Uri? = null

    suspend fun open(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            close()
            currentUri = uri
            fd = context.contentResolver.openFileDescriptor(uri, "r")
            renderer = fd?.let { PdfRenderer(it) }
            renderer?.pageCount ?: 0
        }
    }

    suspend fun renderPage(
        pageIndex: Int,
        width: Int,
        height: Int,
        qualityScale: Float = 1f
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val r = renderer ?: throw IllegalStateException("No document open")
            val page = r.openPage(pageIndex)
            val pageW = page.width.toFloat()
            val pageH = page.height.toFloat()
            val targetW = width * qualityScale
            val targetH = height * qualityScale
            val scale = minOf(targetW / pageW, targetH / pageH)
            val bmpW = (pageW * scale).toInt().coerceAtLeast(1)
            val bmpH = (pageH * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            bitmap
        }
    }

    suspend fun extractText(pageIndex: Int): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (pdfBoxDoc == null) {
                val uri = currentUri ?: throw IllegalStateException("No document open")
                val inputStream = context.contentResolver.openInputStream(uri)
                pdfBoxDoc = PDDocument.load(inputStream)
            }
            val stripper = PDFTextStripper()
            stripper.startPage = pageIndex + 1
            stripper.endPage = pageIndex + 1
            stripper.getText(pdfBoxDoc)
        }
    }

    fun close() {
        renderer?.close()
        renderer = null
        fd?.close()
        fd = null
        pdfBoxDoc?.close()
        pdfBoxDoc = null
        currentUri = null
    }
}
