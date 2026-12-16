# ai-service

FastAPI service for the help chatbot (FR-AI-01) and semantic search (FR-AI-02), built in Phase 7. In Phase 1 it only exposes `GET /health`. It does not register with Eureka; the gateway routes `/api/v1/ai/**` to it by URL (`AI_SERVICE_URL`, default `http://localhost:8090`).

## Run locally (Python 3.12+)

```bash
cd ai-service
python -m venv .venv
.venv\Scripts\activate          # macOS/Linux: source .venv/bin/activate
pip install -r requirements-dev.txt
pytest
uvicorn app.main:app --port 8090
```

Then open http://localhost:8090/health → `{"status":"UP"}`.
