package com.pdfreader.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pdfreader.renderer.PdfDocumentManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PdfState(
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val fileName: String = "",
    val error: String? = null,
    val extractedText: String? = null,
    val isExtractingText: Boolean = false
)

class PdfViewModel(application: Application) : AndroidViewModel(application) {

    private val docManager = PdfDocumentManager(application)

    private val _state = MutableStateFlow(PdfState())
    val state: StateFlow<PdfState> = _state.asStateFlow()

    private val _pageBitmap = MutableStateFlow<Bitmap?>(null)
    val pageBitmap: StateFlow<Bitmap?> = _pageBitmap.asStateFlow()

    private var lastViewportWidth = 0
    private var lastViewportHeight = 0

    fun openDocument(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)

            val name = runCatching {
                DocumentFile.fromSingleUri(getApplication(), uri)?.name ?: "PDF"
            }.getOrDefault("PDF")

            docManager.open(uri)
                .onSuccess { pages ->
                    _state.value = _state.value.copy(
                        isLoaded = true,
                        isLoading = false,
                        pageCount = pages,
                        currentPage = 0,
                        fileName = name
                    )
                    renderCurrentPage()
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = e.message ?: "Error al abrir el PDF"
                    )
                }
        }
    }

    fun goToPage(page: Int) {
        val s = _state.value
        if (page in 0 until s.pageCount && page != s.currentPage) {
            _state.value = s.copy(currentPage = page, extractedText = null)
            renderCurrentPage()
        }
    }

    fun nextPage() = goToPage(_state.value.currentPage + 1)

    fun previousPage() = goToPage(_state.value.currentPage - 1)

    fun updateViewportSize(width: Int, height: Int) {
        lastViewportWidth = width
        lastViewportHeight = height
        if (_state.value.isLoaded) renderCurrentPage()
    }

    fun extractTextFromCurrentPage() {
        val s = _state.value
        if (!s.isLoaded || s.isExtractingText) return

        viewModelScope.launch {
            _state.value = s.copy(isExtractingText = true)
            docManager.extractText(s.currentPage)
                .onSuccess { text ->
                    _state.value = _state.value.copy(
                        isExtractingText = false,
                        extractedText = text.trim()
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        isExtractingText = false,
                        extractedText = "(no se pudo extraer texto)"
                    )
                }
        }
    }

    fun clearExtractedText() {
        _state.value = _state.value.copy(extractedText = null)
    }

    private fun renderCurrentPage() {
        val s = _state.value
        if (!s.isLoaded || lastViewportWidth <= 0 || lastViewportHeight <= 0) return

        viewModelScope.launch {
            docManager.renderPage(s.currentPage, lastViewportWidth, lastViewportHeight, qualityScale = 2f)
                .onSuccess { _pageBitmap.value = it }
        }
    }

    fun closeDocument() {
        docManager.close()
        _pageBitmap.value = null
        _state.value = PdfState()
    }

    override fun onCleared() {
        super.onCleared()
        docManager.close()
    }
}
