from pathlib import Path
import sys

from fastapi.testclient import TestClient
import pytest

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from app import app  # noqa: E402
from src.ml_service import ModelUnavailableError, PlacementReadinessService  # noqa: E402


VALID_PAYLOAD = {
    "cgpa": 8.2,
    "attendance_percentage": 88,
    "backlogs": 0,
    "dsa_problems_solved": 180,
    "dsa_easy_solved": 90,
    "dsa_medium_solved": 70,
    "dsa_hard_solved": 20,
    "dsa_contest_rating": 1450,
    "projects_count": 4,
    "major_projects_count": 2,
    "github_repositories": 12,
    "github_contributions": 320,
    "mock_interviews": 8,
    "average_interview_score": 78,
    "aptitude_tests_taken": 15,
    "aptitude_average_score": 76,
    "resume_ats_score": 82,
    "technical_skills_count": 10,
    "certifications_count": 3,
    "internships_count": 1,
    "communication_score": 80,
}


def test_health_endpoint():
    with TestClient(app) as client:
        response = client.get("/health")
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "UP"
        assert data["service"] == "CareerForge ML Service"
        assert data["model"] == "placement_readiness_xgb"
        assert data["matcher"] == "all-MiniLM-L6-v2"
        assert data["matcher_status"] in {"UP", "DOWN"}


def test_predict_placement_readiness_valid():
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=VALID_PAYLOAD)
        assert response.status_code == 200
        data = response.json()
        assert data["status"] in {"NOT_READY", "NEEDS_IMPROVEMENT", "PLACEMENT_READY"}
        assert 0.0 <= data["readiness_score"] <= 100.0
        assert 0.0 <= data["confidence"] <= 1.0
        assert isinstance(data["recommendations"], list)
        assert len(data["recommendations"]) >= 1


@pytest.mark.parametrize("bad_cgpa", [-0.5, 10.5])
def test_predict_invalid_cgpa_returns_422(bad_cgpa):
    payload = {**VALID_PAYLOAD, "cgpa": bad_cgpa}
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=payload)
        assert response.status_code == 422


@pytest.mark.parametrize(
    "field,value",
    [
        ("attendance_percentage", 105.0),
        ("average_interview_score", -1.0),
        ("aptitude_average_score", 120.0),
        ("resume_ats_score", 150.0),
        ("communication_score", -5.0),
    ],
)
def test_predict_invalid_percentage_returns_422(field, value):
    payload = {**VALID_PAYLOAD, field: value}
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=payload)
        assert response.status_code == 422


def test_predict_negative_dsa_count_returns_422():
    payload = {**VALID_PAYLOAD, "dsa_problems_solved": -5}
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=payload)
        assert response.status_code == 422


def test_predict_missing_required_field_returns_422():
    payload = dict(VALID_PAYLOAD)
    payload.pop("cgpa")
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=payload)
        assert response.status_code == 422


def test_predict_rejects_arbitrary_extra_fields_returns_422():
    payload = {**VALID_PAYLOAD, "unexpected_field": 123}
    with TestClient(app) as client:
        response = client.post("/api/v1/predict/placement-readiness", json=payload)
        assert response.status_code == 422


def test_model_unavailable_returns_503(tmp_path):
    missing_model_path = tmp_path / "does_not_exist.json"
    unavailable_service = PlacementReadinessService(model_path=missing_model_path)

    with pytest.raises(ModelUnavailableError):
        unavailable_service.load()

    app.state.ml_service = unavailable_service
    try:
        with TestClient(app) as client:
            response = client.post("/api/v1/predict/placement-readiness", json=VALID_PAYLOAD)
            assert response.status_code == 503
            assert response.json() == {"message": "ML model is currently unavailable"}
    finally:
        del app.state.ml_service
