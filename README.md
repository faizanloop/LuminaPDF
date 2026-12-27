<div align="center">

# 📄 LuminaPDF — Interactive Animated Android PDF Studio

**Create, annotate, sign, and master PDFs on Android with buttery-smooth Jetpack Compose animations.**

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/faizanloop/LuminaPDF)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Download APK](https://img.shields.io/badge/Download-APK%20v1.0.0-6366F1?style=for-the-badge&logo=android&logoColor=white)](https://github.com/faizanloop/LuminaPDF/raw/main/releases/LuminaPDF-v1.0.0-debug.apk)

</div>

---

## ✨ Key Features

- **🎨 Interactive Animated UI**: Built 100% with Jetpack Compose & Material 3 — featuring spring-physics `bounceClick` cards, an ambient breathing gradient header, staggered library grid animations, a Speed-Dial FAB, and a 3D scale/fade `HorizontalPager` for flipping pages.
- **📝 Create PDFs from Templates**: Start from **Blank Canvas**, **Ruled Notes**, **Dot & Grid**, **Cornell Notes**, or **Studio Cover** with live mini-previews and custom page counts.
- **🖼️ Images to PDF**: Convert multiple gallery photos into a clean, multi-page A4 PDF in one tap.
- **✍️ Rich Annotation Studio**:
  - **Pen & Highlighter**: Smooth quadratic-Bezier ink strokes with customizable colors and stroke widths.
  - **Text Boxes**: Tap anywhere to add or edit styled text (size & bold toggle).
  - **Vector Shapes**: Draw Rectangles, Circles, Arrows, and Lines (outlined or filled).
  - **Stamps**: Drop `APPROVED`, `DRAFT`, `CONFIDENTIAL`, or `REVIEWED` stamps.
  - **Signature Pad**: Draw smooth calligraphy signatures and place them onto any page.
  - **Image Insertion & Eraser**: Embed images or tap to erase any annotation.
  - **40-Step Undo / Redo**: Full history stack for worry-free editing.
- **📑 Page Organizer**: Add, duplicate, rotate (`90°` animated), reorder, or delete pages.
- **📤 Save, Export & Share**: Save directly to your in-app library, export via Android's system file picker, or share via `FileProvider`.

---

## 📥 Download & Install

1. Download the latest APK directly:  
   👉 **[LuminaPDF-v1.0.0-debug.apk](https://github.com/faizanloop/LuminaPDF/raw/main/releases/LuminaPDF-v1.0.0-debug.apk)**
2. Open the downloaded `.apk` on your Android device (Android 8.0 / API 26+) and allow installation from your browser/file manager if prompted.

---

## 🛠️ Build from Source

```bash
git clone https://github.com/faizanloop/LuminaPDF.git
cd LuminaPDF
./gradlew assembleDebug
```

The compiled APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🏗️ Architecture & Tech Stack

| Layer | Technology |
| :--- | :--- |
| **UI & Animations** | Jetpack Compose, Material 3, `HorizontalPager`, Spring & InfiniteTransition APIs |
| **State Management** | Kotlin `StateFlow`, `ViewModel`, 40-step immutable undo/redo stack |
| **PDF Engine** | Native Android `PdfRenderer` & `PdfDocument` (zero external bloat) |
| **Language & Build** | Kotlin 2.0.21, Gradle 8.8, Android Gradle Plugin 8.5.2, Min SDK 26, Target SDK 35 |

---

<div align="center">
  <sub>Built with ❤️ using Kotlin & Jetpack Compose</sub>
</div>
