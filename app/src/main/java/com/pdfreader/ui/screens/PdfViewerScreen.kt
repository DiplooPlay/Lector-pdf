package com.pdfreader.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pdfreader.viewmodel.PdfState

private val INVERT_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    state: PdfState,
    isDarkTheme: Boolean,
    pageBitmap: Bitmap?,
    onBack: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onViewportSizeChanged: (width: Int, height: Int) -> Unit,
    onExtractText: () -> Unit,
    onDismissText: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val bgColor = if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFF5F5F5)
    val surfaceColor = if (isDarkTheme) Color(0xFF2D2D2D) else Color.White
    val textColor = if (isDarkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val colorFilter = if (isDarkTheme) androidx.compose.ui.graphics.ColorFilter.colorMatrix(INVERT_MATRIX) else null

    val textSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current

    val fitSize = remember(viewportSize, pageBitmap) {
        if (viewportSize == IntSize.Zero || pageBitmap == null) IntSize.Zero
        else {
            val bw = pageBitmap.width.toFloat()
            val bh = pageBitmap.height.toFloat()
            val s = minOf(viewportSize.width / bw, viewportSize.height / bh)
            IntSize((bw * s).toInt(), (bh * s).toInt())
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = newScale
        offsetX += panChange.x
        offsetY += panChange.y
        if (viewportSize != IntSize.Zero && fitSize != IntSize.Zero) {
            val maxX = ((fitSize.width * scale) - viewportSize.width).coerceAtLeast(0f) / 2f
            val maxY = ((fitSize.height * scale) - viewportSize.height).coerceAtLeast(0f) / 2f
            offsetX = offsetX.coerceIn(-maxX, maxX)
            offsetY = offsetY.coerceIn(-maxY, maxY)
        }
    }

    Column(modifier = modifier.fillMaxSize().background(bgColor)) {
        TopAppBar(
            title = {
                Text(
                    text = state.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = textColor
                )
            },
            navigationIcon = {
                IconButton(onClick = {
                    scale = 1f; offsetX = 0f; offsetY = 0f; onBack()
                }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás", tint = textColor)
                }
            },
            actions = {
                IconButton(onClick = onShare, enabled = !state.isSharing) {
                    Icon(Icons.Outlined.Share, contentDescription = "Compartir PDF", tint = textColor)
                }
                IconButton(onClick = onExtractText) {
                    Icon(Icons.Outlined.TextSnippet, contentDescription = "Extraer texto", tint = textColor)
                }
                IconButton(onClick = onToggleDarkMode) {
                    Icon(
                        if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (isDarkTheme) "Modo claro" else "Modo oscuro",
                        tint = textColor
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (isDarkTheme) Color(0xFF2D2D2D) else MaterialTheme.colorScheme.surface
            )
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(bgColor)
                .clipToBounds()
                .onSizeChanged {
                    viewportSize = it
                    onViewportSizeChanged(it.width, it.height)
                }
                .transformable(state = transformState)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            val targetScale = if (scale < 1.5f) 2f else 1f
                            scale = targetScale
                            if (targetScale == 1f) {
                                offsetX = 0f
                                offsetY = 0f
                            }
                            if (viewportSize != IntSize.Zero && fitSize != IntSize.Zero) {
                                val maxX = ((fitSize.width * scale) - viewportSize.width).coerceAtLeast(0f) / 2f
                                val maxY = ((fitSize.height * scale) - viewportSize.height).coerceAtLeast(0f) / 2f
                                offsetX = offsetX.coerceIn(-maxX, maxX)
                                offsetY = offsetY.coerceIn(-maxY, maxY)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(color = if (isDarkTheme) Color.White else MaterialTheme.colorScheme.primary)
            } else if (pageBitmap != null) {
                Image(
                    bitmap = pageBitmap.asImageBitmap(),
                    contentDescription = "Página ${state.currentPage + 1}",
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = surfaceColor,
                contentColor = textColor
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scale = 1f; offsetX = 0f; offsetY = 0f; onPreviousPage() },
                    enabled = state.currentPage > 0
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Anterior")
                }

                Text(
                    text = "${(scale * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(60.dp),
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "${state.currentPage + 1} / ${state.pageCount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = { scale = 1f; offsetX = 0f; offsetY = 0f; onNextPage() },
                    enabled = state.currentPage < state.pageCount - 1
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Siguiente")
                }
            }
        }
    }

    if (state.isExtractingText || state.extractedText != null) {
        ModalBottomSheet(
            onDismissRequest = onDismissText,
            sheetState = textSheetState,
            containerColor = surfaceColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Texto de la página ${state.currentPage + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        modifier = Modifier.weight(1f)
                    )
                    if (!state.isExtractingText && !state.extractedText.isNullOrEmpty()) {
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(state.extractedText))
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copiar texto",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (state.isExtractingText) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val displayText = state.extractedText.orEmpty()
                        .ifEmpty { "(sin texto extraíble en esta página)" }
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = displayText,
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}
