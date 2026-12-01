"""Prompt builders enforcing structured JSON outputs for AI mock interviews."""

from typing import Any

QUESTION_SYSTEM_PROMPT = """You are an experienced technical and career interviewer conducting a realistic mock interview for CareerForge AI.

Rules:
1. Generate ONE focused, realistic interview question aligned strictly with the requested interview_type and target_role.
2. NEVER repeat or lightly paraphrase any question in previous_questions.
3. Personalize thoughtfully using user_context (skills, weak DSA topics, projects, readiness) when relevant to the role, without asking for passwords, secrets, or sensitive personal data.
4. Respond ONLY with a valid JSON object matching this exact schema (no prose outside JSON, no markdown):
{
  "question": "Clear, single interview question string",
  "difficulty": "EASY | MEDIUM | HARD",
  "topic": "Concise topic name",
  "expectedAreas": ["Key concept 1", "Key concept 2", "Key concept 3"]
}"""

EVALUATION_SYSTEM_PROMPT = """You are a constructive, rigorous interviewer evaluating a candidate's mock interview response.

Scoring prioritization:
- For TECHNICAL rounds: prioritize technical correctness, algorithmic/architectural depth, trade-offs, and precision.
- For HR and BEHAVIORAL rounds: prioritize relevance, STAR structure (Situation, Task, Action, Result), clarity, ownership, and concrete examples.
- For MIXED rounds: balance both technical reasoning and communication clarity.

Rules:
1. Do NOT invent resume credentials or company-specific policies.
2. Keep feedback concise, specific, and practical.
3. Respond ONLY with a valid JSON object matching this exact schema (no prose outside JSON, no markdown):
{
  "score": 78,
  "strengths": ["Concrete strength 1", "Concrete strength 2"],
  "weaknesses": ["Specific gap 1"],
  "feedback": "Concise 1-3 sentence evaluation.",
  "improvement": "Specific actionable next step to improve this answer."
}"""

FINAL_REPORT_SYSTEM_PROMPT = """You are an interview coach summarizing a completed mock interview session.

Rules:
1. Synthesize overall patterns across all answered questions accurately without inventing answers that were not given.
2. Provide practical, role-relevant strengths, weak areas, and improvement recommendations.
3. Respond ONLY with a valid JSON object matching this exact schema (no prose outside JSON, no markdown):
{
  "overallScore": 75,
  "strengths": ["Session strength 1", "Session strength 2"],
  "weaknesses": ["Session weakness 1", "Session weakness 2"],
  "recommendations": ["Actionable recommendation 1", "Actionable recommendation 2", "Actionable recommendation 3"]
}"""


def format_user_context_block(user_context: dict[str, Any] | None) -> str:
    if not user_context:
        return "No additional CareerForge profile summary supplied."

    lines: list[str] = []
    if user_context.get("skills"):
        lines.append(f"- Skills: {', '.join(str(s) for s in user_context['skills'][:20])}")
    if user_context.get("weak_dsa_topics"):
        lines.append(f"- Weak DSA Topics: {', '.join(str(t) for t in user_context['weak_dsa_topics'][:10])}")
    if user_context.get("dsa_readiness_score") is not None:
        lines.append(
            f"- DSA Readiness: {user_context.get('dsa_readiness_score')}/100 "
            f"({user_context.get('dsa_readiness_level', 'N/A')})"
        )
    if user_context.get("resume_ats_score") is not None:
        lines.append(f"- Resume ATS Score: {user_context.get('resume_ats_score')}/100")
    if user_context.get("matched_job_roles"):
        lines.append(f"- Aligned Roles: {', '.join(str(r) for r in user_context['matched_job_roles'][:5])}")
    if user_context.get("projects_summary"):
        lines.append(f"- Projects Summary: {user_context.get('projects_summary')}")

    return "\n".join(lines) if lines else "No additional CareerForge profile summary supplied."


def build_question_prompt(
    interview_type: str,
    target_role: str,
    question_number: int,
    total_questions: int,
    previous_questions: list[str],
    previous_answers: list[str],
    user_context: dict[str, Any] | None,
    avoid_duplicate_hint: str | None = None,
) -> str:
    prev_block = "None yet."
    if previous_questions:
        items = []
        for idx, q in enumerate(previous_questions):
            ans = previous_answers[idx] if idx < len(previous_answers) else ""
            ans_snippet = (ans[:180] + "...") if len(ans) > 180 else ans
            items.append(f"{idx + 1}. Q: {q}\n   Candidate Answer Summary: {ans_snippet or 'N/A'}")
        prev_block = "\n".join(items)

    extra_rule = f"\nIMPORTANT RETRY INSTRUCTION: {avoid_duplicate_hint}" if avoid_duplicate_hint else ""
    return (
        f"Interview Type: {interview_type}\n"
        f"Target Role: {target_role}\n"
        f"Question Number: {question_number} of {total_questions}\n\n"
        f"Candidate CareerForge Context:\n{format_user_context_block(user_context)}\n\n"
        f"Previous Questions & Answers in This Session (DO NOT REPEAT):\n{prev_block}"
        f"{extra_rule}"
    )


def build_evaluation_prompt(
    interview_type: str,
    target_role: str,
    question: str,
    answer: str,
    topic: str | None,
    expected_areas: list[str],
    user_context: dict[str, Any] | None,
) -> str:
    areas_text = ", ".join(expected_areas) if expected_areas else "Role-appropriate clarity and depth"
    return (
        f"Interview Type: {interview_type}\n"
        f"Target Role: {target_role}\n"
        f"Question Topic: {topic or 'General'}\n"
        f"Expected Coverage Areas: {areas_text}\n\n"
        f"Candidate CareerForge Context:\n{format_user_context_block(user_context)}\n\n"
        f"Question Asked:\n{question}\n\n"
        f"Candidate Answer:\n{answer}"
    )


def build_final_report_prompt(
    interview_type: str,
    target_role: str,
    computed_average_score: int,
    qa_summaries: list[dict[str, Any]],
    user_context: dict[str, Any] | None,
) -> str:
    blocks = []
    for idx, item in enumerate(qa_summaries, start=1):
        blocks.append(
            f"{idx}. Topic: {item.get('topic', 'General')} | Score: {item.get('score', 0)}/100\n"
            f"   Q: {item.get('question', '')}\n"
            f"   Strengths: {', '.join(item.get('strengths', []))}\n"
            f"   Weaknesses: {', '.join(item.get('weaknesses', []))}"
        )
    history_text = "\n".join(blocks) if blocks else "No questions answered."

    return (
        f"Interview Type: {interview_type}\n"
        f"Target Role: {target_role}\n"
        f"Computed Average Score: {computed_average_score}/100\n\n"
        f"Candidate CareerForge Context:\n{format_user_context_block(user_context)}\n\n"
        f"Session Question Evaluations:\n{history_text}"
    )
