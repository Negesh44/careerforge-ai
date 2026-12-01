# CareerForge AI

CareerForge AI is structured as three completely separate, independently runnable applications within a single repository:

```text
careerforge-ai/
├── frontend/   # React + Vite web client
├── backend/    # Java + Spring Boot API server
├── ml/         # Python + FastAPI ML inference service
└── README.md
```

## Architecture

```text
React Frontend (frontend/)
      ↓
Spring Boot Backend (backend/)
      ↓
Supabase PostgreSQL
```

- **`frontend/` (Client Tier):** Single-page web application built with React, Vite, JavaScript, and Tailwind CSS, along with React Router, Axios, Recharts, Lucide React, and Framer Motion. Runs independently on port `5173`.
- **`backend/` (Application & API Tier):** Spring Boot (Maven, Java 21) service using Spring Web, Spring Security (skeleton), Spring Data JPA / Hibernate, PostgreSQL JDBC driver, Bean Validation, and Lombok. Connects to Supabase PostgreSQL via environment variables (`SUPABASE_DB_URL`, `SUPABASE_DB_USERNAME`, `SUPABASE_DB_PASSWORD`). Runs independently on port `8080`.
- **`ml/` (ML Inference Tier):** Python FastAPI service with its own virtual environment (`.venv`) and dependencies (`fastapi`, `uvicorn`, `pandas`, `numpy`, `scikit-learn`, `xgboost`). Runs independently on port `8000`. ML models are not implemented yet.

Each application manages its own dependencies, runtime, and configuration so teams can develop, test, and deploy them separately.

---

## Database Schema (Supabase PostgreSQL)

The initial schema in `backend/src/main/resources/db/V1__initial_schema.sql` defines 9 tables with UUID primary keys, foreign-key constraints, timestamps, indexes, and Row Level Security (RLS) enabled:

- `users`, `resumes`, `skills`, `user_skills`, `jobs`, `job_skills`, `dsa_progress`, `interviews`, `predictions`

---

## Running Each Application Independently

### 1. Frontend (`frontend/`)

```bash
cd frontend
npm install
npm run dev
```

- Default URL: `http://localhost:5173`
- Production build: `npm run build`

### 2. Backend (`backend/`)

Set the Supabase PostgreSQL environment variables first (see `backend/.env.example`):

```powershell
$env:SUPABASE_DB_URL="jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require"
$env:SUPABASE_DB_USERNAME="postgres.<project-ref>"
$env:SUPABASE_DB_PASSWORD="<your-supabase-db-password>"

cd backend
.\mvnw.cmd spring-boot:run
```

- Default URL: `http://localhost:8080`
- Health check: `GET http://localhost:8080/api/health` -> `{"status":"UP","service":"CareerForge Backend"}`
- Run tests: `.\mvnw.cmd test`

### 3. ML Service (`ml/`)

Activate the virtual environment and start Uvicorn:

```powershell
cd ml
.\.venv\Scripts\Activate.ps1
uvicorn app:app --host 0.0.0.0 --port 8000
```

On macOS/Linux:

```bash
cd ml
source .venv/bin/activate
uvicorn app:app --host 0.0.0.0 --port 8000
```

- Default URL: `http://localhost:8000`
- Health check: `GET http://localhost:8000/health`
- Interactive docs: `http://localhost:8000/docs`
