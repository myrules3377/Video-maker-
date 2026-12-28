# Self-hosted prompt engine

This service runs an open-source language model on a computer/server controlled by the project owner. It does **not** call OpenAI, Google, or any third-party inference API. The model file stays on that machine.

## Model

Default model: [Qwen2.5-1.5B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF), Apache-2.0 license. The Q5_K_M file is about 1.3 GB. Check the model card and license before redistribution. This is a prompt-planning language model, not a video-generation model.

## Install on your own Linux computer

Use a machine you control. For reliable inference, use a computer with sufficient RAM; model memory requirements depend on context size and runtime settings.

    cd engine
    python3 -m venv .venv
    source .venv/bin/activate
    pip install -r requirements-model.txt
    python download_model.py
    uvicorn app:app --host 127.0.0.1 --port 8787

The default bind address is loopback-only for safety. If you later expose the service to your Android device over a network, place it behind HTTPS and authentication on a server you control; do not expose an unauthenticated model endpoint to the public internet.

Set a custom model path with VIDEO_STUDIO_MODEL_PATH. Set VIDEO_STUDIO_CONTEXT to adjust context length (default 4096).

## API

- GET /health — service and model readiness.
- POST /v1/plan — converts a prompt into a structured scene plan.

Example request:

    {
      "prompt": "A lone explorer discovers a glowing garden beneath an old city.",
      "style": "Cinematic",
      "environment": "Fantasy",
      "camera": "Slow cinematic push",
      "duration_seconds": 30,
      "aspect_ratio": "16:9"
    }

The plan endpoint returns HTTP 503 until the local GGUF model and llama-cpp-python runtime are installed. It never returns fake generated video.

## Important scope boundary

Phase 2 provides prompt understanding and scene planning. It does not generate video frames, audio, or a finished MP4. Video generation requires a separate open-source video model and substantially more compute, which is evaluated in the next phase.
