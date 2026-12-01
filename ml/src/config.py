from pathlib import Path

ML_ROOT = Path(__file__).resolve().parent.parent
DATA_RAW_PATH = ML_ROOT / "data" / "raw" / "placement_readiness.csv"
DATA_PROCESSED_PATH = ML_ROOT / "data" / "processed" / "placement_readiness_processed.csv"
MODELS_DIR = ML_ROOT / "models"
MODEL_PATH = MODELS_DIR / "placement_readiness_xgb.json"
PREPROCESSING_METADATA_PATH = MODELS_DIR / "preprocessing_metadata.joblib"
EVALUATION_METRICS_PATH = MODELS_DIR / "evaluation_metrics.json"
CONFUSION_MATRIX_PATH = MODELS_DIR / "confusion_matrix.png"
FEATURE_IMPORTANCE_JSON_PATH = MODELS_DIR / "feature_importance.json"
FEATURE_IMPORTANCE_PNG_PATH = MODELS_DIR / "feature_importance.png"

RANDOM_SEED = 42
DEFAULT_NUM_RECORDS = 5000

TARGET_COLUMN = "placement_status"
SCORE_COLUMN = "readiness_score"

CLASS_NAMES = [
    "NOT_READY",
    "NEEDS_IMPROVEMENT",
    "PLACEMENT_READY",
]

FEATURE_COLUMNS = [
    # Academic
    "cgpa",
    "attendance_percentage",
    "backlogs",
    # DSA
    "dsa_problems_solved",
    "dsa_easy_solved",
    "dsa_medium_solved",
    "dsa_hard_solved",
    "dsa_contest_rating",
    # Development
    "projects_count",
    "major_projects_count",
    "github_repositories",
    "github_contributions",
    # Interview
    "mock_interviews",
    "average_interview_score",
    # Aptitude
    "aptitude_tests_taken",
    "aptitude_average_score",
    # Resume
    "resume_ats_score",
    # Skills
    "technical_skills_count",
    "certifications_count",
    # Experience
    "internships_count",
    # Communication
    "communication_score",
]

FEATURE_BOUNDS = {
    "cgpa": (0.0, 10.0),
    "attendance_percentage": (0.0, 100.0),
    "backlogs": (0, 20),
    "dsa_problems_solved": (0, 5000),
    "dsa_easy_solved": (0, 3000),
    "dsa_medium_solved": (0, 2000),
    "dsa_hard_solved": (0, 1000),
    "dsa_contest_rating": (0, 4000),
    "projects_count": (0, 100),
    "major_projects_count": (0, 50),
    "github_repositories": (0, 500),
    "github_contributions": (0, 20000),
    "mock_interviews": (0, 200),
    "average_interview_score": (0.0, 100.0),
    "aptitude_tests_taken": (0, 500),
    "aptitude_average_score": (0.0, 100.0),
    "resume_ats_score": (0.0, 100.0),
    "technical_skills_count": (0, 100),
    "certifications_count": (0, 100),
    "internships_count": (0, 20),
    "communication_score": (0.0, 100.0),
}
