from fastapi.testclient import TestClient

from app import app

client = TestClient(app)


def test_health_is_available_without_model():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["engine"] == "self-hosted-llama.cpp"
    assert "model_configured" in response.json()


def test_prompt_validation_rejects_short_prompt():
    response = client.post("/v1/plan", json={"prompt": "tiny"})
    assert response.status_code == 422


def test_prompt_validation_rejects_unsupported_ratio():
    response = client.post(
        "/v1/plan",
        json={"prompt": "A cinematic journey through a futuristic city", "aspect_ratio": "4:3"},
    )
    assert response.status_code == 422


def test_plan_requires_a_locally_installed_model():
    response = client.post(
        "/v1/plan",
        json={"prompt": "A cinematic journey through a futuristic city"},
    )
    assert response.status_code in (200, 503)
    if response.status_code == 503:
        assert "Local model is not installed" in response.json()["detail"]
