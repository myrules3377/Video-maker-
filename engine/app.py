"""Self-hosted prompt planning API. No third-party AI API is called."""
import json
import os
from pathlib import Path
from typing import List

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

MODEL_PATH = os.getenv("VIDEO_STUDIO_MODEL_PATH", "./models/qwen2.5-1.5b-instruct-q5_k_m.gguf")
MODEL_CONTEXT = int(os.getenv("VIDEO_STUDIO_CONTEXT", "4096"))
_model = None

app = FastAPI(title="Shahzad Memon Video Studio Engine", version="0.2.0")


class PlanRequest(BaseModel):
    prompt: str = Field(min_length=8, max_length=5000)
    style: str = Field(default="Cinematic", max_length=40)
    environment: str = Field(default="Auto", max_length=80)
    camera: str = Field(default="Auto", max_length=80)
    duration_seconds: int = Field(default=30, ge=5, le=300)
    aspect_ratio: str = Field(default="16:9", pattern=r"^(16:9|9:16|1:1)$")


class SceneBeat(BaseModel):
    number: int
    description: str
    camera_direction: str


class PlanResponse(BaseModel):
    summary: str
    visual_style: str
    environment: str
    camera_language: str
    duration_seconds: int
    aspect_ratio: str
    scenes: List[SceneBeat]
    model: str


def _load_model():
    global _model
    if _model is not None:
        return _model
    model_file = Path(MODEL_PATH)
    if not model_file.is_file():
        raise HTTPException(
            status_code=503,
            detail="Local model is not installed. Follow engine/README.md to download the open-source GGUF model.",
        )
    try:
        from llama_cpp import Llama
    except ImportError as exc:
        raise HTTPException(
            status_code=503,
            detail="llama-cpp-python is not installed. Install engine/requirements-model.txt.",
        ) from exc
    _model = Llama(
        model_path=str(model_file),
        n_ctx=MODEL_CONTEXT,
        n_threads=max(2, (os.cpu_count() or 4) - 1),
        verbose=False,
    )
    return _model


def _system_prompt() -> str:
    return (
        "You are a professional film pre-production planner. Convert the user's idea into a "
        "clear, safe, coherent video plan. Return ONLY valid JSON with keys: summary, visual_style, "
        "environment, camera_language, scenes. scenes must be an array of 3 to 8 objects, each with "
        "description and camera_direction. Preserve the user's core idea. Do not claim that video "
        "frames have been rendered. Avoid adding dialogue unless requested. Keep each scene visually "
        "specific and maintain continuity of characters, clothing, props, location and time of day."
    )


@app.get("/health")
def health():
    model_exists = Path(MODEL_PATH).is_file()
    return {
        "status": "ok",
        "engine": "self-hosted-llama.cpp",
        "model_configured": model_exists,
        "model_loaded": _model is not None,
        "model_file": Path(MODEL_PATH).name if model_exists else None,
    }


@app.post("/v1/plan", response_model=PlanResponse)
def create_plan(request: PlanRequest):
    model = _load_model()
    user_payload = {
        "idea": request.prompt,
        "requested_style": request.style,
        "requested_environment": request.environment,
        "requested_camera": request.camera,
        "duration_seconds": request.duration_seconds,
        "aspect_ratio": request.aspect_ratio,
    }
    try:
        result = model.create_chat_completion(
            messages=[
                {"role": "system", "content": _system_prompt()},
                {"role": "user", "content": json.dumps(user_payload, ensure_ascii=False)},
            ],
            temperature=0.35,
            top_p=0.85,
            max_tokens=1400,
            response_format={"type": "json_object"},
        )
        raw = result["choices"][0]["message"]["content"]
        parsed = json.loads(raw)
        scenes = parsed.get("scenes", [])
        if not isinstance(scenes, list) or not 3 <= len(scenes) <= 8:
            raise ValueError("Expected between 3 and 8 scenes")
        clean_scenes = []
        for index, scene in enumerate(scenes, start=1):
            if not isinstance(scene, dict):
                raise ValueError("Invalid scene object")
            description = str(scene.get("description", "")).strip()[:700]
            direction = str(scene.get("camera_direction", request.camera)).strip()[:240]
            if not description:
                raise ValueError("Scene description is empty")
            clean_scenes.append(
                SceneBeat(number=index, description=description, camera_direction=direction)
            )
        return PlanResponse(
            summary=str(parsed.get("summary", request.prompt)).strip()[:700],
            visual_style=str(parsed.get("visual_style", request.style)).strip()[:100],
            environment=str(parsed.get("environment", request.environment)).strip()[:120],
            camera_language=str(parsed.get("camera_language", request.camera)).strip()[:160],
            duration_seconds=request.duration_seconds,
            aspect_ratio=request.aspect_ratio,
            scenes=clean_scenes,
            model=Path(MODEL_PATH).name,
        )
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Local model returned an invalid plan: {exc}") from exc
