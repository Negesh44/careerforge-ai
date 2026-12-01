"""Evaluate the trained Placement Readiness XGBoost model on the held-out test set."""

import json
from pathlib import Path
import sys

import joblib
import matplotlib
import numpy as np
import pandas as pd
import seaborn as sns
from sklearn.metrics import (
    accuracy_score,
    classification_report,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from xgboost import XGBClassifier

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.config import (  # noqa: E402
    CLASS_NAMES,
    CONFUSION_MATRIX_PATH,
    DATA_PROCESSED_PATH,
    EVALUATION_METRICS_PATH,
    FEATURE_COLUMNS,
    FEATURE_IMPORTANCE_JSON_PATH,
    FEATURE_IMPORTANCE_PNG_PATH,
    MODEL_PATH,
    PREPROCESSING_METADATA_PATH,
    RANDOM_SEED,
)
from src.preprocessing import split_dataset  # noqa: E402


def save_confusion_matrix_plot(cm: np.ndarray, output_path: Path) -> None:
    plt.figure(figsize=(8, 6))
    sns.heatmap(
        cm,
        annot=True,
        fmt="d",
        cmap="Blues",
        xticklabels=CLASS_NAMES,
        yticklabels=CLASS_NAMES,
    )
    plt.title("Placement Readiness Confusion Matrix (Held-Out Test Set)")
    plt.xlabel("Predicted Label")
    plt.ylabel("True Label")
    plt.tight_layout()
    plt.savefig(output_path, dpi=150)
    plt.close()


def save_feature_importance(model: XGBClassifier, feature_names: list[str]) -> list[dict[str, float | str]]:
    importances = model.feature_importances_
    booster_gain = model.get_booster().get_score(importance_type="gain")

    items = []
    for col, imp in zip(feature_names, importances):
        items.append(
            {
                "feature": col,
                "importance": round(float(imp), 6),
                "gain": round(float(booster_gain.get(col, 0.0)), 4),
            }
        )

    items.sort(key=lambda item: item["importance"], reverse=True)

    with open(FEATURE_IMPORTANCE_JSON_PATH, "w", encoding="utf-8") as fh:
        json.dump(items, fh, indent=2)

    top_df = pd.DataFrame(items).sort_values("importance", ascending=True)
    plt.figure(figsize=(10, 7))
    plt.barh(top_df["feature"], top_df["importance"], color="#4f46e5")
    plt.title("XGBoost Feature Importance (Placement Readiness)")
    plt.xlabel("Normalized Importance (Gain)")
    plt.tight_layout()
    plt.savefig(FEATURE_IMPORTANCE_PNG_PATH, dpi=150)
    plt.close()

    return items


def evaluate_model() -> None:
    if not DATA_PROCESSED_PATH.exists():
        raise FileNotFoundError(
            f"Processed dataset not found at {DATA_PROCESSED_PATH}. Run 'python src/train.py' first."
        )
    if not MODEL_PATH.exists():
        raise FileNotFoundError(f"Trained model not found at {MODEL_PATH}. Run 'python src/train.py' first.")

    processed_df = pd.read_csv(DATA_PROCESSED_PATH)
    metadata = joblib.load(PREPROCESSING_METADATA_PATH)
    expected_features = metadata["feature_columns"]
    if expected_features != FEATURE_COLUMNS:
        raise RuntimeError("Feature column mismatch between metadata and config")

    _, X_test, _, y_test = split_dataset(
        processed_df,
        test_size=0.2,
        random_state=RANDOM_SEED,
    )

    model = XGBClassifier()
    model.load_model(MODEL_PATH)

    y_pred = model.predict(X_test)
    y_proba = model.predict_proba(X_test)

    accuracy = float(accuracy_score(y_test, y_pred))
    precision_macro = float(precision_score(y_test, y_pred, average="macro", zero_division=0))
    precision_weighted = float(precision_score(y_test, y_pred, average="weighted", zero_division=0))
    recall_macro = float(recall_score(y_test, y_pred, average="macro", zero_division=0))
    recall_weighted = float(recall_score(y_test, y_pred, average="weighted", zero_division=0))
    f1_macro = float(f1_score(y_test, y_pred, average="macro", zero_division=0))
    f1_weighted = float(f1_score(y_test, y_pred, average="weighted", zero_division=0))
    roc_auc_ovr_macro = float(roc_auc_score(y_test, y_proba, multi_class="ovr", average="macro"))
    roc_auc_ovr_weighted = float(roc_auc_score(y_test, y_proba, multi_class="ovr", average="weighted"))

    cm = confusion_matrix(y_test, y_pred, labels=list(range(len(CLASS_NAMES))))
    report_dict = classification_report(
        y_test,
        y_pred,
        target_names=CLASS_NAMES,
        output_dict=True,
        zero_division=0,
    )
    report_text = classification_report(
        y_test,
        y_pred,
        target_names=CLASS_NAMES,
        zero_division=0,
    )

    metrics = {
        "test_samples": int(len(X_test)),
        "accuracy": round(accuracy, 4),
        "precision_macro": round(precision_macro, 4),
        "precision_weighted": round(precision_weighted, 4),
        "recall_macro": round(recall_macro, 4),
        "recall_weighted": round(recall_weighted, 4),
        "f1_macro": round(f1_macro, 4),
        "f1_weighted": round(f1_weighted, 4),
        "roc_auc_ovr_macro": round(roc_auc_ovr_macro, 4),
        "roc_auc_ovr_weighted": round(roc_auc_ovr_weighted, 4),
        "class_names": CLASS_NAMES,
        "confusion_matrix": cm.tolist(),
        "classification_report": report_dict,
    }

    with open(EVALUATION_METRICS_PATH, "w", encoding="utf-8") as fh:
        json.dump(metrics, fh, indent=2)

    save_confusion_matrix_plot(cm, CONFUSION_MATRIX_PATH)
    feature_importances = save_feature_importance(model, expected_features)

    print("=== Evaluation on Held-Out Test Set ===")
    print(f"Test samples: {len(X_test)}")
    print(f"Accuracy:           {accuracy:.4f}")
    print(f"Precision (macro):  {precision_macro:.4f}")
    print(f"Recall (macro):     {recall_macro:.4f}")
    print(f"F1-score (macro):   {f1_macro:.4f}")
    print(f"F1-score (weighted):{f1_weighted:.4f}")
    print(f"ROC-AUC (OvR macro):{roc_auc_ovr_macro:.4f}")
    print("\nClassification Report:")
    print(report_text)
    print("Top 5 Features by Importance:")
    for item in feature_importances[:5]:
        print(f"  - {item['feature']}: {item['importance']:.4f}")
    print(f"\nSaved metrics:            {EVALUATION_METRICS_PATH}")
    print(f"Saved confusion matrix:   {CONFUSION_MATRIX_PATH}")
    print(f"Saved feature importance: {FEATURE_IMPORTANCE_JSON_PATH} & {FEATURE_IMPORTANCE_PNG_PATH}")


if __name__ == "__main__":
    evaluate_model()
