# CareerForge AI — Spring Boot Backend

## Architecture

```text
React (:5173)
  |
  v
Spring Boot (:8080)
  |
  +---> Supabase PostgreSQL (Auth & Persistence)
  |
  +---> HTTP (RestClient) ---> FastAPI (:8000) ---> XGBoost Model
```

Spring Boot acts as the main API gateway, handles JWT authentication, validates incoming payloads, and calls the FastAPI ML inference service over HTTP.

---

## Configuration

Set environment variables (see `.env.example`):

- `SUPABASE_DB_URL`
- `SUPABASE_DB_USERNAME`
- `SUPABASE_DB_PASSWORD`
- `JWT_SECRET`
- `JWT_EXPIRATION` (default `86400000`)
- `ML_SERVICE_URL` (default `http://localhost:8000`)

---

## Running Services

### 1. Start FastAPI ML Service (`ml/`)

```powershell
cd ..\ml
.\.venv\Scripts\Activate.ps1
uvicorn app:app --host 0.0.0.0 --port 8000
```

### 2. Start Spring Boot Backend (`backend/`)

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

---

## ML & Health Endpoints

- **Backend Health (Public):** `GET /api/health`
  - Response: `{"status": "UP", "service": "CareerForge Backend"}`
- **ML Service Health (Public):** `GET /api/health/ml`
  - Response: `{"status": "UP" | "DOWN", "service": "CareerForge ML Service"}`
- **Placement Readiness Prediction (JWT Required):** `POST /api/predictions/placement-readiness`

### Example Prediction Request (`POST /api/predictions/placement-readiness`)

Header: `Authorization: Bearer <JWT>`

```json
{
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
  "communication_score": 80
}
```

### Example Prediction Response

```json
{
  "status": "NEEDS_IMPROVEMENT",
  "readiness_score": 67.6,
  "confidence": 0.7913,
  "recommendations": [
    "Participate in timed coding contests to strengthen problem-solving speed and rating."
  ]
}
```

---

## Resume NLP + ATS Analyzer

> **Disclaimer:** **CareerForge ATS Compatibility Score is an internal heuristic score and is not an official score from any commercial ATS provider.**

### Purpose & Supported Files

Authenticated users can upload a text-based PDF resume (`application/pdf`, max **10 MB**) for Apache PDFBox text extraction, deterministic NLP analysis, and ATS compatibility scoring. Scanned image-only PDFs without extractable text, non-PDF files, empty files, and files over 10 MB are rejected with HTTP `400`.

### Endpoints (JWT Required)

- `POST /api/resumes/upload` (`multipart/form-data`, field `file`): extracts text, runs section/contact/skill/action-verb/quantification analysis, persists supported metadata (`user_id`, `file_name`, `file_url`, `resume_score`) to `resumes`, and returns the full analysis (never returning raw extracted text).
- `GET /api/resumes`: returns all saved resumes belonging to the authenticated user.
- `GET /api/resumes/{id}`: returns a saved resume if owned by the authenticated user, or HTTP `404` otherwise.
- `DELETE /api/resumes/{id}`: deletes a saved resume only if owned by the authenticated user (HTTP `404` otherwise).

### ATS Scoring Categories (0–100)

1. Contact & header (`0–10`)
2. Resume structure / sections (`0–20`)
3. Skills relevance (`0–20`)
4. Experience / projects quality (`0–15`)
5. Education (`0–10`)
6. Keywords & repetition check (`0–10`)
7. Formatting / readability (`0–10`)
8. Links / contact completeness (`0–5`)

### Security & Known Limitations

- Ownership is enforced strictly via `@AuthenticationPrincipal User` and `ResumeRepository.findByIdAndUserId(...)`; requests for another user's resume return `404 Not Found`.
- Extracted resume text and raw contact values (email/phone/URLs) are never logged or returned.
- No OCR is performed for image-based PDFs.
- Because the existing `resumes` schema only stores `file_name`, `file_url`, `resume_score`, and timestamps, detailed analysis breakdowns (`sections`, `skills`, `issues`, `recommendations`) are returned on upload and not yet persisted across `GET /api/resumes`.

---

## AI Job Matcher

> **Disclaimer:** **CareerForge Match Score is a CareerForge ranking metric and is NOT an official recruiter or ATS score. Sample jobs in `sample_jobs.json` are development sample postings and not live openings.**

### How Matching Works

1. **Semantic Matching:** Spring Boot sends the authenticated user's profile text (built from their latest analyzed resume text and normalized skills) and each job description to FastAPI `POST /api/v1/matching/job`, which computes cosine similarity using Sentence Transformers (`all-MiniLM-L6-v2`) and normalizes it to `0–100`.
2. **Explicit Skill Matching:** Student skills and job `requiredSkills` are normalized via the shared `SkillDictionary` (`JS` → `JavaScript`, `NodeJS` → `Node.js`, `ReactJS` → `React`, `Postgres` → `PostgreSQL`, `ML` → `Machine Learning`) to compute `matchingSkills`, `missingSkills`, and `skillScore`.
3. **Final Match Score Formula:**

```text
Final Match Score = 70% Semantic Similarity + 30% Explicit Skill Match
```

### Job Endpoints

- `GET /api/jobs?page=0&size=10` (Public): returns paginated sample job postings (`max size = 20`).
- `GET /api/jobs/{id}` (Public): returns one sample job posting.
- `GET /api/jobs/matches?limit=10` (JWT Required): ranks jobs for the authenticated user (`max limit = 20`), returning `matchScore`, `semanticScore`, `skillScore`, `matchingSkills`, `missingSkills`, explanation, and recommendations. Returns HTTP `400` if no resume has been uploaded/analyzed yet, and HTTP `503` if the ML service is unavailable.

## Step 10 — DSA Intelligence

The backend provides DSA progress tracking, topic normalization, weakness scoring, readiness analytics, weekly trend tracking, and deterministic practice recommendations without modifying the existing Supabase schema.

> **Disclaimer:** This is a deterministic CareerForge analytical scoring system, **not** an LLM prediction or scientifically validated assessment.

### DSA Data Model & Limitations

- **`dsa_progress` table (`DsaProgress` entity):** Existing Supabase schema stores per-user, per-topic aggregates (`problems_solved`, `problems_attempted`, `accuracy`, `average_time`, `updated_at`) with `UNIQUE (user_id, topic)`.
- **Per-problem attempt tracking:** Individual problem records (`problemName`, `topic`, `difficulty`, `solved`, `attempts`, `timeTakenMinutes`, `solvedAt`) are stored in memory inside `DsaService` per authenticated user while topic aggregates are simultaneously upserted into `dsa_progress`. If the server restarts or only aggregate rows exist in `dsa_progress`, analytics gracefully fall back to the persisted topic aggregates (difficulty breakdown and weekly trends require recorded problem attempts).

### Controlled Topic & Difficulty Taxonomy (`DsaTaxonomy`)

- **19 canonical topics:** `Arrays`, `Strings`, `Two Pointers`, `Sliding Window`, `Hashing`, `Stack`, `Queue`, `Linked List`, `Binary Search`, `Recursion`, `Backtracking`, `Trees`, `BST`, `Heap / Priority Queue`, `Graphs`, `Greedy`, `Dynamic Programming`, `Bit Manipulation`, `Sorting`.
- Aliases (e.g., `DP`, `DynamicProgramming`, `hashmap`, `pq`, `bfs`) normalize to canonical names; invalid topics or difficulties throw HTTP `400` (`InvalidDsaInputException`).
- Difficulties normalize to `EASY`, `MEDIUM`, or `HARD`.

### Weakness & Readiness Formulas (`DsaAnalyticsService`)

- **Topic Weakness Score (`0–100`):**
  - Solve failure penalty (`45 * (1 - solveRate)`)
  - Time penalty (`25 * min(avgTime / 60, 1)`)
  - Attempt penalty (`15 * min(max(avgAttempts - 1, 0) / 3, 1)`)
  - Recency penalty (`8` if no activity in last 14 days)
  - Low-volume penalty (`7 * (1 - min(solved / 5, 1))`)
  - Easy-only plateau penalty (`8` when >= 3 solved in topic and all are `EASY`)
  - Classification: `STRONG` (< 35), `MODERATE` (35–64), `WEAK` (>= 65)
- **DSA Readiness Score (`0–100`):**
  - Volume solved (`25 * min(solved / 100, 1)`)
  - Overall solve rate (`20 * (solveRate / 100)`)
  - Difficulty progression (`12 * min(medium / 35, 1)` + `8 * min(hard / 15, 1)`)
  - Topic coverage (`15 * min(distinctSolvedTopics / 10, 1)`)
  - Recent consistency (`10 * min(activeDaysLast14 / 7, 1)`)
  - Speed efficiency (`10 * (1 - min(max(avgTime - 15, 0) / 45, 1))`)
  - Readiness levels: `0–39 BEGINNER`, `40–59 DEVELOPING`, `60–79 GOOD`, `80–100 STRONG`.

### DSA Endpoints (All JWT Required, User-Scoped)

- `POST /api/dsa/problems`: records a problem attempt (`problemName`, `topic`, `difficulty`, `solved`, `attempts >= 1`, `timeTakenMinutes >= 0`), updates `dsa_progress`, and returns HTTP `201`.
- `GET /api/dsa/problems?topic=&difficulty=&solved=`: lists problem records for the authenticated user with optional topic, difficulty, and solved filters.
- `GET /api/dsa/summary`: returns total/solved/unsolved counts, Easy/Medium/Hard solved counts, solve rate, average time, streak days, DSA readiness score, readiness level, explanation, and weak topics.
- `GET /api/dsa/topics`: returns per-topic metrics (`totalProblems`, `solved`, `solveRate`, `averageTimeMinutes`, `averageAttempts`, `weaknessScore`, `status`: `INSUFFICIENT_DATA`/`STRONG`/`MODERATE`/`WEAK`, `weaknessReason`, and `recommendedDifficulty`). Single-attempt topics return `INSUFFICIENT_DATA` so topics are never flagged weak solely from insufficient history.
- `GET /api/dsa/recommendations`: returns prioritized deterministic recommendations (`HIGH`/`MEDIUM`/`LOW`, topic, target difficulty, problem count, reason, and actionable advice).
- `GET /api/dsa/trends`: returns Monday-anchored weekly `problemsAttempted`, `problemsSolved`, `easySolved`/`mediumSolved`/`hardSolved`, and `averageTimeMinutes`.

### Frontend Route

- Protected route `/dsa` renders the CareerForge **DSA Intelligence** experience (`frontend/src/pages/DsaIntelligence.jsx` backed by `frontend/src/services/dsaApi.js`).

## Step 11 — RAG Career Assistant

Spring Boot exposes a JWT-authenticated Career Assistant gateway that enriches user questions with minimal, user-scoped CareerForge analytics and delegates RAG retrieval + generation to FastAPI (`/api/v1/career/chat`).

### Spring Boot Career Assistant Flow

1. `POST /api/career/chat` validates `CareerChatRequest` (`message` required <= 2000 chars, optional `history` <= 10 turns, optional `topK` 1–10) for `@AuthenticationPrincipal User`.
2. `CareerContextService` builds minimal non-sensitive user context strictly scoped to `authenticatedUser.getId()` (DSA readiness & weak topics, latest Resume ATS score, verified/extracted skills, latest placement readiness score, and skill-aligned sample job titles—never passwords, emails, secrets, or raw resume dumps).
3. `CareerAssistantService` sends `{message, top_k, history, user_context}` to FastAPI `/api/v1/career/chat` using a dedicated `ragRestClient` (`rag.service.read-timeout-ms=25000`) and returns `{answer, sources, grounded, userContextUsed}`. Returns HTTP `503` if the ML/RAG service or configured LLM provider is unavailable.
4. Frontend protected route `/career-assistant` (`frontend/src/pages/CareerAssistant.jsx`, `frontend/src/services/careerAssistantApi.js`) provides a chat interface with starter prompts, keyboard shortcuts (`Enter` / `Shift+Enter`), grounded `Sources`, and personalization badges.

## Step 12 — AI Mock Interview

Spring Boot manages JWT-authenticated, ownership-enforced mock interview sessions backed by the existing `interviews` table (`Interview.java`) and FastAPI AI interview endpoints (`/api/v1/interview/*`).

### Interview Session Model & Security

- **Database Compatibility:** Reuses `interviews` (`id`, `user_id`, `interview_type`, `score`, `feedback`, `created_at`) without altering the schema. Active `IN_PROGRESS` session state is held in memory while completed reports are persisted as JSON in `interviews.feedback` alongside `interviews.score`.
- **Ownership & Validation:** Every `/api/interviews/*` endpoint scopes lookups to `@AuthenticationPrincipal User` (another user's ID returns `404`). Question counts are bounded to `3–10` (default `5`), types are restricted to `TECHNICAL`, `HR`, `BEHAVIORAL`, `MIXED`, roles are restricted to 9 controlled engineering/data roles, and submitting answers after completion is rejected with HTTP `400`.
- **Deterministic Performance Levels:** `0–39` → `NEEDS_MAJOR_IMPROVEMENT`, `40–59` → `DEVELOPING`, `60–74` → `GOOD`, `75–89` → `VERY_GOOD`, `90–100` → `EXCELLENT`.

### Endpoints & Frontend Routes

- `POST /api/interviews/start` (`201`): Validates type/role/questionCount, loads non-sensitive `CareerContextService` summary, generates question 1, returns session details.
- `POST /api/interviews/{id}/answer` (`200`): Evaluates answer and generates the next non-duplicate question if remaining.
- `POST /api/interviews/{id}/finish` (`200`): Calculates overall average score, generates strengths/weaknesses/recommendations, marks `COMPLETED`, and persists the report.
- `GET /api/interviews` & `GET /api/interviews/{id}` (`200`): Lists user history and returns full reports.
- **Frontend Routes:** Protected `/mock-interview` and `/mock-interview/history`. Configuration uses `AI_SERVICE_URL` (falling back to `ML_SERVICE_URL`).
