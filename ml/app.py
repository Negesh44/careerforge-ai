"""FastAPI ML inference service for CareerForge AI."""

from contextlib import asynccontextmanager
import logging
import os
from pathlib import Path
import sys
from typing import Literal

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field, field_validator

ML_ROOT = Path(__file__).resolve().parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.interview.interview_service import (  # noqa: E402
    InterviewAiEngine,
    MalformedAiOutputError,
)
from src.job_matcher import JobMatcherService, MatcherUnavailableError  # noqa: E402
from src.ml_service import ModelUnavailableError, PlacementReadinessService  # noqa: E402
from src.rag.llm_client import LlmClient, LlmConfigurationError, LlmProviderError  # noqa: E402
from src.rag.rag_service import RagService  # noqa: E402
from src.rag.vector_store import (  # noqa: E402
    DEFAULT_EMBEDDING_MODEL,
    RagVectorStore,
    VectorStoreUnavailableError,
)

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


class JobMatchRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    profile_text: str = Field(..., description="Normalized student profile and resume text.")
    job_description: str = Field(..., description="Target job title and description text.")

    @field_validator("profile_text", "job_description")
    @classmethod
    def must_not_be_blank(cls, value: str) -> str:
        stripped = value.strip()
        if not stripped:
            raise ValueError("Field must not be empty")
        return stripped


class JobMatchResponse(BaseModel):
    similarity_score: float = Field(..., ge=0.0, le=1.0, description="Clamped cosine similarity (0.0-1.0).")
    match_percentage: float = Field(..., ge=0.0, le=100.0, description="Semantic match percentage (0.0-100.0).")


class HealthResponse(BaseModel):
    status: str
    service: str
    model: str
    matcher: str
    matcher_status: str
    rag_status: str = "DOWN"
    llm_configured: bool = False


class ChatTurn(BaseModel):
    model_config = ConfigDict(extra="forbid")

    role: Literal["user", "assistant"]
    content: str = Field(..., min_length=1, max_length=2000)


class UserCareerContext(BaseModel):
    model_config = ConfigDict(extra="forbid")

    dsa_readiness_score: int | None = Field(default=None, ge=0, le=100)
    dsa_readiness_level: str | None = Field(default=None, max_length=40)
    weak_dsa_topics: list[str] = Field(default_factory=list, max_length=20)
    resume_ats_score: float | None = Field(default=None, ge=0.0, le=100.0)
    skills: list[str] = Field(default_factory=list, max_length=50)
    matched_job_roles: list[str] = Field(default_factory=list, max_length=10)
    placement_readiness_status: str | None = Field(default=None, max_length=40)
    placement_readiness_score: float | None = Field(default=None, ge=0.0, le=100.0)
    projects_summary: str | None = Field(default=None, max_length=500)


class CareerChatRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    message: str = Field(..., min_length=1, max_length=2000, description="User question.")
    top_k: int = Field(default=5, ge=1, le=10, description="Maximum number of retrieved knowledge chunks.")
    history: list[ChatTurn] = Field(default_factory=list, max_length=10, description="Recent conversation turns.")
    user_context: UserCareerContext | None = Field(
        default=None,
        description="Optional minimal CareerForge analytics summary scoped to the current user.",
    )

    @field_validator("message")
    @classmethod
    def message_must_not_be_blank(cls, value: str) -> str:
        stripped = value.strip()
        if not stripped:
            raise ValueError("Message must not be empty")
        return stripped


class RagSourceResponse(BaseModel):
    document: str
    topic: str
    category: str
    source: str
    score: float


class CareerChatResponse(BaseModel):
    answer: str
    sources: list[RagSourceResponse]


class InterviewQuestionRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    interview_type: Literal["TECHNICAL", "HR", "BEHAVIORAL", "MIXED"]
    target_role: str = Field(..., min_length=2, max_length=80)
    question_number: int = Field(..., ge=1, le=10)
    total_questions: int = Field(..., ge=3, le=10)
    previous_questions: list[str] = Field(default_factory=list, max_length=10)
    previous_answers: list[str] = Field(default_factory=list, max_length=10)
    user_context: UserCareerContext | None = None


class InterviewQuestionResponse(BaseModel):
    question: str
    difficulty: Literal["EASY", "MEDIUM", "HARD"]
    topic: str
    expectedAreas: list[str]


class InterviewEvaluateRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    interview_type: Literal["TECHNICAL", "HR", "BEHAVIORAL", "MIXED"]
    target_role: str = Field(..., min_length=2, max_length=80)
    question: str = Field(..., min_length=1, max_length=2000)
    answer: str = Field(..., min_length=1, max_length=5000)
    topic: str | None = Field(default=None, max_length=120)
    expected_areas: list[str] = Field(default_factory=list, max_length=10)
    user_context: UserCareerContext | None = None


class InterviewEvaluateResponse(BaseModel):
    score: int = Field(..., ge=0, le=100)
    strengths: list[str]
    weaknesses: list[str]
    feedback: str
    improvement: str


class InterviewQaEvaluationInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    question: str
    topic: str | None = None
    score: int = Field(..., ge=0, le=100)
    strengths: list[str] = Field(default_factory=list)
    weaknesses: list[str] = Field(default_factory=list)


class InterviewFinalReportRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    interview_type: Literal["TECHNICAL", "HR", "BEHAVIORAL", "MIXED"]
    target_role: str = Field(..., min_length=2, max_length=80)
    qa_evaluations: list[InterviewQaEvaluationInput] = Field(default_factory=list, max_length=10)
    user_context: UserCareerContext | None = None


class InterviewFinalReportResponse(BaseModel):
    overallScore: int = Field(..., ge=0, le=100)
    strengths: list[str]
    weaknesses: list[str]
    recommendations: list[str]


@asynccontextmanager
async def lifespan(application: FastAPI):
    service = getattr(application.state, "ml_service", None) or PlacementReadinessService()
    application.state.ml_service = service
    try:
        service.load()
    except ModelUnavailableError as exc:
        logger.error("Startup failed to load ML model: %s", exc)

    matcher_service = getattr(application.state, "job_matcher_service", None) or JobMatcherService()
    application.state.job_matcher_service = matcher_service
    if not matcher_service.is_loaded:
        try:
            matcher_service.load()
        except MatcherUnavailableError as exc:
            logger.error("Startup failed to load Job Matcher model: %s", exc)

    rag_service = getattr(application.state, "rag_service", None)
    if rag_service is None:
        raw_store_path = os.getenv("RAG_VECTOR_STORE_PATH", str(ML_ROOT / "vector_store")).strip()
        store_path = Path(raw_store_path)
        if not store_path.is_absolute():
            store_path = (ML_ROOT / store_path).resolve()
        embed_model_name = os.getenv("RAG_EMBEDDING_MODEL", DEFAULT_EMBEDDING_MODEL).strip() or DEFAULT_EMBEDDING_MODEL
        raw_top_k = os.getenv("RAG_TOP_K", "5").strip()
        raw_min_score = os.getenv("RAG_MIN_SCORE", "0.22").strip()
        default_top_k = int(raw_top_k) if raw_top_k.isdigit() else 5
        try:
            min_score = float(raw_min_score)
        except ValueError:
            min_score = 0.22

        shared_model = (
            matcher_service._model
            if matcher_service.is_loaded and matcher_service.model_name == embed_model_name
            else None
        )
        vector_store = RagVectorStore(
            vector_store_dir=store_path,
            model_name=embed_model_name,
            embedding_model=shared_model,
        )
        try:
            vector_store.load_index()
        except VectorStoreUnavailableError as exc:
            logger.warning("RAG vector store unavailable at startup: %s", exc)

        rag_service = RagService(
            vector_store=vector_store,
            llm_client=LlmClient(),
            default_top_k=max(1, min(10, default_top_k)),
            min_score=min_score,
        )
        application.state.rag_service = rag_service

    if getattr(application.state, "interview_engine", None) is None:
        application.state.interview_engine = InterviewAiEngine(llm_client=LlmClient())

    yield


app = FastAPI(
    title="CareerForge ML Service",
    version="1.1.0",
    description=(
        "CareerForge AI machine learning inference service exposing the trained XGBoost "
        "placement readiness classifier and Sentence Transformer semantic job matcher."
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


@app.exception_handler(MatcherUnavailableError)
async def handle_matcher_unavailable(_request: Request, exc: MatcherUnavailableError) -> JSONResponse:
    logger.error("Job matching model unavailable: %s", exc)
    return JSONResponse(
        status_code=503,
        content={"message": "Job matching model is currently unavailable"},
    )


@app.exception_handler(VectorStoreUnavailableError)
async def handle_vector_store_unavailable(_request: Request, exc: VectorStoreUnavailableError) -> JSONResponse:
    logger.error("RAG vector store unavailable: %s", exc)
    return JSONResponse(
        status_code=503,
        content={"message": "Career knowledge base index is currently unavailable"},
    )


@app.exception_handler(LlmConfigurationError)
async def handle_llm_not_configured(_request: Request, exc: LlmConfigurationError) -> JSONResponse:
    logger.warning("RAG LLM provider not configured: %s", exc)
    return JSONResponse(
        status_code=503,
        content={"message": "Career Assistant LLM provider is not configured"},
    )


@app.exception_handler(LlmProviderError)
async def handle_llm_provider_error(_request: Request, exc: LlmProviderError) -> JSONResponse:
    logger.error("RAG LLM provider error: %s", exc)
    return JSONResponse(
        status_code=502,
        content={"message": "Unable to generate a response from the configured LLM provider"},
    )


@app.exception_handler(MalformedAiOutputError)
async def handle_malformed_ai_output(_request: Request, exc: MalformedAiOutputError) -> JSONResponse:
    logger.warning("Malformed structured AI output: %s", exc)
    return JSONResponse(
        status_code=502,
        content={"message": "AI service returned malformed structured output"},
    )


@app.exception_handler(ValueError)
async def handle_value_error(_request: Request, exc: ValueError) -> JSONResponse:
    return JSONResponse(
        status_code=400,
        content={"message": str(exc)},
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
def health_check(request: Request) -> HealthResponse:
    matcher_service: JobMatcherService | None = getattr(request.app.state, "job_matcher_service", None)
    rag_service: RagService | None = getattr(request.app.state, "rag_service", None)
    matcher_up = bool(matcher_service and matcher_service.is_loaded)
    rag_up = bool(rag_service and rag_service.is_ready)
    llm_ok = bool(rag_service and rag_service.is_llm_configured)
    return HealthResponse(
        status="UP",
        service="CareerForge ML Service",
        model="placement_readiness_xgb",
        matcher="all-MiniLM-L6-v2",
        matcher_status="UP" if matcher_up else "DOWN",
        rag_status="UP" if rag_up else "DOWN",
        llm_configured=llm_ok,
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


@app.post(
    "/api/v1/matching/job",
    response_model=JobMatchResponse,
    tags=["Job Matching"],
    summary="Compute semantic job match score",
    description="Encodes profile_text and job_description with Sentence Transformers and computes cosine similarity.",
)
def match_job_endpoint(
    payload: JobMatchRequest,
    request: Request,
) -> JobMatchResponse:
    matcher_service: JobMatcherService = request.app.state.job_matcher_service
    if not matcher_service.is_loaded:
        raise MatcherUnavailableError("Job matching model is currently unavailable")

    result = matcher_service.match(payload.profile_text, payload.job_description)
    return JobMatchResponse(**result)


@app.post(
    "/api/v1/career/chat",
    response_model=CareerChatResponse,
    tags=["Career Assistant RAG"],
    summary="Answer a placement or career question using RAG",
    description="Retrieves grounded CareerForge knowledge chunks via FAISS and generates an answer with the configured LLM.",
)
def career_chat_endpoint(
    payload: CareerChatRequest,
    request: Request,
) -> CareerChatResponse:
    rag_service: RagService | None = getattr(request.app.state, "rag_service", None)
    if rag_service is None:
        raise VectorStoreUnavailableError("Career knowledge base service is unavailable")

    history = [turn.model_dump() for turn in payload.history]
    user_context = payload.user_context.model_dump(exclude_none=True) if payload.user_context else None

    result = rag_service.chat(
        message=payload.message,
        top_k=payload.top_k,
        history=history,
        user_context=user_context,
    )
    return CareerChatResponse(**result)


@app.post(
    "/api/v1/interview/question",
    response_model=InterviewQuestionResponse,
    tags=["AI Mock Interview"],
    summary="Generate the next structured mock interview question",
)
def generate_interview_question_endpoint(
    payload: InterviewQuestionRequest,
    request: Request,
) -> InterviewQuestionResponse:
    engine: InterviewAiEngine = request.app.state.interview_engine
    user_context = payload.user_context.model_dump(exclude_none=True) if payload.user_context else None
    result = engine.generate_question(
        interview_type=payload.interview_type,
        target_role=payload.target_role,
        question_number=payload.question_number,
        total_questions=payload.total_questions,
        previous_questions=payload.previous_questions,
        previous_answers=payload.previous_answers,
        user_context=user_context,
    )
    return InterviewQuestionResponse(**result)


@app.post(
    "/api/v1/interview/evaluate",
    response_model=InterviewEvaluateResponse,
    tags=["AI Mock Interview"],
    summary="Evaluate a candidate answer cleanly in structured JSON",
)
def evaluate_interview_answer_endpoint(
    payload: InterviewEvaluateRequest,
    request: Request,
) -> InterviewEvaluateResponse:
    engine: InterviewAiEngine = request.app.state.interview_engine
    user_context = payload.user_context.model_dump(exclude_none=True) if payload.user_context else None
    result = engine.evaluate_answer(
        interview_type=payload.interview_type,
        target_role=payload.target_role,
        question=payload.question,
        answer=payload.answer,
        topic=payload.topic,
        expected_areas=payload.expected_areas,
        user_context=user_context,
    )
    return InterviewEvaluateResponse(**result)


@app.post(
    "/api/v1/interview/final-report",
    response_model=InterviewFinalReportResponse,
    tags=["AI Mock Interview"],
    summary="Generate final strengths, weaknesses, and recommendations for a completed interview",
)
def generate_interview_final_report_endpoint(
    payload: InterviewFinalReportRequest,
    request: Request,
) -> InterviewFinalReportResponse:
    engine: InterviewAiEngine = request.app.state.interview_engine
    user_context = payload.user_context.model_dump(exclude_none=True) if payload.user_context else None
    evaluations = [item.model_dump() for item in payload.qa_evaluations]
    result = engine.generate_final_report(
        interview_type=payload.interview_type,
        target_role=payload.target_role,
        qa_evaluations=evaluations,
        user_context=user_context,
    )
    return InterviewFinalReportResponse(**result)
