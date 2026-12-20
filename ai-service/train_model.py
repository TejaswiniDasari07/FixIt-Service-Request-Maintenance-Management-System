"""Train, compare, calibrate, and evaluate maintenance complaint classifiers.

Zero data leakage guarantee:
- Stratified train/test split happens BEFORE fitting TF-IDF or any classifier.
- All vectorization and classification live inside sklearn Pipelines.
- Candidate models are selected via 5-fold Stratified Cross-Validation on the
  training split ONLY, then evaluated once on the held-out 20% test set.
- LinearSVC is wrapped in CalibratedClassifierCV so confidence scores are
  properly calibrated probabilities rather than raw decision margins.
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
from sklearn.calibration import CalibratedClassifierCV
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    classification_report,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
)
from sklearn.model_selection import StratifiedKFold, cross_validate, train_test_split
from sklearn.naive_bayes import MultinomialNB
from sklearn.pipeline import Pipeline
from sklearn.svm import LinearSVC

from preprocessing import normalize_text

BASE_DIR = Path(__file__).resolve().parent
DATASET_PATH = BASE_DIR / "dataset" / "maintenance_complaints.csv"
MODELS_DIR = BASE_DIR / "models"
EVAL_DIR = BASE_DIR / "evaluation"

MODEL_PATH = MODELS_DIR / "complaint_classifier.joblib"
METADATA_PATH = MODELS_DIR / "model_metadata.json"
REPORT_PATH = EVAL_DIR / "evaluation_report.json"
CM_CSV_PATH = EVAL_DIR / "confusion_matrix.csv"
SUMMARY_MD_PATH = EVAL_DIR / "evaluation_summary.md"

DEFAULT_CONFIDENCE_THRESHOLD = 0.40
RANDOM_STATE = 42


def load_and_validate_dataset(path: Path) -> tuple[pd.DataFrame, dict[str, Any]]:
    if not path.exists():
        raise FileNotFoundError(
            f"Dataset not found at {path}. Run `python build_dataset.py` first."
        )

    df = pd.read_csv(path)
    required_cols = {"description", "category"}
    if not required_cols.issubset(df.columns):
        raise ValueError(f"Dataset must contain columns: {sorted(required_cols)}")

    raw_count = len(df)
    df = df.dropna(subset=["description", "category"]).copy()
    df["description"] = df["description"].astype(str).str.strip()
    df["category"] = df["category"].astype(str).str.strip()
    df["normalized"] = df["description"].apply(normalize_text)
    df = df[df["normalized"] != ""].copy()

    # Check for contradictory labels on identical normalized text.
    label_counts = df.groupby("normalized")["category"].nunique()
    contradictions = label_counts[label_counts > 1]
    if not contradictions.empty:
        conflict_samples = contradictions.index.tolist()[:5]
        raise ValueError(
            f"Contradictory labels detected for normalized texts: {conflict_samples}"
        )

    before_dedup = len(df)
    df = df.drop_duplicates(subset=["normalized"]).reset_index(drop=True)
    duplicates_removed = before_dedup - len(df)

    category_counts = df["category"].value_counts().sort_index().to_dict()
    data_origins = (
        sorted(df["data_origin"].dropna().unique().tolist())
        if "data_origin" in df.columns
        else ["unspecified"]
    )

    stats = {
        "dataset_path": str(path.name),
        "raw_rows": int(raw_count),
        "clean_unique_rows": int(len(df)),
        "duplicates_removed": int(duplicates_removed),
        "data_origins": data_origins,
        "category_counts": {k: int(v) for k, v in category_counts.items()},
    }
    return df, stats


def build_candidate_pipelines() -> dict[str, Pipeline]:
    """Create candidate TF-IDF + classifier pipelines using shared preprocessing."""

    def make_vectorizer() -> TfidfVectorizer:
        return TfidfVectorizer(
            preprocessor=normalize_text,
            ngram_range=(1, 2),
            sublinear_tf=True,
            min_df=1,
            max_features=10000,
        )

    return {
        "Multinomial Naive Bayes": Pipeline([
            ("tfidf", make_vectorizer()),
            ("clf", MultinomialNB(alpha=0.5)),
        ]),
        "Logistic Regression": Pipeline([
            ("tfidf", make_vectorizer()),
            ("clf", LogisticRegression(C=3.0, max_iter=2000, random_state=RANDOM_STATE)),
        ]),
        "Calibrated Linear SVM": Pipeline([
            ("tfidf", make_vectorizer()),
            ("clf", CalibratedClassifierCV(
                estimator=LinearSVC(C=1.0, random_state=RANDOM_STATE),
                method="sigmoid",
                cv=5,
            )),
        ]),
    }


def evaluate_model(
    name: str,
    pipeline: Pipeline,
    X_train: pd.Series,
    y_train: pd.Series,
    X_test: pd.Series,
    y_test: pd.Series,
    labels: list[str],
    cv: StratifiedKFold,
) -> tuple[dict[str, Any], Pipeline]:
    cv_scores = cross_validate(
        pipeline,
        X_train,
        y_train,
        cv=cv,
        scoring={
            "accuracy": "accuracy",
            "precision_macro": "precision_macro",
            "recall_macro": "recall_macro",
            "f1_macro": "f1_macro",
            "f1_weighted": "f1_weighted",
        },
        return_train_score=False,
    )

    pipeline.fit(X_train, y_train)
    y_pred = pipeline.predict(X_test)

    acc = float(accuracy_score(y_test, y_pred))
    prec_macro = float(precision_score(y_test, y_pred, average="macro", zero_division=0))
    rec_macro = float(recall_score(y_test, y_pred, average="macro", zero_division=0))
    f1_macro = float(f1_score(y_test, y_pred, average="macro", zero_division=0))
    f1_weighted = float(f1_score(y_test, y_pred, average="weighted", zero_division=0))
    report_dict = classification_report(
        y_test, y_pred, labels=labels, output_dict=True, zero_division=0
    )
    report_text = classification_report(
        y_test, y_pred, labels=labels, zero_division=0
    )
    cm = confusion_matrix(y_test, y_pred, labels=labels)

    metrics = {
        "model_name": name,
        "cv_5fold": {
            "accuracy_mean": round(float(np.mean(cv_scores["test_accuracy"])), 4),
            "accuracy_std": round(float(np.std(cv_scores["test_accuracy"])), 4),
            "precision_macro_mean": round(float(np.mean(cv_scores["test_precision_macro"])), 4),
            "recall_macro_mean": round(float(np.mean(cv_scores["test_recall_macro"])), 4),
            "f1_macro_mean": round(float(np.mean(cv_scores["test_f1_macro"])), 4),
            "f1_macro_std": round(float(np.std(cv_scores["test_f1_macro"])), 4),
            "f1_weighted_mean": round(float(np.mean(cv_scores["test_f1_weighted"])), 4),
        },
        "test_set": {
            "accuracy": round(acc, 4),
            "precision_macro": round(prec_macro, 4),
            "recall_macro": round(rec_macro, 4),
            "f1_macro": round(f1_macro, 4),
            "f1_weighted": round(f1_weighted, 4),
            "classification_report": report_dict,
            "classification_report_text": report_text,
            "confusion_matrix": cm.tolist(),
        },
    }
    return metrics, pipeline


def write_summary_markdown(report: dict[str, Any], labels: list[str]) -> None:
    lines = [
        "# Maintenance Complaint Classification — Evaluation Summary",
        "",
        f"- **Generated (UTC):** {report['trained_at_utc']}",
        f"- **Data Origin:** {', '.join(report['dataset']['data_origins'])} *(not real customer tickets)*",
        f"- **Dataset Size:** {report['dataset']['clean_unique_rows']} unique samples "
        f"(train: {report['split']['train_size']}, test: {report['split']['test_size']})",
        f"- **Selected Model:** **{report['selected_model']}**",
        f"- **Selection Criterion:** {report['selection_criterion']}",
        "",
        "## Model Comparison",
        "",
        "| Model | 5-Fold CV Accuracy | 5-Fold CV Macro F1 | Test Accuracy | Test Macro Precision | Test Macro Recall | Test Macro F1 |",
        "| :--- | :---: | :---: | :---: | :---: | :---: | :---: |",
    ]
    for m in report["models"]:
        cv = m["cv_5fold"]
        ts = m["test_set"]
        lines.append(
            f"| {m['model_name']} | {cv['accuracy_mean']:.4f} ± {cv['accuracy_std']:.4f} "
            f"| {cv['f1_macro_mean']:.4f} ± {cv['f1_macro_std']:.4f} "
            f"| {ts['accuracy']:.4f} | {ts['precision_macro']:.4f} "
            f"| {ts['recall_macro']:.4f} | {ts['f1_macro']:.4f} |"
        )

    best = next(m for m in report["models"] if m["model_name"] == report["selected_model"])
    lines.extend([
        "",
        f"## Confusion Matrix ({report['selected_model']} — Held-Out Test Set)",
        "",
        "| True \\ Pred | " + " | ".join(labels) + " |",
        "| :--- | " + " | ".join([":---:" for _ in labels]) + " |",
    ])
    for label, row in zip(labels, best["test_set"]["confusion_matrix"]):
        lines.append(f"| {label} | " + " | ".join(str(v) for v in row) + " |")

    SUMMARY_MD_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8")


def train_and_evaluate() -> None:
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    EVAL_DIR.mkdir(parents=True, exist_ok=True)

    df, dataset_stats = load_and_validate_dataset(DATASET_PATH)
    labels = sorted(df["category"].unique().tolist())

    X_train, X_test, y_train, y_test = train_test_split(
        df["description"],
        df["category"],
        test_size=0.20,
        random_state=RANDOM_STATE,
        stratify=df["category"],
    )

    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=RANDOM_STATE)
    candidates = build_candidate_pipelines()

    results: list[dict[str, Any]] = []
    fitted_pipelines: dict[str, Pipeline] = {}

    for name, pipeline in candidates.items():
        print(f"\n--- Evaluating: {name} ---")
        metrics, fitted = evaluate_model(
            name, pipeline, X_train, y_train, X_test, y_test, labels, cv
        )
        results.append(metrics)
        fitted_pipelines[name] = fitted

        cv_m = metrics["cv_5fold"]
        ts_m = metrics["test_set"]
        print(
            f"5-Fold CV Accuracy: {cv_m['accuracy_mean']:.4f} ± {cv_m['accuracy_std']:.4f} | "
            f"CV Macro F1: {cv_m['f1_macro_mean']:.4f} ± {cv_m['f1_macro_std']:.4f}"
        )
        print(
            f"Held-Out Test Accuracy: {ts_m['accuracy']:.4f} | "
            f"Macro P/R/F1: {ts_m['precision_macro']:.4f} / "
            f"{ts_m['recall_macro']:.4f} / {ts_m['f1_macro']:.4f}"
        )

    # Select solely by 5-fold CV macro F1 on training data (test set stays untouched).
    best_result = max(
        results,
        key=lambda m: (
            m["cv_5fold"]["f1_macro_mean"],
            m["cv_5fold"]["accuracy_mean"],
        ),
    )
    selected_name = best_result["model_name"]
    selected_pipeline = fitted_pipelines[selected_name]

    trained_at = datetime.now(timezone.utc).isoformat()
    joblib.dump(selected_pipeline, MODEL_PATH)

    metadata = {
        "model_name": selected_name,
        "categories": labels,
        "confidence_threshold": DEFAULT_CONFIDENCE_THRESHOLD,
        "calibration": (
            "CalibratedClassifierCV (sigmoid, 5-fold) wrapping LinearSVC"
            if "SVM" in selected_name
            else "Native calibrated predict_proba"
        ),
        "trained_at_utc": trained_at,
        "dataset_stats": dataset_stats,
        "selected_cv_metrics": best_result["cv_5fold"],
        "selected_test_metrics": {
            k: v
            for k, v in best_result["test_set"].items()
            if k not in {"classification_report", "classification_report_text", "confusion_matrix"}
        },
        "python_version": platform.python_version(),
        "sklearn_version": sklearn.__version__,
    }
    METADATA_PATH.write_text(json.dumps(metadata, indent=2), encoding="utf-8")

    evaluation_report = {
        "trained_at_utc": trained_at,
        "dataset": dataset_stats,
        "split": {
            "strategy": "stratified train_test_split (80/20)",
            "random_state": RANDOM_STATE,
            "train_size": int(len(X_train)),
            "test_size": int(len(X_test)),
        },
        "validation": "5-fold StratifiedKFold on training split only",
        "selection_criterion": "Highest 5-fold CV macro F1-score (tie-break: CV accuracy)",
        "selected_model": selected_name,
        "labels": labels,
        "models": results,
    }
    REPORT_PATH.write_text(json.dumps(evaluation_report, indent=2), encoding="utf-8")

    cm_df = pd.DataFrame(
        best_result["test_set"]["confusion_matrix"],
        index=[f"true_{l}" for l in labels],
        columns=[f"pred_{l}" for l in labels],
    )
    cm_df.to_csv(CM_CSV_PATH)
    write_summary_markdown(evaluation_report, labels)

    print(f"\n=== Selected Best Model: {selected_name} ===")
    print(f"Model saved to: {MODEL_PATH}")
    print(f"Metadata saved to: {METADATA_PATH}")
    print(f"Evaluation report saved to: {REPORT_PATH}")
    print(f"Confusion matrix CSV saved to: {CM_CSV_PATH}")
    print(f"Summary Markdown saved to: {SUMMARY_MD_PATH}")


if __name__ == "__main__":
    train_and_evaluate()
