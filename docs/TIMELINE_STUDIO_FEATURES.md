# Timeline Studio editor

The native Android Timeline Studio is being extended on the existing application branch.

## Current editor controls
- Import and reorder multiple photos and video clips on the main visual sequence.
- Add a second visual overlay sequence that runs in parallel with the main sequence.
- Trim video clips with In/Out points and set photo duration.
- Save and restore the project locally.
- Add multiple audio files as parallel audio sequences for a layered mix.
- Compose the main visual sequence, one overlay visual sequence, and multiple audio sequences together.
- Burn a user-entered caption into the visual export.
- Apply Media3 Brightness or Contrast effects.
- Optional 250 ms dip-to-black insert between visual clips.
- Export the composition to an MP4 in the app's Movies/VideoStudio folder.

## Verification boundaries
A successful GitHub Actions release build verifies compilation and APK packaging only. It does not prove that a given phone can decode every selected source, complete an export, or install the APK as an update. Those checks require a compatible physical Android device and the correct signing key.

The dip-to-black option is a short black separator between clips, not a cross-dissolve. The editor currently provides a main visual sequence, one parallel overlay visual sequence, and multiple audio sequences. Media3 Transformer does not currently support crossfading video/audio tracks in a Composition; custom timing, per-track positioning, and richer transition controls remain outside this first native implementation.
