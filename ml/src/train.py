"""Train the baseline XGBoost Placement Readiness classification model."""

from pathlib import Path
import sys

import joblib
import numpy as np
import pandas as pd
from sklearn.utils.class_weight import compute_sample_weight
from xgboost import XGBClassifier

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.config import (  # noqa: E402
    CLASS_NAMES,
    DATA_PROCESSED_PATH,
    DATA_RAW_PATH,
    FEATURE_COLUMNS,
    MODEL_PATH,
    MODELS_DIR,
    PREPROCESSING_METADATA_PATH,
    RANDOM_SEED,
    TARGET_COLUMN,
)
from src.preprocessing import preprocess_dataset, split_dataset  # noqa: E402


def _format_distribution(y: np.ndarray) -> dict[str, int]:
    counts = np.bincount(y, minlength=len(CLASS_NAMES))
    return {CLASS_NAMES[idx]: int(counts[idx]) for idx in range(len(CLASS_NAMES))}


def train_model() -> None:
    if not DATA_RAW_PATH.exists():
        raise FileNotFoundError(
            f"Raw dataset not found at {DATA_RAW_PATH}. Run 'python src/data_generation.py' first."
        )

    raw_df = pd.read_csv(DATA_RAW_PATH)
    processed_df, medians = preprocess_dataset(raw_df)

    DATA_PROCESSED_PATH.parent.mkdir(parents=True, exist_ok=True)
    processed_df.to_csv(DATA_PROCESSED_PATH, index=False)
    print(f"Saved processed dataset: {DATA_PROCESSED_PATH} ({len(processed_df)} rows)")

    X_train, X_test, y_train, y_test = split_dataset(
        processed_df,
        test_size=0.2,
        random_state=RANDOM_SEED,
    )

    full_dist = _format_distribution(processed_df["target_encoded"].to_numpy(dtype=int))
    train_dist = _format_distribution(y_train)
    test_dist = _format_distribution(y_test)

    print(f"Full class distribution:  {full_dist}")
    print(f"Train class distribution (80%, n={len(X_train)}): {train_dist}")
    print(f"Test class distribution  (20%, n={len(X_test)}): {test_dist}")

    train_counts = np.array(list(train_dist.values()), dtype=float)
    imbalance_ratio = float(train_counts.min() / train_counts.max()) if train_counts.max() > 0 else 1.0
    sample_weights = None
    used_balancing = False
    if imbalance_ratio < 0.75:
        sample_weights = compute_sample_weight(class_weight="balanced", y=y_train)
        used_balancing = True
        print(f"Class imbalance ratio {imbalance_ratio:.3f} < 0.75: applying balanced sample weights to training set.")
    else:
        print(f"Class imbalance ratio {imbalance_ratio:.3f} >= 0.75: classes are reasonably balanced.")

    model = XGBClassifier(
        objective="multi:softprob",
        num_class=len(CLASS_NAMES),
        eval_metric="mlogloss",
        n_estimators=250,
        max_depth=5,
        learning_rate=0.06,
        subsample=0.85,
        colsample_bytree=0.85,
        random_state=RANDOM_SEED,
        n_jobs=-1,
    )

    model.fit(X_train, y_train, sample_weight=sample_weights)

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    model.save_model(MODEL_PATH)

    metadata = {
        "feature_columns": FEATURE_COLUMNS,
        "class_names": CLASS_NAMES,
        "target_column": TARGET_COLUMN,
        "medians": medians,
        "random_state": RANDOM_SEED,
        "train_rows": int(len(X_train)),
        "test_rows": int(len(X_test)),
        "balanced_training_weights": used_balancing,
    }
    joblib.dump(metadata, PREPROCESSING_METADATA_PATH)

    print(f"Saved trained XGBoost model: {MODEL_PATH}")
    print(f"Saved preprocessing metadata: {PREPROCESSING_METADATA_PATH}")


if __name__ == "__main__":
    train_model()
