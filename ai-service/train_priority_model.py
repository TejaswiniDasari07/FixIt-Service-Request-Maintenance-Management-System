"""Train, compare, and evaluate maintenance priority prediction models.

Zero data leakage guarantee:
- Stratified 60% / 20% / 20% train / validation / test split happens BEFORE
  fitting TF-IDF, OneHotEncoder, StandardScaler, or any classifier.
- All text + structured preprocessing lives inside a scikit-learn ColumnTransformer
  wrapped in a Pipeline.
- Class imbalance (CRITICAL is rarer) is handled via class_weight='balanced'
  (and balanced sample_weight for GradientBoostingClassifier).
- Validation set selects the best model prioritizing CRITICAL recall, then macro F1.
- Held-out test set is evaluated once and NEVER used for model selection.
"""

from __future__ import annotations

import json
import platform
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import joblib
import numpy as np
import pandas as pd
import sklearn
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import GradientBoostingClassifier, RandomForestClassifier
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.impute import SimpleImputer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    classification_report,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
)
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler
from sklearn.tree import DecisionTreeClassifier
from sklearn.utils.class_weight import compute_sample_weight

from preprocessing import normalize_text

BASE_DIR = Path(__file__).resolve().parent
DATASET_PATH = BASE_DIR / "dataset" / "maintenance_priority.csv"
MODELS_DIR = BASE_DIR / "models"
EVAL_DIR = BASE_DIR / "evaluation"

MODEL_PATH = MODELS_DIR / "priority_classifier.joblib"
METADATA_PATH = MODELS_DIR / "priority_metadata.json"
REPORT_PATH = EVAL_DIR / "priority_evaluation_report.json"
CM_CSV_PATH = EVAL_DIR / "priority_confusion_matrix.csv"
SUMMARY_MD_PATH = EVAL_DIR / "priority_evaluation_summary.md"

PRIORITY_LABELS = ["LOW", "MEDIUM", "HIGH", "CRITICAL"]
FEATURE_COLS = [
    "description",
    "category",
    "location_type",
    "people_affected",
    "safety_concern",
    "essential_service_interrupted",
    "recurring_issue",
]
RANDOM_STATE = 42
DEFAULT_CONFIDENCE_THRESHOLD = 0.40


def load_and_prepare(path: Path) -> tuple[pd.DataFrame, dict[str, Any]]:
    if not path.exists():
        raise FileNotFoundError(
            f"Priority dataset not found at {path}. Run `python build_priority_dataset.py` first."
        )

    df = pd.read_csv(path)
    required = set(FEATURE_COLS) | {"priority"}
    missing = required - set(df.columns)
    if missing:
        raise ValueError(f"Dataset missing required columns: {sorted(missing)}")

    raw_rows = len(df)
    df = df.dropna(subset=["description", "priority"]).copy()
    df["description"] = df["description"].astype(str).str.strip()
    df["category"] = df["category"].fillna("Other").astype(str).str.strip()
    df["location_type"] = df["location_type"].fillna("Office").astype(str).str.strip()
    df["people_affected"] = pd.to_numeric(df["people_affected"], errors="coerce").fillna(1).clip(lower=0).astype(int)

    for bool_col in ["safety_concern", "essential_service_interrupted", "recurring_issue"]:
        df[bool_col] = (
            df[bool_col]
            .map({True: 1, False: 0, "True": 1, "False": 0, "true": 1, "false": 0, 1: 1, 0: 0})
            .fillna(0)
            .astype(int)
        )

    df["priority"] = df["priority"].astype(str).str.strip().str.upper()
    before_dedup = len(df)
    df = df.drop_duplicates(subset=FEATURE_COLS).reset_index(drop=True)
    duplicates_removed = before_dedup - len(df)

    stats = {
        "dataset_path": path.name,
        "raw_rows": int(raw_rows),
        "clean_unique_rows": int(len(df)),
        "duplicates_removed": int(duplicates_removed),
        "data_origins": (
            sorted(df["data_origin"].dropna().unique().tolist())
            if "data_origin" in df.columns
            else ["unspecified"]
        ),
        "class_distribution": {
            label: int((df["priority"] == label).sum()) for label in PRIORITY_LABELS
        },
        "categories": sorted(df["category"].unique().tolist()),
        "location_types": sorted(df["location_type"].unique().tolist()),
    }
    return df, stats


def make_preprocessor() -> ColumnTransformer:
    return ColumnTransformer(
        transformers=[
            (
                "text",
                TfidfVectorizer(
                    preprocessor=normalize_text,
                    ngram_range=(1, 2),
                    sublinear_tf=True,
                    max_features=5000,
                ),
                "description",
            ),
            (
                "cat",
                OneHotEncoder(handle_unknown="ignore"),
                ["category", "location_type"],
            ),
            (
                "num",
                Pipeline([
                    ("imputer", SimpleImputer(strategy="median")),
                    ("scaler", StandardScaler()),
                ]),
                ["people_affected", "safety_concern", "essential_service_interrupted", "recurring_issue"],
            ),
        ],
        sparse_threshold=0.3,
    )


def build_candidates() -> dict[str, tuple[Pipeline, bool]]:
    """Return (pipeline, uses_sample_weight_for_imbalance) for each candidate."""
    return {
        "Logistic Regression": (
            Pipeline([
                ("prep", make_preprocessor()),
                ("clf", LogisticRegression(
                    max_iter=2000,
                    class_weight="balanced",
                    random_state=RANDOM_STATE,
                )),
            ]),
            False,
        ),
        "Decision Tree": (
            Pipeline([
                ("prep", make_preprocessor()),
                ("clf", DecisionTreeClassifier(
                    max_depth=12,
                    min_samples_leaf=3,
                    class_weight="balanced",
                    random_state=RANDOM_STATE,
                )),
            ]),
            False,
        ),
        "Random Forest": (
            Pipeline([
                ("prep", make_preprocessor()),
                ("clf", RandomForestClassifier(
                    n_estimators=250,
                    max_depth=18,
                    min_samples_leaf=2,
                    class_weight="balanced_subsample",
                    random_state=RANDOM_STATE,
                )),
            ]),
            False,
        ),
        "Gradient Boosting": (
            Pipeline([
                ("prep", make_preprocessor()),
                ("clf", GradientBoostingClassifier(
                    n_estimators=150,
                    learning_rate=0.08,
                    max_depth=3,
                    random_state=RANDOM_STATE,
                )),
            ]),
            True,
        ),
    }


def compute_split_metrics(y_true: pd.Series, y_pred: np.ndarray) -> dict[str, Any]:
    report_dict = classification_report(
        y_true, y_pred, labels=PRIORITY_LABELS, output_dict=True, zero_division=0
    )
    cm = confusion_matrix(y_true, y_pred, labels=PRIORITY_LABELS)
    critical_idx = PRIORITY_LABELS.index("CRITICAL")
    critical_total = int(cm[critical_idx].sum())
    critical_tp = int(cm[critical_idx, critical_idx])
    critical_missed = critical_total - critical_tp

    return {
        "accuracy": round(float(accuracy_score(y_true, y_pred)), 4),
        "precision_macro": round(float(precision_score(y_true, y_pred, average="macro", zero_division=0)), 4),
        "recall_macro": round(float(recall_score(y_true, y_pred, average="macro", zero_division=0)), 4),
        "f1_macro": round(float(f1_score(y_true, y_pred, average="macro", zero_division=0)), 4),
        "f1_weighted": round(float(f1_score(y_true, y_pred, average="weighted", zero_division=0)), 4),
        "critical_total": critical_total,
        "critical_recalled": critical_tp,
        "critical_missed": critical_missed,
        "critical_recall": round(float(critical_tp / critical_total), 4) if critical_total else 0.0,
        "per_class": {
            label: {
                "precision": round(float(report_dict[label]["precision"]), 4),
                "recall": round(float(report_dict[label]["recall"]), 4),
                "f1": round(float(report_dict[label]["f1-score"]), 4),
                "support": int(report_dict[label]["support"]),
            }
            for label in PRIORITY_LABELS
        },
        "confusion_matrix": cm.tolist(),
    }


def write_summary_md(report: dict[str, Any]) -> None:
    lines = [
        "# Maintenance Priority Prediction — Evaluation Summary",
        "",
        f"- **Generated (UTC):** {report['trained_at_utc']}",
        f"- **Data Origin:** {', '.join(report['dataset']['data_origins'])} *(synthetic, not real-world urgency logs)*",
        f"- **Dataset Size:** {report['dataset']['clean_unique_rows']} unique rows "
        f"(train: {report['split']['train_size']}, val: {report['split']['val_size']}, test: {report['split']['test_size']})",
        f"- **Selected Model:** **{report['selected_model']}**",
        f"- **Selection Criterion:** {report['selection_criterion']}",
        "",
        "## Model Comparison (Validation & Held-Out Test)",
        "",
        "| Model | Val Accuracy | Val Macro F1 | Val CRITICAL Recall (Missed) | Test Accuracy | Test Macro F1 | Test CRITICAL Recall (Missed) |",
        "| :--- | :---: | :---: | :---: | :---: | :---: | :---: |",
    ]
    for m in report["models"]:
        v = m["validation"]
        t = m["test"]
        lines.append(
            f"| {m['model_name']} | {v['accuracy']:.4f} | {v['f1_macro']:.4f} "
            f"| {v['critical_recall']:.4f} ({v['critical_missed']}/{v['critical_total']}) "
            f"| {t['accuracy']:.4f} | {t['f1_macro']:.4f} "
            f"| {t['critical_recall']:.4f} ({t['critical_missed']}/{t['critical_total']}) |"
        )

    best = next(m for m in report["models"] if m["model_name"] == report["selected_model"])
    lines.extend([
        "",
        f"## Confusion Matrix ({report['selected_model']} — Held-Out Test Set)",
        "",
        "| True \\ Pred | " + " | ".join(PRIORITY_LABELS) + " |",
        "| :--- | " + " | ".join([":---:" for _ in PRIORITY_LABELS]) + " |",
    ])
    for label, row in zip(PRIORITY_LABELS, best["test"]["confusion_matrix"]):
        lines.append(f"| {label} | " + " | ".join(str(v) for v in row) + " |")

    SUMMARY_MD_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8")


def train_and_evaluate() -> None:
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    EVAL_DIR.mkdir(parents=True, exist_ok=True)

    df, dataset_stats = load_and_prepare(DATASET_PATH)

    # Stratified 60% train / 20% validation / 20% held-out test split.
    X = df[FEATURE_COLS]
    y = df["priority"]

    X_train_val, X_test, y_train_val, y_test = train_test_split(
        X, y, test_size=0.20, random_state=RANDOM_STATE, stratify=y
    )
    X_train, X_val, y_train, y_val = train_test_split(
        X_train_val, y_train_val, test_size=0.25, random_state=RANDOM_STATE, stratify=y_train_val
    )

    sample_weights = compute_sample_weight(class_weight="balanced", y=y_train)
    candidates = build_candidates()

    results: list[dict[str, Any]] = []
    fitted_models: dict[str, Pipeline] = {}

    for name, (pipeline, use_sample_weight) in candidates.items():
        print(f"\n--- Training: {name} ---")
        if use_sample_weight:
            pipeline.fit(X_train, y_train, clf__sample_weight=sample_weights)
        else:
            pipeline.fit(X_train, y_train)

        val_metrics = compute_split_metrics(y_val, pipeline.predict(X_val))
        test_metrics = compute_split_metrics(y_test, pipeline.predict(X_test))

        results.append({
            "model_name": name,
            "imbalance_handling": "balanced sample_weight" if use_sample_weight else "class_weight='balanced'",
            "validation": val_metrics,
            "test": test_metrics,
        })
        fitted_models[name] = pipeline

        print(
            f"Val Acc: {val_metrics['accuracy']:.4f} | Val Macro F1: {val_metrics['f1_macro']:.4f} | "
            f"CRITICAL missed: {val_metrics['critical_missed']}/{val_metrics['critical_total']}"
        )
        print(
            f"Test Acc: {test_metrics['accuracy']:.4f} | Test Macro F1: {test_metrics['f1_macro']:.4f} | "
            f"CRITICAL missed: {test_metrics['critical_missed']}/{test_metrics['critical_total']}"
        )

    # Select best model on VALIDATION set: prioritize CRITICAL recall, then macro F1, then accuracy.
    best = max(
        results,
        key=lambda m: (
            m["validation"]["critical_recall"],
            m["validation"]["f1_macro"],
            m["validation"]["accuracy"],
        ),
    )
    selected_name = best["model_name"]
    selected_pipeline = fitted_models[selected_name]
    trained_at = datetime.now(timezone.utc).isoformat()

    joblib.dump(selected_pipeline, MODEL_PATH)

    metadata = {
        "model_name": selected_name,
        "priority_labels": PRIORITY_LABELS,
        "feature_columns": FEATURE_COLS,
        "confidence_threshold": DEFAULT_CONFIDENCE_THRESHOLD,
        "trained_at_utc": trained_at,
        "dataset_stats": dataset_stats,
        "selected_validation_metrics": {
            k: v for k, v in best["validation"].items() if k not in {"per_class", "confusion_matrix"}
        },
        "selected_test_metrics": {
            k: v for k, v in best["test"].items() if k not in {"per_class", "confusion_matrix"}
        },
        "python_version": platform.python_version(),
        "sklearn_version": sklearn.__version__,
    }
    METADATA_PATH.write_text(json.dumps(metadata, indent=2), encoding="utf-8")

    report = {
        "trained_at_utc": trained_at,
        "dataset": dataset_stats,
        "split": {
            "strategy": "stratified train/validation/test (60/20/20)",
            "random_state": RANDOM_STATE,
            "train_size": int(len(X_train)),
            "val_size": int(len(X_val)),
            "test_size": int(len(X_test)),
        },
        "selection_criterion": "Highest validation CRITICAL recall, then validation macro F1, then validation accuracy",
        "selected_model": selected_name,
        "labels": PRIORITY_LABELS,
        "models": results,
    }
    REPORT_PATH.write_text(json.dumps(report, indent=2), encoding="utf-8")

    cm_df = pd.DataFrame(
        best["test"]["confusion_matrix"],
        index=[f"true_{l}" for l in PRIORITY_LABELS],
        columns=[f"pred_{l}" for l in PRIORITY_LABELS],
    )
    cm_df.to_csv(CM_CSV_PATH)
    write_summary_md(report)

    print(f"\n=== Selected Best Priority Model: {selected_name} ===")
    print(f"Model saved to: {MODEL_PATH}")
    print(f"Metadata saved to: {METADATA_PATH}")
    print(f"Evaluation report saved to: {REPORT_PATH}")
    print(f"Confusion matrix CSV saved to: {CM_CSV_PATH}")
    print(f"Summary Markdown saved to: {SUMMARY_MD_PATH}")


if __name__ == "__main__":
    train_and_evaluate()
