import json
from pathlib import Path
import sys

from fastapi.testclient import TestClient
import pytest

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from app import app  # noqa: E402
from src.interview.interview_service import InterviewAiEngine, MalformedAiOutputError  # noqa: E402
from src.rag.llm_client import LlmClient, LlmConfig, LlmConfigurationError  # noqa: E402


class QueuedLlmClient(LlmClient):
    def __init__(self, responses: list[str]) -> None:
        super().__init__(
            config=LlmConfig(
                provider="openai",
                model="gpt-4o-mini",
                api_key="test-key",
                base_url="",
                timeout_seconds=10.0,
            )
        )
        self.responses = list(responses)
        self.calls = 0

    def generate(self, system_prompt: str, messages: list[dict[str, str]]) -> str:
        self.calls += 1
        return self.responses.pop(0) if self.responses else "{}"


def test_question_generation_schema_and_duplicate_fallback():
    dup_q = "How do you prevent data leakage during feature engineering and cross-validation in an ML pipeline?"
    # Model repeats previous question twice -> fallback guarantees a unique role-appropriate question.
    dup_json = json.dumps(
        {
            "question": dup_q,
            "difficulty": "MEDIUM",
            "topic": "ML Hygiene",
            "expectedAreas": ["Split first", "No target encoding leakage"],
        }
    )
    engine = InterviewAiEngine(QueuedLlmClient([dup_json, dup_json]))

    res = engine.generate_question(
        interview_type="TECHNICAL",
        target_role="AI/ML Engineer",
        question_number=2,
        total_questions=5,
        previous_questions=[dup_q],
        previous_answers=["We fit scalers only on train folds."],
    )
    assert res["question"] != dup_q
    assert res["difficulty"] in {"EASY", "MEDIUM", "HARD"}
    assert isinstance(res["expectedAreas"], list) and len(res["expectedAreas"]) >= 1


def test_question_generation_retries_once_and_fails_on_malformed_json():
    engine = InterviewAiEngine(QueuedLlmClient(["not json at all", "still {bad json"]))
    with pytest.raises(MalformedAiOutputError):
        engine.generate_question(
            interview_type="TECHNICAL",
            target_role="Software Engineer",
            question_number=1,
            total_questions=5,
        )


def test_evaluate_answer_parses_structured_json_and_clamps_score():
    eval_json = """```json
    {
      "score": 84,
      "strengths": ["Explained stateless JWT verification clearly"],
      "weaknesses": ["Could cover token rotation trade-offs"],
      "feedback": "Strong technical answer with solid API reasoning.",
      "improvement": "Mention refresh tokens and expiration bounds."
    }
    ```"""
    engine = InterviewAiEngine(QueuedLlmClient([eval_json]))
    res = engine.evaluate_answer(
        interview_type="TECHNICAL",
        target_role="Backend Developer",
        question="How does JWT authentication work?",
        answer="A signed token verifies identity without server session storage.",
    )
    assert res["score"] == 84
    assert res["strengths"] == ["Explained stateless JWT verification clearly"]
    assert res["weaknesses"] == ["Could cover token rotation trade-offs"]
    assert res["feedback"]
    assert res["improvement"]


def test_final_report_computes_deterministic_average_score():
    report_json = json.dumps(
        {
            "overallScore": 99,  # Model value overridden by arithmetic mean (80 + 70)/2 = 75
            "strengths": ["Clear REST design concepts"],
            "weaknesses": ["Database indexing depth"],
            "recommendations": ["Practice composite index scenarios"],
        }
    )
    engine = InterviewAiEngine(QueuedLlmClient([report_json]))
    res = engine.generate_final_report(
        interview_type="TECHNICAL",
        target_role="Java Developer",
        qa_evaluations=[
            {"question": "Q1", "topic": "REST", "score": 80, "strengths": ["Clear"], "weaknesses": []},
            {"question": "Q2", "topic": "SQL", "score": 70, "strengths": [], "weaknesses": ["Indexes"]},
        ],
    )
    assert res["overallScore"] == 75
    assert len(res["recommendations"]) == 1


def test_missing_llm_configuration_raises_gracefully(monkeypatch):
    monkeypatch.delenv("LLM_PROVIDER", raising=False)
    monkeypatch.delenv("LLM_MODEL", raising=False)
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    engine = InterviewAiEngine(LlmClient())
    with pytest.raises(LlmConfigurationError):
        engine.generate_question("HR", "Software Engineer", 1, 5)


def test_fastapi_interview_endpoints_end_to_end_and_malformed_502():
    q_json = json.dumps(
        {
            "question": "Explain how Spring Boot @RestControllerAdvice centralizes exception handling.",
            "difficulty": "MEDIUM",
            "topic": "Spring Boot",
            "expectedAreas": ["HTTP mapping", "Structured ApiErrorResponse"],
        }
    )
    eval_json = json.dumps(
        {
            "score": 82,
            "strengths": ["Mentioned clean HTTP error mapping"],
            "weaknesses": ["Omitted Bean Validation field errors"],
            "feedback": "Good explanation.",
            "improvement": "Describe MethodArgumentNotValidException handling.",
        }
    )
    report_json = json.dumps(
        {
            "overallScore": 82,
            "strengths": ["Good backend error handling"],
            "weaknesses": ["Validation details"],
            "recommendations": ["Review Bean Validation"],
        }
    )

    original = getattr(app.state, "interview_engine", None)
    try:
        app.state.interview_engine = InterviewAiEngine(QueuedLlmClient([q_json, eval_json, report_json]))
        with TestClient(app) as client:
            q_resp = client.post(
                "/api/v1/interview/question",
                json={
                    "interview_type": "TECHNICAL",
                    "target_role": "Java Developer",
                    "question_number": 1,
                    "total_questions": 5,
                },
            )
            assert q_resp.status_code == 200
            assert q_resp.json()["topic"] == "Spring Boot"

            e_resp = client.post(
                "/api/v1/interview/evaluate",
                json={
                    "interview_type": "TECHNICAL",
                    "target_role": "Java Developer",
                    "question": "Explain @RestControllerAdvice.",
                    "answer": "It catches controller exceptions globally and maps status codes.",
                },
            )
            assert e_resp.status_code == 200
            assert e_resp.json()["score"] == 82

            f_resp = client.post(
                "/api/v1/interview/final-report",
                json={
                    "interview_type": "TECHNICAL",
                    "target_role": "Java Developer",
                    "qa_evaluations": [
                        {"question": "Explain @RestControllerAdvice.", "topic": "Spring Boot", "score": 82}
                    ],
                },
            )
            assert f_resp.status_code == 200
            assert f_resp.json()["overallScore"] == 82

        # Malformed output yields HTTP 502 cleanly
        app.state.interview_engine = InterviewAiEngine(QueuedLlmClient(["bad1", "bad2"]))
        with TestClient(app) as client:
            bad_resp = client.post(
                "/api/v1/interview/question",
                json={
                    "interview_type": "TECHNICAL",
                    "target_role": "Java Developer",
                    "question_number": 1,
                    "total_questions": 5,
                },
            )
            assert bad_resp.status_code == 502
            assert "malformed" in bad_resp.json()["message"].lower()
    finally:
        app.state.interview_engine = original
