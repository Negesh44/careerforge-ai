from pathlib import Path
import sys

from fastapi.testclient import TestClient
import numpy as np

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from app import app  # noqa: E402
from src.job_matcher import JobMatcherService  # noqa: E402


class _FakeSentenceModel:
    """Deterministic unit-test stub returning semantic-like vectors without downloading weights."""

    def encode(self, text: str, normalize_embeddings: bool = True):
        lower = text.lower()
        vec = np.array(
            [
                1.0 if ("java" in lower or "spring" in lower) else 0.0,
                1.0 if ("react" in lower or "frontend" in lower) else 0.0,
                1.0 if ("python" in lower or "machine learning" in lower) else 0.0,
                0.2,
            ],
            dtype=np.float32,
        )
        if normalize_embeddings:
            norm = float(np.linalg.norm(vec))
            if norm > 0.0:
                vec = vec / norm
        return vec


def _make_stubbed_matcher() -> JobMatcherService:
    svc = JobMatcherService(model_name="stub-minilm")
    svc._model = _FakeSentenceModel()
    return svc


def test_job_matching_valid_and_cosine_similarity():
    app.state.job_matcher_service = _make_stubbed_matcher()
    try:
        with TestClient(app) as client:
            high_match = client.post(
                "/api/v1/matching/job",
                json={
                    "profile_text": "Java Spring Boot React PostgreSQL backend engineer",
                    "job_description": "Looking for a Java Spring Boot and React developer",
                },
            )
            low_match = client.post(
                "/api/v1/matching/job",
                json={
                    "profile_text": "Java Spring Boot React PostgreSQL backend engineer",
                    "job_description": "Looking for a Python Machine Learning researcher",
                },
            )

            assert high_match.status_code == 200
            assert low_match.status_code == 200

            high_data = high_match.json()
            low_data = low_match.json()

            assert 0.0 <= high_data["similarity_score"] <= 1.0
            assert 0.0 <= high_data["match_percentage"] <= 100.0
            assert high_data["similarity_score"] > low_data["similarity_score"]
            assert high_data["match_percentage"] == round(high_data["similarity_score"] * 100.0, 1)
    finally:
        del app.state.job_matcher_service


def test_job_matching_empty_profile_returns_422():
    app.state.job_matcher_service = _make_stubbed_matcher()
    try:
        with TestClient(app) as client:
            response = client.post(
                "/api/v1/matching/job",
                json={"profile_text": "   ", "job_description": "Java Developer"},
            )
            assert response.status_code == 422
    finally:
        del app.state.job_matcher_service


def test_job_matching_empty_job_description_returns_422():
    app.state.job_matcher_service = _make_stubbed_matcher()
    try:
        with TestClient(app) as client:
            response = client.post(
                "/api/v1/matching/job",
                json={"profile_text": "Java Spring Boot", "job_description": ""},
            )
            assert response.status_code == 422
    finally:
        del app.state.job_matcher_service


def test_job_matching_model_unavailable_returns_503():
    unavailable = JobMatcherService(model_name="nonexistent/model-id")
    app.state.job_matcher_service = unavailable
    try:
        with TestClient(app) as client:
            health = client.get("/health")
            assert health.status_code == 200
            assert health.json()["matcher_status"] == "DOWN"

            response = client.post(
                "/api/v1/matching/job",
                json={"profile_text": "Java Spring Boot", "job_description": "Backend Developer"},
            )
            assert response.status_code == 503
            assert response.json() == {"message": "Job matching model is currently unavailable"}
    finally:
        del app.state.job_matcher_service
