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
