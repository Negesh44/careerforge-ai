"""Synthetic student placement-readiness dataset generator for CareerForge AI.

IMPORTANT:
This script generates synthetic development data only. It must NOT be treated
as real student placement records.
"""

from pathlib import Path
import sys

import numpy as np
import pandas as pd

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.config import (  # noqa: E402
    CLASS_NAMES,
    DATA_RAW_PATH,
    DEFAULT_NUM_RECORDS,
    FEATURE_COLUMNS,
    RANDOM_SEED,
    SCORE_COLUMN,
    TARGET_COLUMN,
)


def compute_readiness_score(df: pd.DataFrame) -> np.ndarray:
    """Compute the documented 0-100 synthetic readiness score from student features.

    Weights:
        Academic:       15% (10% CGPA + 5% Attendance)
        DSA:            20% (7% total solved + 7% medium/hard depth + 6% contest rating)
        Development:    15% (4% total projects + 6% major projects + 5% GitHub activity)
        Interview:      15% (5% mock interviews + 10% interview score)
        Aptitude:       10% (3% tests taken + 7% aptitude average score)
        Resume:         10% (10% resume ATS score)
        Skills:          5% (3% technical skills + 2% certifications)
        Experience:      5% (5% internships)
        Communication:   5% (5% communication score)
    Penalty:
        Backlogs subtract min(backlogs * 6.0, 25.0) points.
    """
    cgpa_norm = np.clip((df["cgpa"].to_numpy(dtype=float) - 5.0) / 5.0, 0.0, 1.0)
    attendance_norm = np.clip((df["attendance_percentage"].to_numpy(dtype=float) - 50.0) / 50.0, 0.0, 1.0)
    academic_pts = 10.0 * cgpa_norm + 5.0 * attendance_norm

    dsa_solved_norm = np.clip(df["dsa_problems_solved"].to_numpy(dtype=float) / 350.0, 0.0, 1.0)
    dsa_depth_raw = df["dsa_medium_solved"].to_numpy(dtype=float) * 1.5 + df["dsa_hard_solved"].to_numpy(dtype=float) * 3.0
    dsa_depth_norm = np.clip(dsa_depth_raw / 220.0, 0.0, 1.0)
    dsa_rating_norm = np.clip((df["dsa_contest_rating"].to_numpy(dtype=float) - 1200.0) / 800.0, 0.0, 1.0)
    dsa_pts = 7.0 * dsa_solved_norm + 7.0 * dsa_depth_norm + 6.0 * dsa_rating_norm

    projects_norm = np.clip(df["projects_count"].to_numpy(dtype=float) / 8.0, 0.0, 1.0)
    major_projects_norm = np.clip(df["major_projects_count"].to_numpy(dtype=float) / 3.0, 0.0, 1.0)
    github_repo_norm = np.clip(df["github_repositories"].to_numpy(dtype=float) / 20.0, 0.0, 1.0)
    github_contrib_norm = np.clip(df["github_contributions"].to_numpy(dtype=float) / 600.0, 0.0, 1.0)
    dev_pts = 4.0 * projects_norm + 6.0 * major_projects_norm + 2.5 * github_repo_norm + 2.5 * github_contrib_norm

    mock_count_norm = np.clip(df["mock_interviews"].to_numpy(dtype=float) / 12.0, 0.0, 1.0)
    interview_score_norm = np.clip(df["average_interview_score"].to_numpy(dtype=float) / 100.0, 0.0, 1.0)
    interview_pts = 5.0 * mock_count_norm + 10.0 * interview_score_norm

    apt_count_norm = np.clip(df["aptitude_tests_taken"].to_numpy(dtype=float) / 15.0, 0.0, 1.0)
    apt_score_norm = np.clip(df["aptitude_average_score"].to_numpy(dtype=float) / 100.0, 0.0, 1.0)
    aptitude_pts = 3.0 * apt_count_norm + 7.0 * apt_score_norm

    resume_pts = 10.0 * np.clip(df["resume_ats_score"].to_numpy(dtype=float) / 100.0, 0.0, 1.0)

    skills_norm = np.clip(df["technical_skills_count"].to_numpy(dtype=float) / 12.0, 0.0, 1.0)
    certs_norm = np.clip(df["certifications_count"].to_numpy(dtype=float) / 5.0, 0.0, 1.0)
    skills_pts = 3.0 * skills_norm + 2.0 * certs_norm

    experience_pts = 5.0 * np.clip(df["internships_count"].to_numpy(dtype=float) / 2.0, 0.0, 1.0)
    communication_pts = 5.0 * np.clip(df["communication_score"].to_numpy(dtype=float) / 100.0, 0.0, 1.0)

    backlog_penalty = np.minimum(df["backlogs"].to_numpy(dtype=float) * 6.0, 25.0)

    raw_score = (
        academic_pts
        + dsa_pts
        + dev_pts
        + interview_pts
        + aptitude_pts
        + resume_pts
        + skills_pts
        + experience_pts
        + communication_pts
        - backlog_penalty
    )
    return np.round(np.clip(raw_score, 0.0, 100.0), 2)


def assign_placement_status(readiness_scores: np.ndarray, rng: np.random.Generator) -> np.ndarray:
    """Map readiness scores to class labels with controlled boundary noise."""
    boundary_noise = rng.normal(0.0, 3.0, size=len(readiness_scores))
    perturbed = np.clip(readiness_scores + boundary_noise, 0.0, 100.0)

    labels = np.where(
        perturbed < 50.0,
        CLASS_NAMES[0],
        np.where(perturbed < 70.0, CLASS_NAMES[1], CLASS_NAMES[2]),
    )
    return labels


def generate_synthetic_dataset(
    n_records: int = DEFAULT_NUM_RECORDS,
    seed: int = RANDOM_SEED,
) -> pd.DataFrame:
    """Generate a reproducible synthetic placement readiness dataset."""
    rng = np.random.default_rng(seed)

    # Latent preparation profile across low, mid, and high readiness cohorts
    cohort = rng.choice([0, 1, 2], size=n_records, p=[0.30, 0.40, 0.30])
    cohort_means = np.array([0.28, 0.56, 0.82])
    latent = np.clip(cohort_means[cohort] + rng.normal(0.0, 0.12, size=n_records), 0.02, 0.99)

    # Academic
    cgpa = np.round(np.clip(5.2 + 4.4 * latent + rng.normal(0.0, 0.65, size=n_records), 4.0, 10.0), 2)
    attendance_percentage = np.round(
        np.clip(58.0 + 38.0 * latent + rng.normal(0.0, 7.0, size=n_records), 45.0, 100.0), 1
    )
    backlog_lambda = np.clip(2.4 * (1.0 - latent) ** 1.7, 0.03, 3.5)
    backlogs = np.clip(rng.poisson(backlog_lambda), 0, 6).astype(int)

    # DSA
    dsa_factor = np.clip(latent + rng.normal(0.0, 0.14, size=n_records), 0.0, 1.0)
    dsa_easy_solved = np.clip(np.round(15 + 180 * dsa_factor + rng.normal(0.0, 18, size=n_records)), 0, 250).astype(int)
    dsa_medium_solved = np.clip(
        np.round(5 + 145 * (dsa_factor ** 1.25) + rng.normal(0.0, 16, size=n_records)), 0, 200
    ).astype(int)
    dsa_hard_solved = np.clip(
        np.round(50 * (dsa_factor ** 1.9) + rng.normal(0.0, 6, size=n_records)), 0, 80
    ).astype(int)
    dsa_problems_solved = (dsa_easy_solved + dsa_medium_solved + dsa_hard_solved).astype(int)
    dsa_contest_rating = np.clip(
        np.round(1150 + 900 * dsa_factor + rng.normal(0.0, 95, size=n_records)), 1000, 2400
    ).astype(int)

    # Development
    dev_factor = np.clip(latent + rng.normal(0.0, 0.15, size=n_records), 0.0, 1.0)
    major_projects_count = np.clip(np.round(3.6 * dev_factor + rng.normal(0.0, 0.75, size=n_records)), 0, 5).astype(int)
    minor_projects = np.clip(np.round(1.0 + 4.5 * dev_factor + rng.normal(0.0, 1.1, size=n_records)), 0, 7).astype(int)
    projects_count = (major_projects_count + minor_projects).astype(int)
    extra_repos = np.clip(rng.poisson(1.5 + 10.0 * dev_factor), 0, 23).astype(int)
    github_repositories = np.clip(projects_count + extra_repos, 0, 35).astype(int)
    github_contributions = np.clip(
        np.round(25 + 680 * (dev_factor ** 1.35) + rng.normal(0.0, 80, size=n_records)), 0, 1200
    ).astype(int)

    # Interview
    interview_factor = np.clip(latent + rng.normal(0.0, 0.14, size=n_records), 0.0, 1.0)
    mock_interviews = np.clip(np.round(14 * interview_factor + rng.normal(0.0, 2.5, size=n_records)), 0, 25).astype(int)
    average_interview_score = np.round(
        np.clip(28.0 + 66.0 * interview_factor + rng.normal(0.0, 8.5, size=n_records), 0.0, 100.0), 1
    )

    # Aptitude
    apt_factor = np.clip(latent + rng.normal(0.0, 0.14, size=n_records), 0.0, 1.0)
    aptitude_tests_taken = np.clip(np.round(18 * apt_factor + rng.normal(0.0, 3.0, size=n_records)), 0, 30).astype(int)
    aptitude_average_score = np.round(
        np.clip(32.0 + 62.0 * apt_factor + rng.normal(0.0, 8.5, size=n_records), 0.0, 100.0), 1
    )

    # Resume
    resume_ats_score = np.round(
        np.clip(32.0 + 62.0 * latent + rng.normal(0.0, 9.0, size=n_records), 20.0, 100.0), 1
    )

    # Skills
    technical_skills_count = np.clip(
        np.round(2.5 + 11.5 * latent + rng.normal(0.0, 2.0, size=n_records)), 1, 18
    ).astype(int)
    certifications_count = np.clip(
        np.round(5.0 * latent + rng.normal(0.0, 1.4, size=n_records)), 0, 10
    ).astype(int)

    # Experience
    internships_count = np.clip(
        np.round(2.4 * (latent ** 1.35) + rng.normal(0.0, 0.6, size=n_records)), 0, 4
    ).astype(int)

    # Communication
    communication_score = np.round(
        np.clip(38.0 + 56.0 * latent + rng.normal(0.0, 9.5, size=n_records), 25.0, 100.0), 1
    )

    df = pd.DataFrame(
        {
            "cgpa": cgpa,
            "attendance_percentage": attendance_percentage,
            "backlogs": backlogs,
            "dsa_problems_solved": dsa_problems_solved,
            "dsa_easy_solved": dsa_easy_solved,
            "dsa_medium_solved": dsa_medium_solved,
            "dsa_hard_solved": dsa_hard_solved,
            "dsa_contest_rating": dsa_contest_rating,
            "projects_count": projects_count,
            "major_projects_count": major_projects_count,
            "github_repositories": github_repositories,
            "github_contributions": github_contributions,
            "mock_interviews": mock_interviews,
            "average_interview_score": average_interview_score,
            "aptitude_tests_taken": aptitude_tests_taken,
            "aptitude_average_score": aptitude_average_score,
            "resume_ats_score": resume_ats_score,
            "technical_skills_count": technical_skills_count,
            "certifications_count": certifications_count,
            "internships_count": internships_count,
            "communication_score": communication_score,
        }
    )

    # Guarantee column ordering matches config.FEATURE_COLUMNS
    df = df[FEATURE_COLUMNS].copy()
    df[SCORE_COLUMN] = compute_readiness_score(df)
    df[TARGET_COLUMN] = assign_placement_status(df[SCORE_COLUMN].to_numpy(), rng)
    return df


def main() -> None:
    DATA_RAW_PATH.parent.mkdir(parents=True, exist_ok=True)
    df = generate_synthetic_dataset(n_records=DEFAULT_NUM_RECORDS, seed=RANDOM_SEED)
    df.to_csv(DATA_RAW_PATH, index=False)

    print(f"Generated synthetic dataset: {DATA_RAW_PATH}")
    print(f"Shape: {df.shape[0]} rows x {df.shape[1]} columns")
    print("Class distribution:")
    print(df[TARGET_COLUMN].value_counts().reindex(CLASS_NAMES, fill_value=0))


if __name__ == "__main__":
    main()
