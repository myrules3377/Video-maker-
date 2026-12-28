# Shahzad Memon VIP Video Studio

Native Android video studio built with Kotlin, Jetpack Compose and Media3 Transformer.

## Offline draft workflow
- One prompt is organized into a local scene plan.
- The app draws branded storyboard artwork locally for each scene.
- Four visual keyframes per scene create a simple camera-shift / motion-style sequence.
- A synthesized ambient WAV soundtrack is generated on-device and mixed into the MP4.
- Narration is synthesized with Android TextToSpeech only when an installed voice explicitly reports that it does not require a network connection. If no offline voice is installed, the export continues with music and on-screen scene text.
- Media3 combines the visual sequence and available audio tracks into an MP4.
- Project metadata is saved locally and the Projects screen lists existing exported projects.

## Important capability boundaries
This is a **basic offline video-draft workflow**, not a complete generative-AI video studio:
- Scene artwork is locally drawn graphic/storyboard art, not AI-generated photorealistic images.
- Camera-shift keyframes are a simple visual motion effect, not neural image-to-video generation.
- Narration depends on an offline Android system TTS voice being installed and supported by the device.
- Music is procedurally synthesized ambient audio, not AI-composed music.
- Qwen, Stable Diffusion and MobileI2V downloads are model weights only. They are not connected to inference runtimes and must not be described as working AI generation features.
- Full AI image generation, neural image-to-video, voice cloning, and AI music generation are not yet implemented.

## Device and privacy
- No project-owned server and no third-party AI inference API.
- Video draft rendering and ambient soundtrack generation run locally.
- The app stores exported MP4s in its app-specific Movies directory and project records in local app preferences.

## Build
Run `gradle :app:assembleRelease` with Android SDK 35 and JDK 17.
