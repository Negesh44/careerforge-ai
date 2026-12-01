# CareerForge AI — ML Placement Readiness Service

> **Synthetic Dataset Warning:**
> **The synthetic dataset (`data/raw/placement_readiness.csv`) is for development/testing only and must not be presented as real student placement data.**

---

## 1. Purpose

This module provides the first AI capability of CareerForge AI: **Placement Readiness Prediction**. Given measurable academic, DSA, development, interview, aptitude, resume, skill, experience, and communication indicators, the model predicts a student's readiness category (`NOT_READY`, `NEEDS_IMPROVEMENT`, or `PLACEMENT_READY`), calculates a 0–100 numerical `readiness_score`, and returns deterministic, feature-importance-ranked improvement recommendations.

## 2. Dataset Source

No real CareerForge user dataset is available yet. Rather than importing unrelated external datasets, `src/data_generation.py` generates a reproducible **5,000-record** synthetic dataset (`random_state = 42`) modeling correlated student preparation cohorts with realistic domain variance and boundary noise.

## 3. Synthetic Dataset Warning

The generated records in `ml/data/raw/placement_readiness.csv` and `ml/data/processed/placement_readiness_processed.csv` are **100% synthetic**. Metrics observed on this dataset reflect synthetic label alignment and do **not** measure real-world placement accuracy.

## 4. Features

The XGBoost classifier uses **21 input features** (`readiness_score` is excluded from model inputs to prevent target leakage):

| Category | Features |
|---|---|
| **Academic** | `cgpa`, `attendance_percentage`, `backlogs` |
| **DSA** | `dsa_problems_solved`, `dsa_easy_solved`, `dsa_medium_solved`, `dsa_hard_solved`, `dsa_contest_rating` |
| **Development** | `projects_count`, `major_projects_count`, `github_repositories`, `github_contributions` |
| **Interview** | `mock_interviews`, `average_interview_score` |
| **Aptitude** | `aptitude_tests_taken`, `aptitude_average_score` |
| **Resume** | `resume_ats_score` |
| **Skills** | `technical_skills_count`, `certifications_count` |
| **Experience** | `internships_count` |
| **Communication** | `communication_score` |

Targets:
- `placement_status` (`NOT_READY`, `NEEDS_IMPROVEMENT`, `PLACEMENT_READY`)
- `readiness_score` (0–100 numerical reference score)

## 5. Readiness Score Formula

The synthetic `readiness_score` (clamped to `[0, 100]`) is computed in `src/data_generation.py:compute_readiness_score`:

- **Academic (15%):** `10 * clip((cgpa - 5) / 5, 0, 1) + 5 * clip((attendance_percentage - 50) / 50, 0, 1)`
- **DSA (20%):** `7 * clip(dsa_problems_solved / 350, 0, 1) + 7 * clip((1.5 * dsa_medium_solved + 3 * dsa_hard_solved) / 220, 0, 1) + 6 * clip((dsa_contest_rating - 1200) / 800, 0, 1)`
- **Development (15%):** `4 * clip(projects_count / 8, 0, 1) + 6 * clip(major_projects_count / 3, 0, 1) + 2.5 * clip(github_repositories / 20, 0, 1) + 2.5 * clip(github_contributions / 600, 0, 1)`
- **Interview (15%):** `5 * clip(mock_interviews / 12, 0, 1) + 10 * clip(average_interview_score / 100, 0, 1)`
- **Aptitude (10%):** `3 * clip(aptitude_tests_taken / 15, 0, 1) + 7 * clip(aptitude_average_score / 100, 0, 1)`
- **Resume (10%):** `10 * clip(resume_ats_score / 100, 0, 1)`
- **Skills (5%):** `3 * clip(technical_skills_count / 12, 0, 1) + 2 * clip(certifications_count / 5, 0, 1)`
- **Experience (5%):** `5 * clip(internships_count / 2, 0, 1)`
- **Communication (5%):** `5 * clip(communication_score / 100, 0, 1)`
- **Backlogs Penalty:** `- min(backlogs * 6.0, 25.0)`

## 6. Label Thresholds

Synthetic class labels (`placement_status`) are assigned from `readiness_score + N(0, 3.0)` boundary noise:
- `0.00 – 49.99` → `NOT_READY`
- `50.00 – 69.99` → `NEEDS_IMPROVEMENT`
- `70.00 – 100.00` → `PLACEMENT_READY`

## 7. Training Process

1. `src/preprocessing.py` validates column presence, guards against `readiness_score` leakage, coerces numeric types, imputes missing values with medians, clips to domain bounds, removes duplicates, and encodes `placement_status`.
2. `split_dataset()` splits the 5,000 processed rows into **80% training (`4,000`)** and **20% held-out testing (`1,000`)** with `random_state=42` and stratification on `placement_status`.
3. Training class distribution (`NOT_READY`: `1,535`, `NEEDS_IMPROVEMENT`: `1,032`, `PLACEMENT_READY`: `1,433`) has imbalance ratio `0.672`, so balanced `sample_weight` is applied **only** during `fit()` on the training split. The test set is untouched.

## 8. Model Used

Baseline **`XGBClassifier`** (`xgboost==3.4.1`):
- `objective="multi:softprob"`, `num_class=3`, `eval_metric="mlogloss"`
- `n_estimators=250`, `max_depth=5`, `learning_rate=0.06`, `subsample=0.85`, `colsample_bytree=0.85`, `random_state=42`

## 9. Evaluation Metrics

Evaluated on the held-out test set (`1,000` samples):
- **Accuracy:** `0.9150`
- **Precision (macro / weighted):** `0.9067` / `0.9168`
- **Recall (macro / weighted):** `0.9092` / `0.9150`
- **F1-score (macro / weighted):** `0.9077` / `0.9156`
- **ROC-AUC OvR (macro / weighted):** `0.9831` / `0.9853`

Top 5 features by XGBoost gain importance:
1. `dsa_problems_solved` (`0.2827`)
2. `cgpa` (`0.1071`)
3. `backlogs` (`0.0634`)
4. `resume_ats_score` (`0.0588`)
5. `github_contributions` (`0.0523`)

## 10. Model Files

- `models/placement_readiness_xgb.json` — trained XGBoost model
- `models/preprocessing_metadata.joblib` — feature list, class names, medians, split metadata
- `models/evaluation_metrics.json` — full held-out test metrics and confusion matrix
- `models/confusion_matrix.png` — confusion matrix heatmap
- `models/feature_importance.json` — sorted feature importance & gain scores
- `models/feature_importance.png` — feature importance bar chart

## 11. How to Retrain

```powershell
cd ml
.\.venv\Scripts\Activate.ps1
python src/data_generation.py
python src/train.py
python src/evaluate.py
```

## 12. How to Run Prediction

Run the sample prediction CLI check:

```powershell
cd ml
.\.venv\Scripts\Activate.ps1
python src/predict.py
```

Or import in Python:

```python
from src.predict import predict_placement_readiness

result = predict_placement_readiness(student_features_dict)
```

## 13. Limitations

- Trained exclusively on synthetic data generated from domain heuristics.
- Explanations in `predict.py` use model feature importance paired with deterministic rules—not true per-sample SHAP attribution.
- No FastAPI inference endpoint or Spring Boot integration is wired yet (planned in later steps).

## 14. Future Improvement with Real/Consented Data

Replace or fine-tune using anonymized, consented historical student placement outcomes from CareerForge users, validate calibration against real hiring results, and optionally add SHAP-based per-prediction explanations.

---

## 15. FastAPI Inference Service

FastAPI is the ML inference service; Spring Boot will act as the main application backend. The ML service does **not** connect directly to Supabase or any database—Spring Boot passes student feature payloads to FastAPI and receives predictions back.

### Start the Service

```powershell
cd ml
.\.venv\Scripts\Activate.ps1
uvicorn app:app --host 0.0.0.0 --port 8000
```

### API Endpoints & Docs

- **Swagger UI:** `http://localhost:8000/docs`
- **OpenAPI Spec:** `http://localhost:8000/openapi.json`
- **Health Check:** `GET /health` → `{"status": "UP", "service": "CareerForge ML Service", "model": "placement_readiness_xgb"}`
- **Placement Readiness Prediction:** `POST /api/v1/predict/placement-readiness`

### Model Loading Behavior

- The XGBoost model (`ml/models/placement_readiness_xgb.json`, resolved relative to `ml/` rather than CWD) is loaded **once at application startup** via FastAPI `lifespan`, not per request.
- If the model file is missing, the service logs the error clearly without generating a fake model and returns HTTP `503` (`{"message": "ML model is currently unavailable"}`) on prediction requests.

### Input Validation Rules

Request payloads are validated strictly with Pydantic (`extra="forbid"`, returning HTTP `422` on invalid or missing fields without silent clamping):

- `cgpa`: `0 – 10`
- `attendance_percentage`, `average_interview_score`, `aptitude_average_score`, `resume_ats_score`, `communication_score`: `0 – 100`
- All counts and ratings (`backlogs`, `dsa_*`, `projects_count`, `major_projects_count`, `github_*`, `mock_interviews`, `aptitude_tests_taken`, `technical_skills_count`, `certifications_count`, `internships_count`): `>= 0`

### Example Request (`POST /api/v1/predict/placement-readiness`)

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

### Example Response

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

### Run API Tests

```powershell
cd ml
.\.venv\Scripts\pytest.exe -v
```

---

## 16. Semantic Job Matcher (`all-MiniLM-L6-v2`)

### Model & Endpoint

- **Model:** Sentence Transformers `all-MiniLM-L6-v2` loaded once at startup via `lifespan` (`ml/src/job_matcher.py`), with an in-memory LRU embedding cache for repeated job descriptions.
- **Health Check:** `GET /health` reports `matcher: "all-MiniLM-L6-v2"` and `matcher_status: "UP" | "DOWN"`.
- **Job Matching Endpoint:** `POST /api/v1/matching/job`
  - Request: `{"profile_text": "...", "job_description": "..."}` (both non-empty; empty strings return HTTP `422`).
  - Response: `{"similarity_score": 0.0–1.0, "match_percentage": 0.0–100.0}` calculated as clamped cosine similarity `max(0.0, min(1.0, cosine(profile_emb, job_emb)))` × `100`.
  - Returns HTTP `503` (`{"message": "Job matching model is currently unavailable"}`) if the transformer model is unavailable.

---

## 17. Career Assistant RAG (`ml/src/rag/` & `ml/vector_store/`)

### Architecture

1. **Knowledge Base (`ml/knowledge_base/`):** 25 curated Markdown documents across `placement/`, `dsa/`, `resume/`, `interview/`, and `career/`.
2. **Chunking & Ingestion (`ml/scripts/ingest_knowledge_base.py`):** Loads and cleans Markdown docs, splits them into overlapping context windows (`chunk_size=550`, `overlap=100`) with metadata (`document`, `category`, `topic`, `source`, `chunk_index`), embeds once via `SentenceTransformer('all-MiniLM-L6-v2')` (`384`-dim L2-normalized vectors), and writes FAISS `IndexFlatIP` (`ml/vector_store/index.faiss`) + `ml/vector_store/metadata.json`.
3. **Retrieval:** Encodes user query with the shared `all-MiniLM-L6-v2` model, performs cosine similarity retrieval (`top_k=5` default), and filters out low-relevance matches below `RAG_MIN_SCORE` (`0.22`).
4. **Grounded Prompt & Configurable LLM (`ml/src/rag/llm_client.py`):** Builds grounded prompts distinguishing general career guidance from supplied CareerForge user analytics. LLM provider is driven strictly by environment variables (`LLM_PROVIDER`, `LLM_MODEL`, `LLM_API_KEY`, optional `LLM_BASE_URL`); if unconfigured, `/api/v1/career/chat` fails gracefully with HTTP `503`.

### Rebuild Knowledge Base Index

```powershell
cd ml
.\.venv\Scripts\python.exe scripts\ingest_knowledge_base.py
```

### RAG Endpoint & Environment Variables

- **Endpoint:** `POST /api/v1/career/chat`
  - Request: `{"message": "...", "top_k": 5, "history": [...], "user_context": {...}}`
  - Response: `{"answer": "...", "sources": [{"document": "...", "topic": "...", "category": "...", "source": "...", "score": 0.82}]}`
- **Environment Variables (`ml/.env.example`):**
  - `LLM_PROVIDER` (`openai`, `openai_compatible`, `groq`, `gemini`, `anthropic`, or `ollama`)
  - `LLM_MODEL`, `LLM_API_KEY`, optional `LLM_BASE_URL`, `LLM_TIMEOUT_SECONDS`
  - `RAG_TOP_K`, `RAG_MIN_SCORE`, `RAG_VECTOR_STORE_PATH`, `RAG_EMBEDDING_MODEL`

---

## 18. AI Mock Interview (`ml/src/interview/`)

- **Endpoints:**
  - `POST /api/v1/interview/question`: Generates a structured JSON question (`question`, `difficulty`, `topic`, `expectedAreas`) tailored to `interview_type`, `target_role`, `user_context`, and previous session Q&A while avoiding duplicates (retries once, then selects a role-appropriate fallback).
  - `POST /api/v1/interview/evaluate`: Returns structured JSON feedback (`score` `0–100`, `strengths`, `weaknesses`, `feedback`, `improvement`), prioritizing technical correctness for technical rounds and STAR/clarity for HR/behavioral rounds.
  - `POST /api/v1/interview/final-report`: Computes deterministic arithmetic `overallScore` across answered evaluations and synthesizes `strengths`, `weaknesses`, and `recommendations`.
- **Error Handling:** Returns HTTP `503` if the LLM provider env vars are not configured, and HTTP `502` if structured JSON remains malformed after a single retry.

