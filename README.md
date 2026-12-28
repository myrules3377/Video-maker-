# Shahzad Memon VIP Video Studio

Native Android video studio built with Kotlin and Jetpack Compose.

## Phase 1 — Studio UI
- Premium English-language studio UI
- Six animated Matrix/code wallpaper themes
- Home, Create, Projects and Settings navigation
- Prompt configuration and preview workspace

## Phase 2 — Prompt intelligence foundation
- Lightweight on-device prompt organizer creates a structured scene outline.
- Self-hosted FastAPI service can run an open-source Qwen2.5 GGUF language model on a computer controlled by the project owner.
- No third-party AI inference API is called.
- API validates prompt length, output shape, scene count and video format.
- Model weights are downloaded separately and are not bundled in the APK or repository.
- CI runs Python API contract tests and builds the Android debug APK.

## Important capability boundary
Phase 2 organizes prompts and plans scenes. It does **not** generate video frames, sound, or an MP4 yet. The app's on-device organizer is deterministic and is clearly labelled as such; it is not represented as an AI model. The self-hosted model service is a separate component and requires deployment on a computer controlled by the project owner.

See [engine/README.md](engine/README.md) for model setup and API details.

## Build
Run `gradle :app:assembleDebug` with Android SDK 35 and JDK 17.
