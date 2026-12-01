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

---

## RAG Career Assistant (Step 11)

CareerForge AI includes a modular **Retrieval-Augmented Generation (RAG) Career Assistant** that grounds placement, DSA, resume, interview, and career advice in curated knowledge documents plus user-scoped CareerForge analytics:

- **Flow:** React (`/career-assistant`) → Spring Boot (`POST /api/career/chat`, JWT-authenticated) → FastAPI (`POST /api/v1/career/chat`) → Query Embedding (`all-MiniLM-L6-v2`) → FAISS Retrieval → Grounded Prompt + Configured LLM → Response with `Sources`
- **Knowledge Base Structure:** 25 concise Markdown files organized under `ml/knowledge_base/{placement,dsa,resume,interview,career}/`
- **Ingestion & Chunking Pipeline:** `ml/scripts/ingest_knowledge_base.py` loads and cleans documents, splits into overlapping chunks (`chunk_size=550`, `overlap=100`) with metadata (`document`, `category`, `topic`, `source`, `chunk_index`), encodes with `SentenceTransformer("all-MiniLM-L6-v2")` (`384`-dim normalized vectors), and stores FAISS `IndexFlatIP` (`ml/vector_store/index.faiss`) + `ml/vector_store/metadata.json`.
- **Retrieval:** Normalized cosine similarity via FAISS (`top_k=5` default) filtering out low-similarity chunks below `RAG_MIN_SCORE` (`0.22`).
- **Configurable LLM Provider:** Driven by `LLM_PROVIDER`, `LLM_MODEL`, `LLM_API_KEY`, optional `LLM_BASE_URL`, and `LLM_TIMEOUT_SECONDS` (never hardcoded). Returns HTTP `503` gracefully if unconfigured.
- **Endpoints & Frontend Route:**
  - FastAPI: `POST /api/v1/career/chat`
  - Spring Boot (JWT required): `POST /api/career/chat`
  - Frontend (protected): `/career-assistant`
- **Environment Variables:** See [`ml/.env.example`](ml/.env.example) (`LLM_PROVIDER`, `LLM_MODEL`, `LLM_API_KEY`, `LLM_BASE_URL`, `RAG_TOP_K`, `RAG_MIN_SCORE`, `RAG_VECTOR_STORE_PATH`, `RAG_EMBEDDING_MODEL`) and [`backend/.env.example`](backend/.env.example) (`ML_SERVICE_URL`).

### Rebuild the RAG Knowledge Base Index

```powershell
cd ml
.\.venv\Scripts\python.exe scripts\ingest_knowledge_base.py
```

---

## AI Mock Interview (Step 12)

CareerForge AI includes an interactive, ownership-scoped **AI Mock Interview** workflow:

- **Flow:** React (`/mock-interview`, `/mock-interview/history`) → Spring Boot (`/api/interviews/*`, JWT-authenticated) → FastAPI (`/api/v1/interview/*`) → Structured JSON LLM Output (`question`, `evaluate`, `final-report`).
- **Supported Types:** `TECHNICAL`, `HR`, `BEHAVIORAL`, `MIXED`.
- **Supported Target Roles:** `Software Engineer`, `Full Stack Developer`, `Java Developer`, `Python Developer`, `AI/ML Engineer`, `Data Analyst`, `Data Scientist`, `Backend Developer`, `Frontend Developer`.
- **Session Limits & Scoring:** `3–10` questions (default `5`), max answer length `5000` chars, single retry on malformed JSON or duplicate question with curated non-duplicate fallback, deterministic arithmetic overall score mapped to `NEEDS_MAJOR_IMPROVEMENT` (`0–39`), `DEVELOPING` (`40–59`), `GOOD` (`60–74`), `VERY_GOOD` (`75–89`), and `EXCELLENT` (`90–100`).
- **Environment Variables:** Uses the configured LLM settings in [`ml/.env.example`](ml/.env.example) (`LLM_PROVIDER`, `LLM_MODEL`, `LLM_API_KEY`, optional `LLM_BASE_URL`) and `AI_SERVICE_URL` / `ML_SERVICE_URL` in [`backend/.env.example`](backend/.env.example).
