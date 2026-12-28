"""Download the official Qwen2.5 1.5B Instruct GGUF model."""
from pathlib import Path
from huggingface_hub import hf_hub_download

MODEL_REPO = "Qwen/Qwen2.5-1.5B-Instruct-GGUF"
MODEL_FILE = "qwen2.5-1.5b-instruct-q5_k_m.gguf"
TARGET = Path(__file__).parent / "models"
TARGET.mkdir(parents=True, exist_ok=True)

path = hf_hub_download(repo_id=MODEL_REPO, filename=MODEL_FILE, local_dir=TARGET)
print(f"Model downloaded to: {path}")
print("Review the model card and Apache-2.0 license before redistribution.")
