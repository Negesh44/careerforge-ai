"""FastAPI ML inference service for CareerForge AI."""

from contextlib import asynccontextmanager
import logging
from pathlib import Path
import sys

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field

ML_ROOT = Path(__file__).resolve().parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.ml_service import ModelUnavailableError, PlacementReadinessService  # noqa: E402

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("careerforge.ml")


class PlacementReadinessRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    cgpa: float = Field(..., ge=0.0, le=10.0, description="Student CGPA on a 0-10 scale.")
    attendance_percentage: float = Field(
        ..., ge=0.0, le=100.0, description="Academic attendance percentage (0-100)."
    )
    backlogs: int = Field(..., ge=0, description="Number of active or historical backlogs (>= 0).")
    dsa_problems_solved: int = Field(..., ge=0, description="Total DSA problems solved (>= 0).")
    dsa_easy_solved: int = Field(..., ge=0, description="Easy DSA problems solved (>= 0).")
    dsa_medium_solved: int = Field(..., ge=0, description="Medium DSA problems solved (>= 0).")
    dsa_hard_solved: int = Field(..., ge=0, description="Hard DSA problems solved (>= 0).")
    dsa_contest_rating: int = Field(..., ge=0, description="Competitive programming contest rating (>= 0).")
    projects_count: int = Field(..., ge=0, description="Total software projects completed (>= 0).")
    major_projects_count: int = Field(..., ge=0, description="Major end-to-end projects (>= 0).")
    github_repositories: int = Field(..., ge=0, description="Public GitHub repositories count (>= 0).")
    github_contributions: int = Field(..., ge=0, description="Recent GitHub contributions count (>= 0).")
    mock_interviews: int = Field(..., ge=0, description="Number of mock interviews completed (>= 0).")
    average_interview_score: float = Field(
        ..., ge=0.0, le=100.0, description="Average mock interview score (0-100)."
    )
    aptitude_tests_taken: int = Field(..., ge=0, description="Number of aptitude tests taken (>= 0).")
    aptitude_average_score: float = Field(
        ..., ge=0.0, le=100.0, description="Average aptitude assessment score (0-100)."
    )
    resume_ats_score: float = Field(
        ..., ge=0.0, le=100.0, description="Resume ATS compatibility score (0-100)."
    )
    technical_skills_count: int = Field(..., ge=0, description="Number of verified technical skills (>= 0).")
    certifications_count: int = Field(..., ge=0, description="Number of relevant certifications (>= 0).")
    internships_count: int = Field(..., ge=0, description="Number of completed internships (>= 0).")
    communication_score: float = Field(
        ..., ge=0.0, le=100.0, description="Communication proficiency score (0-100)."
    )


class PlacementReadinessResponse(BaseModel):
    status: str = Field(..., description="Predicted class: NOT_READY, NEEDS_IMPROVEMENT, or PLACEMENT_READY.")
    readiness_score: float = Field(..., ge=0.0, le=100.0, description="Numerical readiness score (0-100).")
    confidence: float = Field(..., ge=0.0, le=1.0, description="Model probability confidence for predicted class.")
    recommendations: list[str] = Field(..., description="Actionable preparation recommendations.")


class HealthResponse(BaseModel):
    status: str
    service: str
    model: str


@asynccontextmanager
async def lifespan(application: FastAPI):
    service = getattr(application.state, "ml_service", None) or PlacementReadinessService()
    application.state.ml_service = service
    try:
        service.load()
    except ModelUnavailableError as exc:
        logger.error("Startup failed to load ML model: %s", exc)
    yield


app = FastAPI(
    title="CareerForge ML Service",
    version="1.0.0",
    description=(
        "CareerForge AI machine learning inference service exposing the trained XGBoost "
        "placement readiness classification model. Called by the Spring Boot backend."
    ),
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:5173"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Content-Type"],
)


@app.exception_handler(ModelUnavailableError)
async def handle_model_unavailable(_request: Request, exc: ModelUnavailableError) -> JSONResponse:
    logger.error("ML model unavailable: %s", exc)
    return JSONResponse(
        status_code=503,
        content={"message": "ML model is currently unavailable"},
    )


@app.exception_handler(Exception)
async def handle_unexpected_error(_request: Request, exc: Exception) -> JSONResponse:
    logger.exception("Unexpected error in ML service: %s", type(exc).__name__)
    return JSONResponse(
        status_code=500,
        content={"message": "An unexpected prediction error occurred"},
    )


@app.get(
    "/health",
    response_model=HealthResponse,
    tags=["Health"],
    summary="Check ML service health",
)
def health_check() -> HealthResponse:
    return HealthResponse(
        status="UP",
        service="CareerForge ML Service",
        model="placement_readiness_xgb",
    )


@app.post(
    "/api/v1/predict/placement-readiness",
    response_model=PlacementReadinessResponse,
    tags=["Predictions"],
    summary="Predict student placement readiness",
    description="Predicts placement readiness category, 0-100 readiness score, confidence, and recommendations.",
)
def predict_placement_readiness_endpoint(
    payload: PlacementReadinessRequest,
    request: Request,
) -> PlacementReadinessResponse:
    service: PlacementReadinessService = request.app.state.ml_service
    if not service.is_loaded:
        raise ModelUnavailableError("ML model is currently unavailable")

    prediction = service.predict(payload.model_dump())
    return PlacementReadinessResponse(**prediction)
