package com.pdfreader.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pdfreader.renderer.PdfDocumentManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PdfState(
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val fileName: String = "",
    val error: String? = null,
    val extractedText: String? = null,
    val isExtractingText: Boolean = false,
    val isSharing: Boolean = false,
    val shareUri: Uri? = null,
    val shareError: String? = null
)

class PdfViewModel(application: Application) : AndroidViewModel(application) {

    private val docManager = PdfDocumentManager(application)

    private val _state = MutableStateFlow(PdfState())
    val state: StateFlow<PdfState> = _state.asStateFlow()

    private val _pageBitmap = MutableStateFlow<Bitmap?>(null)
    val pageBitmap: StateFlow<Bitmap?> = _pageBitmap.asStateFlow()

    private var lastViewportWidth = 0
    private var lastViewportHeight = 0
    private var openJob: Job? = null
    private var renderJob: Job? = null
    private var extractJob: Job? = null
    private var shareJob: Job? = null

    fun openDocument(uri: Uri) {
        openJob?.cancel()
        renderJob?.cancel()
        extractJob?.cancel()
        shareJob?.cancel()
        _pageBitmap.value = null

        openJob = viewModelScope.launch {
            _state.value = PdfState(isLoading = true)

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
            extractJob?.cancel()
            _state.value = s.copy(
                currentPage = page,
                extractedText = null,
                isExtractingText = false
            )
            renderCurrentPage()
        }
    }

    fun nextPage() = goToPage(_state.value.currentPage + 1)

    fun previousPage() = goToPage(_state.value.currentPage - 1)

    fun updateViewportSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (width == lastViewportWidth && height == lastViewportHeight) return
        lastViewportWidth = width
        lastViewportHeight = height
        if (_state.value.isLoaded) renderCurrentPage()
    }

    fun extractTextFromCurrentPage() {
        val s = _state.value
        if (!s.isLoaded || s.isExtractingText) return
        val targetPage = s.currentPage

        extractJob?.cancel()
        extractJob = viewModelScope.launch {
            _state.value = _state.value.copy(isExtractingText = true)
            docManager.extractText(targetPage)
                .onSuccess { text ->
                    if (_state.value.currentPage == targetPage) {
                        _state.value = _state.value.copy(
                            isExtractingText = false,
                            extractedText = text.trim()
                        )
                    }
                }
                .onFailure {
                    if (_state.value.currentPage == targetPage) {
                        _state.value = _state.value.copy(
                            isExtractingText = false,
                            extractedText = "(no se pudo extraer texto)"
                        )
                    }
                }
        }
    }

    fun clearExtractedText() {
        extractJob?.cancel()
        _state.value = _state.value.copy(
            isExtractingText = false,
            extractedText = null
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun shareCurrentDocument() {
        val s = _state.value
        if (!s.isLoaded || s.isSharing) return

        shareJob?.cancel()
        shareJob = viewModelScope.launch {
            _state.value = _state.value.copy(isSharing = true, shareError = null)
            docManager.createShareUri(s.fileName)
                .onSuccess { uri ->
                    _state.value = _state.value.copy(
                        isSharing = false,
                        shareUri = uri
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isSharing = false,
                        shareError = e.message ?: "No se pudo compartir el PDF"
                    )
                }
        }
    }

    fun clearShareUri() {
        _state.value = _state.value.copy(shareUri = null)
    }

    fun clearShareError() {
        _state.value = _state.value.copy(shareError = null)
    }

    private fun renderCurrentPage() {
        val s = _state.value
        if (!s.isLoaded || lastViewportWidth <= 0 || lastViewportHeight <= 0) return
        val targetPage = s.currentPage
        val width = lastViewportWidth
        val height = lastViewportHeight

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            docManager.renderPage(targetPage, width, height, qualityScale = 2f)
                .onSuccess { bitmap ->
                    if (_state.value.isLoaded && _state.value.currentPage == targetPage) {
                        _pageBitmap.value = bitmap
                    }
                }
        }
    }

    fun closeDocument() {
        openJob?.cancel()
        renderJob?.cancel()
        extractJob?.cancel()
        shareJob?.cancel()
        docManager.close()
        _pageBitmap.value = null
        _state.value = PdfState()
    }

    override fun onCleared() {
        super.onCleared()
        docManager.close()
    }
}
