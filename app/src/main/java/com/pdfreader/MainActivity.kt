package com.pdfreader

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pdfreader.ui.screens.MainScreen
import com.pdfreader.ui.screens.PdfViewerScreen
import com.pdfreader.ui.theme.LectorPdfTheme
import com.pdfreader.viewmodel.PdfViewModel

class MainActivity : ComponentActivity() {

    private var pendingUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIntent(intent)
        }

        setContent {
            val viewModel: PdfViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val pageBitmap by viewModel.pageBitmap.collectAsState()
            var isDarkTheme by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(pendingUri) {
                pendingUri?.let { uri ->
                    viewModel.openDocument(uri)
                    pendingUri = null
                }
            }

            LaunchedEffect(state.shareUri) {
                state.shareUri?.let { uri ->
                    sharePdf(uri, state.fileName)
                    viewModel.clearShareUri()
                }
            }

            LaunchedEffect(state.shareError) {
                state.shareError?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    viewModel.clearShareError()
                }
            }

            LectorPdfTheme(darkTheme = isDarkTheme) {
                if (state.isLoaded) {
                    PdfViewerScreen(
                        state = state,
                        isDarkTheme = isDarkTheme,
                        pageBitmap = pageBitmap,
                        onBack = viewModel::closeDocument,
                        onPreviousPage = viewModel::previousPage,
                        onNextPage = viewModel::nextPage,
                        onToggleDarkMode = { isDarkTheme = !isDarkTheme },
                        onViewportSizeChanged = viewModel::updateViewportSize,
                        onExtractText = viewModel::extractTextFromCurrentPage,
                        onDismissText = viewModel::clearExtractedText,
                        onShare = viewModel::shareCurrentDocument,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    MainScreen(
                        isLoading = state.isLoading,
                        error = state.error,
                        onDismissError = viewModel::clearError,
                        onFileSelected = viewModel::openDocument,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            pendingUri = intent.data
        }
    }

    private fun sharePdf(uri: Uri, fileName: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newUri(contentResolver, fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(shareIntent, "Compartir PDF"))
        }.onFailure {
            Toast.makeText(this, "No hay aplicación disponible para compartir", Toast.LENGTH_SHORT).show()
        }
    }
}
