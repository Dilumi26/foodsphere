"""FoodSphere AI service: help chatbot and semantic search (Phase 7). Phase 1: health only."""
from fastapi import FastAPI

app = FastAPI(title="FoodSphere AI Service", version="0.1.0")


@app.get("/health")
def health() -> dict[str, str]:
    """Used by Docker healthchecks; same shape as Spring Actuator's {"status": "UP"}."""
    return {"status": "UP"}
