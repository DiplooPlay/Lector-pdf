# LectorPdf

Minimalist PDF reader for Android built with Kotlin and Jetpack Compose. Uses Android's native `PdfRenderer` for rendering — no third-party PDF rendering libraries.

## Features

- **Native PDF rendering** via `android.graphics.pdf.PdfRenderer`
- **Pinch to zoom** and **pan** with inertia-free 1:1 tracking
- **Double-tap** to toggle between fit-to-screen and 2x zoom
- **Zoom percentage indicator** in the bottom bar
- **Dark mode** with color inversion (ideal for reading at night)
- **Text extraction** per page using PDFBox (selectable/copyable via bottom sheet)
- **Open PDFs from WhatsApp** and other apps via `ACTION_VIEW` intent filter
- **Page navigation** with previous/next buttons

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose (BOM 2024.12.01) + Material 3 |
| PDF Rendering | `android.graphics.pdf.PdfRenderer` (Android API 21+) |
| Text Extraction | Apache PDFBox Android (`com.tom-roush:pdfbox-android:2.0.27.0`) |
| Architecture | MVVM (AndroidViewModel + StateFlow) |
| Min SDK | 31 (Android 12) |
| Target SDK | 35 |
| Build | AGP 8.8.0, Gradle 8.10.2, R8 minification |

## Build Requirements

- JDK 17+ (tested with JDK 21)
- Android SDK (platform 35, build-tools 35+)
- Android project environment variable `ANDROID_HOME` pointing to your SDK

## Building

```bash
# Clone
git clone <repo-url>
cd LectorPdf

# Build release APK
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease
```

The signed APK will be at `app/build/outputs/apk/release/app-release.apk`.

### Signing

The release build uses the Android debug keystore (`~/.android/debug.keystore`) by default. For distribution, replace the `signingConfigs` block in `app/build.gradle.kts` with your own keystore.

## Installation

```bash
# Install via ADB
adb install -r app/build/outputs/apk/release/app-release.apk

# Or transfer the APK to your device and open it
```

## Usage

1. **Open a PDF**: Tap the file picker button or open a PDF from any app (WhatsApp, file manager, etc.) and select LectorPdf.
2. **Navigate pages**: Use the `<` and `>` buttons at the bottom.
3. **Zoom**: Pinch with two fingers. The zoom percentage is shown in the bottom bar.
4. **Pan**: Drag with one finger when zoomed in.
5. **Double-tap**: Toggle between fit-to-screen and 2x zoom.
6. **Dark mode**: Tap the sun/moon icon in the top bar.
7. **Extract text**: Tap the text icon to extract and copy the current page's text.

## Project Structure

```
app/src/main/java/com/pdfreader/
├── MainActivity.kt          # Entry point, intent handling for ACTION_VIEW
├── PdfApplication.kt        # Application class (PDFBox initialization)
├── renderer/
│   └── PdfDocumentManager.kt # PdfRenderer + PDFBox wrapper
├── ui/
│   ├── screens/
│   │   ├── MainScreen.kt     # File picker screen
│   │   └── PdfViewerScreen.kt# PDF viewer with zoom/pan/dark mode
│   └── theme/
│       └── Theme.kt          # Material 3 theme
└── viewmodel/
    └── PdfViewModel.kt       # State management, page navigation, text extraction
```

## License

This project is provided as-is. You are free to use, modify, and distribute it.
