# SnapSize – Google Play Store Launch Kit (PeerLoom Labs)

- **App Name**: `SnapSize – Photo & Signature Resizer`
- **Package Name (`applicationId`)**: `com.peerloomlabs.snapsize.app`
- **Developer Name**: `PeerLoom Labs`
- **Support Email**: `peerloomlabs@gmail.com`
- **Privacy Policy URL**: `https://leomoon85.github.io/snapsize/privacy-policy.html`
- **Website URL**: `https://leomoon85.github.io/snapsize/`

---

## 1. Activate Your Free Privacy Policy on GitHub Pages (2 Minutes)

1. Open your repository on GitHub: `https://github.com/leomoon85/snapsize`
2. Go to **Settings** -> **Pages** (left sidebar).
3. Under **Build and deployment**:
   - **Source**: `Deploy from a branch`
   - **Branch**: `main`
   - **Folder**: `/docs`
4. Click **Save**. Within 1–2 minutes, both URLs go live:
   - Landing page: `https://leomoon85.github.io/snapsize/`
   - Privacy Policy (paste into Play Console): `https://leomoon85.github.io/snapsize/privacy-policy.html`

---

## 2. Copy-Paste Store Listing Text

### App Name (36 / 30–50 chars — Google Play limit is 30 chars for Title!)
> **Important Google Play limit**: Google Play allows a maximum of **30 characters** for the App Name!
> - Recommended 30-char Title: `SnapSize: Photo & Sign Resizer` *(30 characters exact)*
> - Alternative: `SnapSize – Photo Size Reducer` *(29 characters)*

### Short Description (78 / 80 characters)
```text
Resize, crop and compress photos and signatures to exact KB and pixel sizes.
```

### Full Description
```text
Need to resize a passport photo or signature for an online application?

SnapSize makes it easy to resize, crop and compress images directly on your Android device — 100% offline.

FEATURES
• Resize images to exact custom pixel dimensions (e.g., 200×230 px, 413×531 px, 140×60 px).
• Compress photos and signatures to a required KB limit or range (e.g., 20–50 KB, 10–20 KB).
• Interactive touch crop tool with corner handles, 90° rotation, and aspect-ratio lock.
• Dedicated Photo and Signature resizing modes with paper whitening to brighten dull shadows.
• Ready-to-use reference presets for common exam, passport, and application formats.
• Live output validation preview showing exact dimensions, actual file size in KB, and JPEG quality before you save.
• Save to Gallery (Pictures/SnapSize), Save As to any folder, or Share directly.
• Offline on-device image processing — no internet needed for editing.

WHY SNAPSIZE?
• Clean, simple, clutter-free Material 3 interface.
• No account or compulsory registration.
• Uses Android's secure Photo Picker — no broad gallery permissions required.
• Your photos and signatures stay on your device and are never uploaded to any server.
• Original photos are never overwritten.

Always verify the current photo and signature requirements of your official application notification before submitting your files.

SnapSize is an independent image utility developed by PeerLoom Labs and is not affiliated with any government department or examination authority.
```

---

## 3. Ready-to-Upload Store Graphic Assets (`store-assets/`)

All assets in `store-assets/` are exported at exact Google Play Console dimensions:

| Play Console Field | File | Exact Dimensions |
|---|---|---|
| App icon | `store-assets/app-icon-512x512.png` | `512 × 512 px` PNG |
| Feature graphic | `store-assets/feature-graphic-1024x500.png` | `1024 × 500 px` PNG |
| Phone screenshot 1 (Home) | `store-assets/screenshot-1-home.png` | `1080 × 1920 px` PNG |
| Phone screenshot 2 (Crop & Resize) | `store-assets/screenshot-2-crop-resize.png` | `1080 × 1920 px` PNG |
| Phone screenshot 3 (Signature Mode) | `store-assets/screenshot-3-signature.png` | `1080 × 1920 px` PNG |
| Phone screenshot 4 (Validation & Save) | `store-assets/screenshot-4-validation.png` | `1080 × 1920 px` PNG |

---

## 4. Release Signing & Live AdMob Setup (Before Uploading `.aab`)

### A. Generate Your Upload Keystore (Run Once — Keep Safe & Backed Up!)
```powershell
keytool -genkey -v -keystore snapsize-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias snapsize_upload
```
Copy `keystore.properties.example` to `keystore.properties` (gitignored) and enter your chosen passwords.

### B. Configure Your Live AdMob IDs
1. Create an app in [Google AdMob](https://admob.google.com/) for `com.peerloomlabs.snapsize.app`.
2. Create one **Banner** ad unit (named `Home Banner`).
3. Copy `admob.properties.example` to `admob.properties` (gitignored) and paste your real `ADMOB_APP_ID` and `ADMOB_BANNER_UNIT_ID`.
   *(Note: Debug builds ALWAYS use Google's official Test Ad IDs automatically so you never risk invalid clicks.)*

### C. Build Signed Release App Bundle (`.aab`)
```powershell
.\gradlew.bat bundleRelease
```
Upload `app\build\outputs\bundle\release\app-release.aab` to Google Play Console!

---

## 5. Google Play Console Declarations Checklist

### In-App Product (`snapsize_pro`)
- Play Console -> **Monetize with Play** -> **Products** -> **One-time products** -> **Create product**
- **Product ID**: `snapsize_pro`
- **Name**: `SnapSize Pro (Remove Ads)`
- **Description**: `One-time purchase to permanently remove all advertisements in SnapSize.`
- **Price**: `₹99` (India) / equivalent local pricing -> **Activate**.

### Ads Declaration
- **Contains ads**: `Yes, my app contains ads` (Google AdMob banner on Home screen).

### Data Safety Form Guide (Accurate for AdMob + Play Billing + Local Images)
- **Does your app collect or share any of the required user data types?** -> `Yes` *(because Google AdMob SDK collects Device IDs / diagnostics / approximate location for ad delivery)*.
- **Is all user data encrypted in transit?** -> `Yes` *(Google SDKs transmit over HTTPS/TLS)*.
- **Do you provide a way for users to request that their data is deleted?** -> `No` *(PeerLoom Labs does not create accounts or store personal data on any server)*.
- **Data types to declare (from AdMob / Play Billing SDKs)**:
  - **Location -> Approximate location**: Collected/Shared by third-party SDK (Advertising/Marketing, Analytics, Fraud prevention).
  - **Device or other IDs**: Collected/Shared by third-party SDK (Advertising/Marketing, Analytics, Fraud prevention).
  - **App info and performance -> Diagnostics**: Collected by third-party SDK (Analytics, Fraud prevention).
  - **App activity -> App interactions**: Collected by third-party SDK (Advertising/Marketing, Analytics).
  - **Financial info -> Purchase history**: Handled by Google Play Billing for `snapsize_pro` entitlement restoration.
- **Photos and videos**: **NOT collected, NOT shared** (100% on-device offline processing!).

### 14-Day Closed Testing Requirement (New Personal Play Console Accounts)
1. Upload `app-release.aab` to the **Closed testing** track.
2. Add at least **12–15 opted-in testers** (Google Group or email list).
3. Keep at least 12 testers opted in continuously for **14 full days** and gather real feedback.
4. Apply for **Production access** in Play Console -> Dashboard.
