# SnapSize – Photo & Signature Resizer (Android)

Native Android utility by **PeerLoom Labs** (`com.peerloomlabs.snapsize.app`) built with **Kotlin**, **Jetpack Compose**, and **Material 3** for resizing, cropping, paper-whitening, and compressing photographs and signatures to exact pixel dimensions and KB file-size limits — 100% offline.

- **Website**: https://leomoon85.github.io/snapsize/
- **Privacy Policy**: https://leomoon85.github.io/snapsize/privacy-policy.html
- **Support**: peerloomlabs@gmail.com

## Features Included (Production-Ready v1.0.0)

- **5-Screen Material 3 Flow**:
  1. **Home (`HomeScreen.kt`)**: Photo Resizer, Signature Resizer, Custom Pixel & KB Resize, tabbed Quick Presets, and a non-intrusive bottom AdMob banner (hidden when Pro is active).
  2. **Image Selection (`ImagePickerScreen.kt`)**: Android Photo Picker (`PickVisualMedia`) + Storage Access Framework (`OpenDocument`) with zero broad gallery permissions.
  3. **Editor (`EditorScreen.kt` + `InteractiveCropBox.kt`)**: Interactive touch crop box with corner handles, rule-of-thirds grid, 90° rotation, aspect-ratio lock, custom pixel width/height, optional Min KB & Max KB inputs, JPEG/PNG toggle, and Signature Paper Whitening (`Original`, `Light`, `Clean White`, `High Contrast`).
  4. **Preview & Validation (`PreviewScreen.kt`)**: Decodes the actual compressed bytes for true-to-life preview, validates exact dimensions & byte-level KB limits, and provides **Save to Gallery** (`Pictures/SnapSize`), **Save As...**, **Share** (`FileProvider`), and **Edit Again**.
  5. **Settings (`SettingsScreen.kt`)**: SnapSize Pro (`snapsize_pro`) upgrade & restore, System/Light/Dark theme, default Max KB preferences, signature auto-whiten toggle, min-KB range padding toggle, online Privacy Policy, Contact Support (`peerloomlabs@gmail.com`), and Rate on Google Play.
- **Iterative Offline Image Engine (`app/src/main/java/com/peerloomlabs/snapsize/app/image/`)**:
  - `ImageLoader.kt`, `ImageCropper.kt`, `ImageResizer.kt`, `ImageCompressor.kt`, `ImageFileSaver.kt` — verified by Robolectric unit tests (`ImageProcessingTest.kt`).
- **Monetisation (`app/src/main/java/com/peerloomlabs/snapsize/app/monetization/`)**:
  - `AdsManager.kt`: Google AdMob banner on `HomeScreen` only (auto-uses Google Test IDs in debug; configurable via `admob.properties` for release).
  - `BillingManager.kt`: Google Play Billing v7 one-time purchase (`snapsize_pro`) with automatic purchase acknowledgement and entitlement restoration.
- **Play Store Launch Assets (`store-assets/` & `docs/`)**:
  - `store-assets/app-icon-512x512.png` (`512×512`)
  - `store-assets/feature-graphic-1024x500.png` (`1024×500`)
  - `store-assets/screenshot-1-home.png` .. `screenshot-4-validation.png` (`1080×1920`)
  - `store-assets/PLAY_STORE_LAUNCH_GUIDE.md` (copy-paste listing copy, Data Safety answers, signing & 14-day closed test guide)
  - `docs/index.html` & `docs/privacy-policy.html` (ready for GitHub Pages)

## Build & Test Commands

```powershell
# Debug APK + Unit Tests
.\gradlew.bat assembleDebug testDebugUnitTest

# Release App Bundle (.aab) — configure keystore.properties & admob.properties first
.\gradlew.bat bundleRelease
```

See [store-assets/PLAY_STORE_LAUNCH_GUIDE.md](store-assets/PLAY_STORE_LAUNCH_GUIDE.md) for complete release signing, AdMob, Play Billing, and Play Console submission instructions.
