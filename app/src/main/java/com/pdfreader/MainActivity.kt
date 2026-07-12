package com.pdfreader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pdfreader.ui.screens.MainScreen
import com.pdfreader.ui.screens.PdfViewerScreen
import com.pdfreader.ui.theme.LectorPdfTheme
import com.pdfreader.viewmodel.PdfViewModel

class MainActivity : ComponentActivity() {

    private var pendingUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            val viewModel: PdfViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val pageBitmap by viewModel.pageBitmap.collectAsState()
            var isDarkTheme by remember { mutableStateOf(false) }

            if (pendingUri != null && !state.isLoaded) {
                viewModel.openDocument(pendingUri!!)
                pendingUri = null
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
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    MainScreen(
                        onFileSelected = viewModel::openDocument,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            pendingUri = intent.data
        }
    }
}
