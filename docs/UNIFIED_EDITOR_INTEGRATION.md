# Unified editor integration notes

Target application: Shahzad Memon VIP Video Studio (native Android / Kotlin / Jetpack Compose / Media3).

## Audited source projects

- FreeCut: https://github.com/walterlow/freecut — MIT. Browser editor built around React/TypeScript and browser APIs such as WebCodecs, WebGPU and OPFS. Its multi-track editing concepts are useful, but its browser runtime is not an Android library.
- Cutflow: https://github.com/hamzaabika/cutflow — MIT. Desktop Electron/React application with FFmpeg-oriented editing and captions. Its desktop shell and Node/Electron dependencies are not directly installable in the Android application.
- OpenShot: https://github.com/OpenShot/openshot-qt — GPL-3.0. Desktop Python/Qt application. Its Qt/Python desktop UI is not an Android module. Copying or linking its GPL code into a distributed Android app requires a deliberate GPL-compatible distribution and source-code compliance plan.

## Native Android work added in this branch

- Added app/src/main/java/com/shahzadmem/onvideostudio/TimelineEditor.kt, a native Compose timeline workspace.
- Imports local photos and videos through Android's document picker.
- Allows visual clip ordering and removal.
- Allows one optional background audio file.
- Exports the arranged visual sequence and optional audio track to MP4 with the existing Media3 Transformer dependency.
- Added an Edit destination to the existing app navigation.

## Important scope and licensing boundary

This branch does not copy the full source trees of the three desktop/browser applications into the Android app. Doing so would add incompatible web/desktop build systems and would not create a working Android editor. No OpenShot source code is copied into this application. The new Android editor implementation is native code and does not claim to be a port of any of those projects.

The MIT notices above must be preserved if any substantial code from FreeCut or Cutflow is copied in a later change. Any future OpenShot-derived code must first be reviewed for GPL-3.0 distribution obligations.

## Existing app identity and local model data

The Android applicationId and namespace remain com.shahzadmem.onvideostudio. Existing model filenames and download paths in ModelDownloadManager were not changed. The existing signing configuration was not changed by this integration commit.
