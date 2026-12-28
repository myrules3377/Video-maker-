# Shahzad Memon VIP Video Studio

Native Android video studio built with Kotlin and Jetpack Compose.

## Product direction — server-free, on-device AI
- No project-owned server and no third-party AI inference API.
- The app includes an in-app Model Center with a Qwen prompt-model download action.
- Model files are downloaded on demand and stored in the app-specific Downloads directory; they are not bundled into the APK.
- Download progress is shown in the app and Android's download notification.
- The current prompt organizer is a lightweight deterministic local planner, not an LLM.
- Qwen download management is being integrated; an Android inference runtime still needs to be integrated and tested before downloaded weights can be used.
- The video-generation model remains gated until a model is verified to run on supported Android hardware.

## Studio UI
- Premium English-language studio UI and six Matrix/code wallpaper themes.
- Home, Create, Projects, Settings and Model Center navigation.
- Single-prompt creation flow with optional advanced style, duration, aspect-ratio, environment and camera settings.
- Local prompt-to-scene planning and preview workspace.

## Capability boundary
The current app can organize one prompt into a local scene plan and download model files. It does **not** yet run Qwen inference, generate images or video frames, synthesize audio, or render a finished MP4. The model download screen must not be interpreted as a completed generation pipeline. Downloading model weights alone does not make them executable; a compatible Android runtime and device testing are required.

## Build
Run `gradle :app:assembleDebug` with Android SDK 35 and JDK 17.
