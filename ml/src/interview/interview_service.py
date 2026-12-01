"""Curated non-duplicate fallback bank & AI Mock Interview orchestration service."""

import json
import re
from typing import Any

from src.interview.prompts import (
    EVALUATION_SYSTEM_PROMPT,
    FINAL_REPORT_SYSTEM_PROMPT,
    QUESTION_SYSTEM_PROMPT,
    build_evaluation_prompt,
    build_final_report_prompt,
    build_question_prompt,
)
from src.rag.llm_client import LlmClient

VALID_INTERVIEW_TYPES = {"TECHNICAL", "HR", "BEHAVIORAL", "MIXED"}

VALID_ROLES = [
    "Software Engineer",
    "Full Stack Developer",
    "Java Developer",
    "Python Developer",
    "AI/ML Engineer",
    "Data Analyst",
    "Data Scientist",
    "Backend Developer",
    "Frontend Developer",
]
ROLE_LOOKUP = {role.lower(): role for role in VALID_ROLES}

# Curated fallback questions by category & role to guarantee no duplicate loops after 1 retry.
TECHNICAL_FALLBACKS: dict[str, list[dict[str, Any]]] = {
    "AI/ML Engineer": [
        {
            "question": "How do you prevent data leakage during feature engineering and cross-validation in an ML pipeline?",
            "difficulty": "MEDIUM",
            "topic": "ML Pipeline Hygiene",
            "expectedAreas": ["Train/test split before fitting transforms", "Target leakage detection", "Pipeline reproducibility"],
        },
        {
            "question": "Which evaluation metrics would you prioritize over raw accuracy on an imbalanced classification problem, and why?",
            "difficulty": "MEDIUM",
            "topic": "Model Evaluation",
            "expectedAreas": ["Precision vs Recall trade-off", "F1-score", "ROC-AUC / PR-AUC"],
        },
        {
            "question": "Walk through how you design chunking, embedding normalization, and retrieval thresholds in a RAG system.",
            "difficulty": "MEDIUM",
            "topic": "RAG Architecture",
            "expectedAreas": ["Overlapping chunks", "Cosine similarity", "Hallucination mitigation"],
        },
    ],
    "Data Scientist": [
        {
            "question": "How do you design an A/B test, select sample size, and avoid peeking errors before making a product decision?",
            "difficulty": "MEDIUM",
            "topic": "Experimentation & Statistics",
            "expectedAreas": ["Hypothesis formulation", "Statistical power", "Significance & stopping rules"],
        },
        {
            "question": "Compare L1 (Lasso) and L2 (Ridge) regularization and explain when each is preferable.",
            "difficulty": "MEDIUM",
            "topic": "Regularization",
            "expectedAreas": ["Feature selection sparsity", "Weight shrinkage", "Multicollinearity"],
        },
    ],
    "Data Analyst": [
        {
            "question": "Explain the difference between ROW_NUMBER(), RANK(), and DENSE_RANK() in SQL with a practical reporting example.",
            "difficulty": "EASY",
            "topic": "SQL Window Functions",
            "expectedAreas": ["Tie handling", "Partitioning", "Top-N per group query"],
        },
        {
            "question": "How would you investigate a sudden 15% drop in daily active users shown on an analytics dashboard?",
            "difficulty": "MEDIUM",
            "topic": "Root-Cause Analysis",
            "expectedAreas": ["Tracking/pipeline sanity check", "Segment breakdown", "External/product change hypotheses"],
        },
    ],
    "Frontend Developer": [
        {
            "question": "How does React decide when to re-render a component, and when should you use memoization carefully?",
            "difficulty": "MEDIUM",
            "topic": "React Rendering",
            "expectedAreas": ["State & prop updates", "useMemo/useCallback costs", "Key stability"],
        },
        {
            "question": "How do you handle API loading, validation, and authentication expiry states cleanly in a React SPA?",
            "difficulty": "MEDIUM",
            "topic": "Frontend Architecture",
            "expectedAreas": ["Axios interceptors", "Disabled submit guards", "Protected routing"],
        },
    ],
    "DEFAULT_TECH": [
        {
            "question": "Compare REST API stateless authentication using JWTs against server-side sessions, including security trade-offs.",
            "difficulty": "MEDIUM",
            "topic": "API Security & Auth",
            "expectedAreas": ["Stateless verification", "Token expiration/revocation", "XSS/CSRF considerations"],
        },
        {
            "question": "How do database indexes accelerate read queries, and what write/storage costs do they introduce?",
            "difficulty": "MEDIUM",
            "topic": "DBMS & Indexing",
            "expectedAreas": ["B-Tree lookups", "Write amplification", "Composite index column order"],
        },
        {
            "question": "When choosing between an array/list, hash map, or balanced tree/heap, what workload characteristics guide your choice?",
            "difficulty": "EASY",
            "topic": "Data Structures",
            "expectedAreas": ["Lookup vs ordering complexity", "Memory locality", "Insertion/deletion cost"],
        },
        {
            "question": "Explain how you structure exception handling and input validation in a production backend service.",
            "difficulty": "MEDIUM",
            "topic": "Backend Engineering",
            "expectedAreas": ["DTO boundary validation", "Centralized error mapping", "No secret/stacktrace leaks"],
        },
    ],
}

HR_BEHAVIORAL_FALLBACKS: list[dict[str, Any]] = [
    {
        "question": "Tell me about a time you resolved a disagreement in a team project while meeting an important deadline.",
        "difficulty": "MEDIUM",
        "topic": "Teamwork & Conflict",
        "expectedAreas": ["STAR structure", "Objective trade-offs", "Respectful outcome"],
    },
    {
        "question": "Describe the most challenging technical bug you debugged recently and what process led you to the root cause.",
        "difficulty": "MEDIUM",
        "topic": "Problem Solving & Ownership",
        "expectedAreas": ["Systematic reproduction", "Root cause verification", "Preventive testing"],
    },
    {
        "question": "How do you prioritize learning new technologies alongside core fundamentals when preparing for engineering roles?",
        "difficulty": "EASY",
        "topic": "Growth & Motivation",
        "expectedAreas": ["Clear goal setting", "Hands-on practice", "Consistency"],
    },
]


class MalformedAiOutputError(RuntimeError):
    """Raised when the LLM returns invalid or unparseable structured JSON after retry."""


class InterviewAiEngine:
    """Generates interview questions, answer evaluations, and final session reports via configured LLM."""

    def __init__(self, llm_client: LlmClient | None = None) -> None:
        self.llm_client = llm_client or LlmClient()

    def generate_question(
        self,
        interview_type: str,
        target_role: str,
        question_number: int,
        total_questions: int,
        previous_questions: list[str] | None = None,
        previous_answers: list[str] | None = None,
        user_context: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
        norm_type = self._normalize_type(interview_type)
        norm_role = self._normalize_role(target_role)
        prev_qs = list(previous_questions or [])
        prev_ans = list(previous_answers or [])

        self.llm_client.validate_configured()

        user_prompt = build_question_prompt(
            interview_type=norm_type,
            target_role=norm_role,
            question_number=question_number,
            total_questions=total_questions,
            previous_questions=prev_qs,
            previous_answers=prev_ans,
            user_context=user_context,
        )

        # Try initial generation (retry at most once on malformed JSON or duplicate question).
        raw = self.llm_client.generate(QUESTION_SYSTEM_PROMPT, [{"role": "user", "content": user_prompt}])
        parsed = self._try_parse_question(raw)

        if parsed is None:
            retry_prompt = build_question_prompt(
                interview_type=norm_type,
                target_role=norm_role,
                question_number=question_number,
                total_questions=total_questions,
                previous_questions=prev_qs,
                previous_answers=prev_ans,
                user_context=user_context,
                avoid_duplicate_hint="Return ONLY valid JSON matching the exact schema with keys: question, difficulty, topic, expectedAreas.",
            )
            raw_retry = self.llm_client.generate(QUESTION_SYSTEM_PROMPT, [{"role": "user", "content": retry_prompt}])
            parsed = self._try_parse_question(raw_retry)
            if parsed is None:
                raise MalformedAiOutputError("AI returned malformed question JSON after retry")

        if self._is_duplicate_question(parsed["question"], prev_qs):
            retry_prompt = build_question_prompt(
                interview_type=norm_type,
                target_role=norm_role,
                question_number=question_number,
                total_questions=total_questions,
                previous_questions=prev_qs,
                previous_answers=prev_ans,
                user_context=user_context,
                avoid_duplicate_hint="Your previous suggestion duplicated an earlier question. Ask a completely different topic.",
            )
            raw_retry = self.llm_client.generate(QUESTION_SYSTEM_PROMPT, [{"role": "user", "content": retry_prompt}])
            parsed_retry = self._try_parse_question(raw_retry)
            if parsed_retry is not None and not self._is_duplicate_question(parsed_retry["question"], prev_qs):
                return parsed_retry
            return self._select_fallback_question(norm_type, norm_role, prev_qs)

        return parsed

    def evaluate_answer(
        self,
        interview_type: str,
        target_role: str,
        question: str,
        answer: str,
        topic: str | None = None,
        expected_areas: list[str] | None = None,
        user_context: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
        norm_type = self._normalize_type(interview_type)
        norm_role = self._normalize_role(target_role)
        cleaned_q = (question or "").strip()
        cleaned_a = (answer or "").strip()
        if not cleaned_q or not cleaned_a:
            raise ValueError("Question and answer must not be empty")

        self.llm_client.validate_configured()

        prompt = build_evaluation_prompt(
            interview_type=norm_type,
            target_role=norm_role,
            question=cleaned_q,
            answer=cleaned_a,
            topic=topic,
            expected_areas=list(expected_areas or []),
            user_context=user_context,
        )

        raw = self.llm_client.generate(EVALUATION_SYSTEM_PROMPT, [{"role": "user", "content": prompt}])
        parsed = self._try_parse_evaluation(raw)
        if parsed is None:
            retry_prompt = (
                prompt
                + "\n\nIMPORTANT: Output ONLY valid JSON with keys: score, strengths, weaknesses, feedback, improvement."
            )
            raw_retry = self.llm_client.generate(
                EVALUATION_SYSTEM_PROMPT, [{"role": "user", "content": retry_prompt}]
            )
            parsed = self._try_parse_evaluation(raw_retry)
            if parsed is None:
                raise MalformedAiOutputError("AI returned malformed evaluation JSON after retry")

        return parsed

    def generate_final_report(
        self,
        interview_type: str,
        target_role: str,
        qa_evaluations: list[dict[str, Any]],
        user_context: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
        norm_type = self._normalize_type(interview_type)
        norm_role = self._normalize_role(target_role)
        self.llm_client.validate_configured()

        if not qa_evaluations:
            return {
                "overallScore": 0,
                "strengths": ["Session initiated for targeted interview practice"],
                "weaknesses": ["No interview questions were answered before finishing"],
                "recommendations": [
                    f"Complete a full set of practice questions for {norm_role} to unlock detailed AI feedback."
                ],
            }

        scores = [int(item.get("score", 0)) for item in qa_evaluations]
        avg_score = max(0, min(100, round(sum(scores) / len(scores))))

        prompt = build_final_report_prompt(
            interview_type=norm_type,
            target_role=norm_role,
            computed_average_score=avg_score,
            qa_summaries=qa_evaluations,
            user_context=user_context,
        )

        raw = self.llm_client.generate(FINAL_REPORT_SYSTEM_PROMPT, [{"role": "user", "content": prompt}])
        parsed = self._try_parse_final_report(raw, avg_score)
        if parsed is None:
            retry_prompt = (
                prompt
                + "\n\nIMPORTANT: Output ONLY valid JSON with keys: overallScore, strengths, weaknesses, recommendations."
            )
            raw_retry = self.llm_client.generate(
                FINAL_REPORT_SYSTEM_PROMPT, [{"role": "user", "content": retry_prompt}]
            )
            parsed = self._try_parse_final_report(raw_retry, avg_score)
            if parsed is None:
                raise MalformedAiOutputError("AI returned malformed final report JSON after retry")

        return parsed

    @staticmethod
    def _normalize_type(interview_type: str) -> str:
        norm = (interview_type or "").strip().upper()
        if norm not in VALID_INTERVIEW_TYPES:
            raise ValueError(f"Unsupported interview type: {interview_type}")
        return norm

    @staticmethod
    def _normalize_role(target_role: str) -> str:
        norm = (target_role or "").strip()
        canonical = ROLE_LOOKUP.get(norm.lower())
        if not canonical:
            raise ValueError(f"Unsupported target role: {target_role}")
        return canonical

    @staticmethod
    def _extract_json_dict(raw_text: str) -> dict[str, Any] | None:
        text = (raw_text or "").strip()
        if not text:
            return None

        # Strip optional ```json ... ``` wrapper
        fence_match = re.search(r"```(?:json)?\s*(\{.*?\})\s*```", text, flags=re.DOTALL)
        candidate = fence_match.group(1) if fence_match else text
        if not fence_match and "{" in candidate and "}" in candidate:
            start = candidate.find("{")
            end = candidate.rfind("}") + 1
            candidate = candidate[start:end]

        try:
            loaded = json.loads(candidate)
            return loaded if isinstance(loaded, dict) else None
        except ValueError:
            return None

    def _try_parse_question(self, raw_text: str) -> dict[str, Any] | None:
        data = self._extract_json_dict(raw_text)
        if not data:
            return None

        question = str(data.get("question", "")).strip()
        if not question:
            return None

        difficulty = str(data.get("difficulty", "MEDIUM")).strip().upper()
        if difficulty not in {"EASY", "MEDIUM", "HARD"}:
            difficulty = "MEDIUM"

        topic = str(data.get("topic", "Core Concepts")).strip() or "Core Concepts"
        raw_areas = data.get("expectedAreas", [])
        if not isinstance(raw_areas, list):
            return None
        expected_areas = [str(item).strip() for item in raw_areas if str(item).strip()][:5]

        return {
            "question": question,
            "difficulty": difficulty,
            "topic": topic,
            "expectedAreas": expected_areas,
        }

    def _try_parse_evaluation(self, raw_text: str) -> dict[str, Any] | None:
        data = self._extract_json_dict(raw_text)
        if not data or "score" not in data:
            return None

        try:
            score = int(round(float(data["score"])))
        except (TypeError, ValueError):
            return None
        score = max(0, min(100, score))

        strengths = self._clean_string_list(data.get("strengths"), default=["Clear attempt at answering the prompt"])
        weaknesses = self._clean_string_list(data.get("weaknesses"), default=["Could include deeper concrete examples"])
        feedback = str(data.get("feedback", "")).strip()
        improvement = str(data.get("improvement", "")).strip()
        if not feedback or not improvement:
            return None

        return {
            "score": score,
            "strengths": strengths,
            "weaknesses": weaknesses,
            "feedback": feedback,
            "improvement": improvement,
        }

    def _try_parse_final_report(self, raw_text: str, deterministic_score: int) -> dict[str, Any] | None:
        data = self._extract_json_dict(raw_text)
        if not data:
            return None

        strengths = self._clean_string_list(data.get("strengths"), default=["Consistent completion of mock session"])
        weaknesses = self._clean_string_list(data.get("weaknesses"), default=["Opportunity to deepen technical details"])
        recommendations = self._clean_string_list(
            data.get("recommendations"),
            default=["Review core fundamentals and practice structured explanations."],
        )

        # Preserve deterministic arithmetic average for overallScore across answered evaluations.
        return {
            "overallScore": deterministic_score,
            "strengths": strengths,
            "weaknesses": weaknesses,
            "recommendations": recommendations,
        }

    @staticmethod
    def _clean_string_list(raw: Any, default: list[str]) -> list[str]:
        if not isinstance(raw, list):
            return default
        cleaned = [str(item).strip() for item in raw if str(item).strip()]
        return cleaned[:6] if cleaned else default

    @staticmethod
    def _normalize_for_dedup(text: str) -> str:
        return re.sub(r"[^a-z0-9]+", " ", text.lower()).strip()

    def _is_duplicate_question(self, candidate: str, previous_questions: list[str]) -> bool:
        norm_cand = self._normalize_for_dedup(candidate)
        cand_tokens = set(norm_cand.split())
        for prev in previous_questions:
            norm_prev = self._normalize_for_dedup(prev)
            if norm_cand == norm_prev:
                return True
            prev_tokens = set(norm_prev.split())
            if cand_tokens and prev_tokens:
                jaccard = len(cand_tokens & prev_tokens) / len(cand_tokens | prev_tokens)
                if jaccard >= 0.80:
                    return True
        return False

    def _select_fallback_question(
        self,
        interview_type: str,
        target_role: str,
        previous_questions: list[str],
    ) -> dict[str, Any]:
        candidates: list[dict[str, Any]] = []
        if interview_type in {"HR", "BEHAVIORAL"}:
            candidates.extend(HR_BEHAVIORAL_FALLBACKS)
            candidates.extend(TECHNICAL_FALLBACKS["DEFAULT_TECH"])
        else:
            candidates.extend(TECHNICAL_FALLBACKS.get(target_role, []))
            candidates.extend(TECHNICAL_FALLBACKS["DEFAULT_TECH"])
            if interview_type == "MIXED":
                candidates.extend(HR_BEHAVIORAL_FALLBACKS)

        for item in candidates:
            if not self._is_duplicate_question(item["question"], previous_questions):
                return dict(item)

        return {
            "question": f"Describe a real engineering trade-off you made in a {target_role} project and how you verified correctness.",
            "difficulty": "MEDIUM",
            "topic": "Engineering Trade-offs",
            "expectedAreas": ["Design rationale", "Testing/verification", "Outcome reflection"],
        }
