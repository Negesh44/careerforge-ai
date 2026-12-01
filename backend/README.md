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
