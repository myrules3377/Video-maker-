# Timeline Studio editor

The native Android Timeline Studio is being extended on the existing application branch.

## Current editor controls
- Import and reorder multiple photos and video clips.
- Trim video clips with In/Out points and set photo duration.
- Save and restore the project locally.
- Add multiple audio files as parallel audio sequences for a layered mix.
- Burn a user-entered caption into the visual export.
- Apply Media3 Brightness or Contrast effects.
- Optional 250 ms dip-to-black insert between visual clips.
- Export the composition to an MP4 in the app's Movies/VideoStudio folder.

## Verification boundaries
A successful GitHub Actions release build verifies compilation and APK packaging only. It does not prove that a given phone can decode every selected source, complete an export, or install the APK as an update. Those checks require a compatible physical Android device and the correct signing key.

The dip-to-black option is a short black separator between clips, not a cross-dissolve. Timeline Studio currently provides a visual sequence plus multiple audio sequences; it is not yet a full independent multi-video-layer compositor.
