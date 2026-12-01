"""Data preprocessing and feature validation utilities for CareerForge AI."""

from pathlib import Path
import sys
from typing import Any

import numpy as np
import pandas as pd
from sklearn.model_selection import train_test_split
from sklearn.preprocessing import LabelEncoder

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.config import (  # noqa: E402
    CLASS_NAMES,
    DATA_PROCESSED_PATH,
    DATA_RAW_PATH,
    FEATURE_BOUNDS,
    FEATURE_COLUMNS,
    RANDOM_SEED,
    SCORE_COLUMN,
    TARGET_COLUMN,
)


def build_label_encoder() -> LabelEncoder:
    """Create a deterministic LabelEncoder matching CLASS_NAMES ordering."""
    encoder = LabelEncoder()
    encoder.classes_ = np.array(CLASS_NAMES, dtype=object)
    return encoder


def preprocess_dataset(df: pd.DataFrame) -> tuple[pd.DataFrame, dict[str, float]]:
    """Clean, validate, and encode the placement readiness dataset.

    Note: XGBoost is tree-based and does not require feature scaling.
    readiness_score is kept as a reference column in the processed CSV but is
    never included in FEATURE_COLUMNS to prevent target leakage.
    """
    required_cols = set(FEATURE_COLUMNS) | {TARGET_COLUMN}
    missing_cols = required_cols - set(df.columns)
    if missing_cols:
        raise ValueError(f"Dataset is missing required columns: {sorted(missing_cols)}")

    if SCORE_COLUMN in FEATURE_COLUMNS:
        raise RuntimeError("Target leakage detected: readiness_score must not be in FEATURE_COLUMNS")

    cleaned = df.copy()

    # Drop rows with missing or invalid target labels
    cleaned = cleaned[cleaned[TARGET_COLUMN].isin(CLASS_NAMES)].copy()

    # Coerce feature columns to numeric and validate bounds
    medians: dict[str, float] = {}
    for col in FEATURE_COLUMNS:
        cleaned[col] = pd.to_numeric(cleaned[col], errors="coerce")
        cleaned[col] = cleaned[col].replace([np.inf, -np.inf], np.nan)
        median_val = float(cleaned[col].median())
        if np.isnan(median_val):
            raise ValueError(f"Feature column '{col}' contains only NaN values")
        medians[col] = median_val
        cleaned[col] = cleaned[col].fillna(median_val)
        low, high = FEATURE_BOUNDS[col]
        cleaned[col] = cleaned[col].clip(lower=low, upper=high)

    # Remove duplicate rows across features + target
    cleaned = cleaned.drop_duplicates(subset=FEATURE_COLUMNS + [TARGET_COLUMN]).reset_index(drop=True)

    # Keep readiness_score numeric if present for auditability (never fed into model X)
    if SCORE_COLUMN in cleaned.columns:
        cleaned[SCORE_COLUMN] = pd.to_numeric(cleaned[SCORE_COLUMN], errors="coerce").clip(0.0, 100.0)

    # Encode categorical target using explicit deterministic ordering
    label_to_id = {label: idx for idx, label in enumerate(CLASS_NAMES)}
    cleaned["target_encoded"] = cleaned[TARGET_COLUMN].map(label_to_id).astype(int)

    if cleaned[FEATURE_COLUMNS].isna().any().any():
        raise RuntimeError("Preprocessing failed: NaN values remain in feature matrix")

    return cleaned, medians


def split_dataset(
    processed_df: pd.DataFrame,
    test_size: float = 0.2,
    random_state: int = RANDOM_SEED,
) -> tuple[pd.DataFrame, pd.DataFrame, np.ndarray, np.ndarray]:
    """Perform a reproducible stratified train/test split without target leakage."""
    X = processed_df[FEATURE_COLUMNS].copy()
    y = processed_df["target_encoded"].to_numpy(dtype=int)

    X_train, X_test, y_train, y_test = train_test_split(
        X,
        y,
        test_size=test_size,
        random_state=random_state,
        stratify=y,
    )
    return X_train, X_test, y_train, y_test


def prepare_inference_features(features: dict[str, Any]) -> pd.DataFrame:
    """Validate and format a single student feature dictionary for XGBoost inference."""
    if not isinstance(features, dict):
        raise TypeError("features must be a dictionary")

    missing = [col for col in FEATURE_COLUMNS if col not in features or features[col] is None]
    if missing:
        raise ValueError(f"Missing required student features: {missing}")

    row: dict[str, float] = {}
    for col in FEATURE_COLUMNS:
        raw_val = features[col]
        try:
            numeric_val = float(raw_val)
        except (TypeError, ValueError) as exc:
            raise ValueError(f"Feature '{col}' must be numeric, got {raw_val!r}") from exc

        if not np.isfinite(numeric_val):
            raise ValueError(f"Feature '{col}' must be finite, got {raw_val!r}")

        low, high = FEATURE_BOUNDS[col]
        row[col] = float(np.clip(numeric_val, low, high))

    return pd.DataFrame([row], columns=FEATURE_COLUMNS)


def main() -> None:
    if not DATA_RAW_PATH.exists():
        raise FileNotFoundError(f"Raw dataset not found at {DATA_RAW_PATH}. Run src/data_generation.py first.")

    raw_df = pd.read_csv(DATA_RAW_PATH)
    processed_df, _ = preprocess_dataset(raw_df)
    DATA_PROCESSED_PATH.parent.mkdir(parents=True, exist_ok=True)
    processed_df.to_csv(DATA_PROCESSED_PATH, index=False)
    print(f"Saved processed dataset to {DATA_PROCESSED_PATH} ({len(processed_df)} rows)")


if __name__ == "__main__":
    main()
