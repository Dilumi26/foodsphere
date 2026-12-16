# syntax=docker/dockerfile:1
#
# ai-service (FastAPI). Build context: this folder.
#
#   docker build -t foodsphere/ai-service ai-service

# ---------------------------------------------------------------------------------------------
# Stage 1: install the dependencies into a virtual environment.
# ---------------------------------------------------------------------------------------------
FROM python:3.12-slim AS build
WORKDIR /app

RUN python -m venv /opt/venv
ENV PATH="/opt/venv/bin:$PATH"

# requirements.txt only (not requirements-dev.txt): the image does not need pytest.
# The cache mount keeps pip's downloads between builds.
COPY requirements.txt .
RUN --mount=type=cache,id=pip-cache,target=/root/.cache/pip \
    pip install -r requirements.txt

# ---------------------------------------------------------------------------------------------
# Stage 2: runtime image with the virtual environment and the app code only.
# ---------------------------------------------------------------------------------------------
FROM python:3.12-slim

ENV PATH="/opt/venv/bin:$PATH" \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

# Run as an unprivileged user, not root.
RUN useradd --uid 10001 --no-create-home --shell /usr/sbin/nologin app

COPY --from=build /opt/venv /opt/venv
WORKDIR /app
COPY app/ app/

USER app
EXPOSE 8090

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8090"]
