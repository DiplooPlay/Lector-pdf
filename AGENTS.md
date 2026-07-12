# LectorPdf — Project State

## Goal
Minimalist PDF reader for Android using Kotlin + Jetpack Compose + native PdfRenderer.

## Constraints
- Min SDK 31, Target SDK 35
- No third-party PDF rendering libraries (uses `android.graphics.pdf.PdfRenderer`)
- R8 minification enabled in release
- Debug keystore used for signing

## Features Implemented
- Open PDFs from file picker and WhatsApp (`ACTION_VIEW` intent filter)
- Page navigation (prev/next)
- Pinch-to-zoom + pan with `rememberTransformableState` + `transformable`
- Double-tap to toggle between 1x (fit-to-screen) and 2x zoom
- Zoom percentage indicator in bottom bar
- Dark mode (color inversion via ColorMatrix)
- Text extraction per page (PDFBox) in a ModalBottomSheet with selection
- Rendering at 2x viewport quality with correct page aspect ratio

## Architecture

```
MainActivity.kt              → Entry point, handles ACTION_VIEW intent
PdfViewModel.kt              → State (StateFlow), page nav, render trigger
PdfDocumentManager.kt        → PdfRenderer wrapper + PDFBox for text
PdfViewerScreen.kt           → Zoom/pan/dark mode UI
MainScreen.kt                → File picker
```

## Critical Implementation Details

### Gesture Handling (PdfViewerScreen.kt)
- `transformable` is on the **outer Box** (viewport container)
- `graphicsLayer` is on the **Image** (inner)
- This order is essential: `transformable` must be outside `graphicsLayer` so `panChange` deltas arrive in screen pixels (not divided by scale)
- Clamping uses `fitSize` (actual rendered image size after `ContentScale.Fit`), not viewport size:
  ```
  maxX = ((fitSize.width * scale) - viewportWidth) / 2
  maxY = ((fitSize.height * scale) - viewportHeight) / 2
  ```
- Double-tap gesture uses `detectTapGestures(onDoubleTap = ...)` on the same Box as `transformable`

### Rendering (PdfDocumentManager.kt)
- `renderPage()` calculates uniform scale using `minOf(targetW/pageW, targetH/pageH)` to preserve PDF aspect ratio
- Bitmap dimensions: `pageDim * scale * qualityScale` (qualityScale=2f for retina quality)
- `PdfRenderer.Page.render()` with null transform fills the bitmap; since bitmap aspect ratio matches page, no distortion

### Known Issues
- No fling/inertia on pan (user requested, not implemented yet)
- No text highlighting/annotation (user said "leave for later")
- Zoom resets to center on double-tap, not centered on the tap point

## Build
```bash
export JAVA_HOME=~/.local/java/jdk-21.0.11+10
export ANDROID_HOME=~/Android
./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Device
Xiaomi M2003J3SC (1080×2340, density ~2.75, Android 12, MIUI).

## Dependencies
- Compose BOM 2024.12.01 (UI 1.7.6)
- AGP 8.8.0, Kotlin 2.0.21
- PDFBox Android 2.0.27.0
- No third-party PDF viewer libraries
