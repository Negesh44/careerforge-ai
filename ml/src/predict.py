"""Inference entrypoint delegating to PlacementReadinessService."""

from functools import lru_cache
import json
from pathlib import Path
import sys
from typing import Any

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.ml_service import PlacementReadinessService  # noqa: E402


@lru_cache(maxsize=1)
def _get_service() -> PlacementReadinessService:
    service = PlacementReadinessService()
    service.load()
    return service


def predict_placement_readiness(features: dict[str, Any]) -> dict[str, Any]:
    """Predict placement readiness category, 0-100 score, confidence, and recommendations."""
    return _get_service().predict(features)


if __name__ == "__main__":
    sample_student = {
        "cgpa": 8.4,
        "attendance_percentage": 88.0,
        "backlogs": 0,
        "dsa_problems_solved": 265,
        "dsa_easy_solved": 120,
        "dsa_medium_solved": 115,
        "dsa_hard_solved": 30,
        "dsa_contest_rating": 1720,
        "projects_count": 5,
        "major_projects_count": 2,
        "github_repositories": 14,
        "github_contributions": 410,
        "mock_interviews": 8,
        "average_interview_score": 81.0,
        "aptitude_tests_taken": 12,
        "aptitude_average_score": 84.0,
        "resume_ats_score": 85.0,
        "technical_skills_count": 11,
        "certifications_count": 3,
        "internships_count": 1,
        "communication_score": 80.0,
    }

    result = predict_placement_readiness(sample_student)
    print(json.dumps(result, indent=2))
