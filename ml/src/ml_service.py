"""Reusable ML inference service for CareerForge Placement Readiness."""

import json
import logging
from pathlib import Path
import sys
from typing import Any

from xgboost import XGBClassifier

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.config import (  # noqa: E402
    CLASS_NAMES,
    FEATURE_IMPORTANCE_JSON_PATH,
    MODEL_PATH,
)
from src.data_generation import compute_readiness_score  # noqa: E402
from src.preprocessing import prepare_inference_features  # noqa: E402

logger = logging.getLogger(__name__)

# Deterministic rule-based recommendation checks ordered by model feature importance
# (not true per-sample SHAP attribution).
RECOMMENDATION_RULES = [
    (
        "dsa_problems_solved",
        lambda f: f["dsa_problems_solved"] < 150 or f["dsa_medium_solved"] < 50,
        "DSA preparation is currently limiting your readiness; practice more medium-level DSA problems.",
    ),
    (
        "dsa_contest_rating",
        lambda f: f["dsa_contest_rating"] < 1500,
        "Participate in timed coding contests to strengthen problem-solving speed and rating.",
    ),
    (
        "average_interview_score",
        lambda f: f["average_interview_score"] < 65 or f["mock_interviews"] < 4,
        "Increase mock interview practice to raise your average interview performance.",
    ),
    (
        "resume_ats_score",
        lambda f: f["resume_ats_score"] < 70,
        "Improve your resume ATS compatibility with measurable project impact and role keywords.",
    ),
    (
        "major_projects_count",
        lambda f: f["major_projects_count"] < 2 or f["projects_count"] < 3,
        "Complete one more end-to-end major project and document it clearly on GitHub.",
    ),
    (
        "aptitude_average_score",
        lambda f: f["aptitude_average_score"] < 65 or f["aptitude_tests_taken"] < 5,
        "Take regular timed aptitude assessments to improve screening round accuracy.",
    ),
    (
        "cgpa",
        lambda f: f["cgpa"] < 7.0,
        "Focus on improving academic CGPA to clear campus eligibility cutoffs.",
    ),
    (
        "backlogs",
        lambda f: f["backlogs"] > 0,
        "Clear all active academic backlogs as a top priority before placement drives.",
    ),
    (
        "communication_score",
        lambda f: f["communication_score"] < 65,
        "Practice structured verbal explanations for projects and behavioral questions.",
    ),
    (
        "internships_count",
        lambda f: f["internships_count"] < 1,
        "Gain practical experience through an internship, open-source work, or industry project.",
    ),
]


class ModelUnavailableError(RuntimeError):
    """Raised when the trained XGBoost model artifact cannot be loaded or is missing."""


class PlacementReadinessService:
    """Loads the trained XGBoost model once and serves placement-readiness predictions."""

    def __init__(
        self,
        model_path: Path = MODEL_PATH,
        importance_path: Path = FEATURE_IMPORTANCE_JSON_PATH,
    ) -> None:
        self.model_path = Path(model_path)
        self.importance_path = Path(importance_path)
        self._model: XGBClassifier | None = None
        self._importance_rank: dict[str, int] = {}

    @property
    def is_loaded(self) -> bool:
        return self._model is not None

    def load(self) -> None:
        if not self.model_path.exists():
            raise ModelUnavailableError(
                f"Trained XGBoost model file is missing at: {self.model_path}"
            )

        model = XGBClassifier()
        model.load_model(self.model_path)
        self._model = model
        self._importance_rank = self._read_importance_rank()
        logger.info("Loaded XGBoost model from %s", self.model_path)

    def _read_importance_rank(self) -> dict[str, int]:
        if not self.importance_path.exists():
            return {}
        with open(self.importance_path, "r", encoding="utf-8") as fh:
            items = json.load(fh)
        return {item["feature"]: idx for idx, item in enumerate(items)}

    def build_recommendations(self, features: dict[str, Any], limit: int = 4) -> list[str]:
        normalized = {k: float(v) for k, v in features.items() if v is not None}

        triggered: list[tuple[int, str]] = []
        for feature_name, predicate, message in RECOMMENDATION_RULES:
            if predicate(normalized):
                rank = self._importance_rank.get(feature_name, len(self._importance_rank) + 100)
                triggered.append((rank, message))

        triggered.sort(key=lambda pair: pair[0])
        recommendations = [msg for _, msg in triggered[:limit]]

        if not recommendations:
            recommendations.append(
                "Maintain your current preparation cadence across DSA, projects, and mock interviews."
            )
        return recommendations

    def predict(self, features: dict[str, Any]) -> dict[str, Any]:
        if self._model is None:
            raise ModelUnavailableError("ML model is currently unavailable")

        feature_df = prepare_inference_features(features)
        probabilities = self._model.predict_proba(feature_df)[0]
        predicted_idx = int(probabilities.argmax())
        predicted_status = CLASS_NAMES[predicted_idx]
        confidence = round(float(probabilities[predicted_idx]), 4)

        readiness_score = float(compute_readiness_score(feature_df)[0])
        recommendations = self.build_recommendations(feature_df.iloc[0].to_dict())

        return {
            "status": predicted_status,
            "readiness_score": round(readiness_score, 1),
            "confidence": confidence,
            "recommendations": recommendations,
        }
