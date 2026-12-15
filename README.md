# SnapSize – Photo & Signature Resizer (Android MVP)

Native Android utility built with **Kotlin**, **Jetpack Compose**, and **Material 3** (`com.snapsize.app`) for resizing, cropping, whitening, and compressing photographs and signatures to exact pixel dimensions and KB file-size limits — 100% offline.

## Features Included (Version 1 MVP — Milestones 1–8)

- **5-Screen Material 3 Flow**:
  1. **Home (`HomeScreen.kt`)**: Quick entry cards for **Photo Resizer**, **Signature Resizer**, **Custom Pixel & KB Resize**, and tabbed **Quick Presets**.
  2. **Image Selection (`ImagePickerScreen.kt`)**: Privacy-first **Android Photo Picker** (`PickVisualMedia`) + **Browse Files / Downloads** (`OpenDocument`) with zero broad gallery permissions.
  3. **Editor (`EditorScreen.kt` + `InteractiveCropBox.kt`)**: Touch crop box with corner handles, rule-of-thirds grid, 90° rotation, aspect-ratio lock, custom pixel width/height, optional Min KB & Max KB inputs, JPEG/PNG toggle, and Signature Paper Whitening levels (`Original`, `Light`, `Clean White`, `High Contrast`).
  4. **Preview & Validation (`PreviewScreen.kt`)**: Decodes the actual compressed output bytes for true-to-life preview, validates exact pixel dimensions and byte-level KB limits, and provides **Save to Gallery** (`Pictures/SnapSize`), **Save As...**, **Share** (`FileProvider`), and **Edit Again**.
  5. **Settings (`SettingsScreen.kt`)**: DataStore-backed Light/Dark/System theme, default Photo & Signature Max KB limits, auto-whiten toggle, minimum-KB range padding toggle, Privacy Promise, and Disclaimer.
- **Iterative Image Engine (`app/src/main/java/com/snapsize/app/image/`)**:
  - `ImageLoader.kt`: Bounds-first inspection, power-of-two `inSampleSize` downsampling for high-MP camera photos, EXIF rotation/flip correction, and alpha-to-white flattening.
  - `ImageCropper.kt`: Normalized `[0..1]` cropping, target-aspect auto-centering, and 90° rotation.
  - `ImageResizer.kt`: Multi-step progressive downscaling for sharp small outputs + smooth paper-whitening contrast curve for photographed signatures.
  - `ImageCompressor.kt`: Binary-search JPEG quality solver (`1..100`) to maximize quality within `maxSizeKb`, plus compliant JPEG `COM` (`0xFFFE`) segment padding when an exam portal enforces a strict minimum KB (e.g., `20–50 KB`).
  - `ImageFileSaver.kt`: Scoped `MediaStore` saving (`Pictures/SnapSize/SnapSize_Photo_001.jpg`), SAF document saving, and cache-cleaned `FileProvider` sharing.

## Opening & Running in Android Studio

1. Open **Android Studio** -> **Open** -> select `c:\projectz\snapsize`.
2. Let Gradle sync finish (uses JDK 17 and Android SDK 35).
3. Select an Android Emulator or physical USB/Wi-Fi debugging phone and click **Run ('app')**.

## Command-Line Build & Unit Tests

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

## Next Milestones (When Ready for Launch)

- **Milestone 9 (Monetisation)**: Add Google AdMob banner unit on `HomeScreen` (using test IDs during development) and Google Play Billing one-time product `snapsize_pro` (`₹99`).
- **Milestone 10 (Play Store Release)**: Replace `com.snapsize.app` if desired before first upload, generate a upload keystore for `bundleRelease` (`.aab`), publish your Privacy Policy on GitHub Pages, and run the 14-day / 12-tester Google Play closed test.
