# Model and runtime status

The Android app is being developed as a server-free, on-device application. The previous FastAPI/self-hosted server prototype is not part of the intended app architecture and must not be deployed as a required service.

Qwen2.5-1.5B-Instruct-GGUF (Q5_K_M), approximately 1.3 GB, is the current prompt-model download candidate. It is for prompt understanding and scene planning, not video generation. The Android Model Center can download its file, but an Android inference runtime must still be integrated and validated before inference is available.

A video-generation model has not been selected. Do not enable its download until it is verified on supported Android hardware with documented memory, storage, license and runtime requirements.

No model weights are committed to this repository or bundled into the APK.
