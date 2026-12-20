"""Prediction module that loads the persisted Joblib pipeline once at startup
and applies transparent rule-based fallback when needed.
"""

from __future__ import annotations

import json
import os
from pathlib import Path
from typing import Any

import joblib
import numpy as np

from fallback import rule_based_classify
from preprocessing import normalize_text

BASE_DIR = Path(__file__).resolve().parent
MODELS_DIR = BASE_DIR / "models"
EVAL_DIR = BASE_DIR / "evaluation"

DEFAULT_MODEL_PATH = MODELS_DIR / "complaint_classifier.joblib"
DEFAULT_METADATA_PATH = MODELS_DIR / "model_metadata.json"
DEFAULT_REPORT_PATH = EVAL_DIR / "evaluation_report.json"


class ComplaintPredictor:
    """Thread-safe wrapper around the trained sklearn Pipeline and fallback rules."""

    def __init__(
        self,
        model_path: Path = DEFAULT_MODEL_PATH,
        metadata_path: Path = DEFAULT_METADATA_PATH,
        confidence_threshold: float | None = None,
    ) -> None:
        self.model_path = Path(model_path)
        self.metadata_path = Path(metadata_path)
        self.pipeline = None
        self.metadata: dict[str, Any] = {}
        self.load_error: str | None = None

        self._load_artifacts()

        env_threshold = os.getenv("CONFIDENCE_THRESHOLD")
        if confidence_threshold is not None:
            self.confidence_threshold = float(confidence_threshold)
        elif env_threshold:
            self.confidence_threshold = float(env_threshold)
        else:
            self.confidence_threshold = float(
                self.metadata.get("confidence_threshold", 0.40)
            )

    def _load_artifacts(self) -> None:
        if not self.model_path.exists():
            self.load_error = f"Model file not found: {self.model_path}"
            return

        try:
            self.pipeline = joblib.load(self.model_path)
            if self.metadata_path.exists():
                self.metadata = json.loads(self.metadata_path.read_text(encoding="utf-8"))
            self.load_error = None
        except Exception as exc:  # pragma: no cover - defensive load guard
            self.pipeline = None
            self.load_error = f"Failed to load model artifact: {exc}"

    @property
    def is_model_loaded(self) -> bool:
        return self.pipeline is not None

    @property
    def model_name(self) -> str:
        return self.metadata.get("model_name", "Unknown")

    def health_info(self) -> dict[str, Any]:
        return {
            "status": "ok" if self.is_model_loaded else "degraded",
            "model_available": self.is_model_loaded,
            "model_name": self.model_name if self.is_model_loaded else None,
            "confidence_threshold": self.confidence_threshold,
            "categories": self.metadata.get("categories", []),
            "fallback_enabled": True,
            "load_error": self.load_error,
        }

    def predict_category(self, description: str | None) -> dict[str, Any]:
        normalized = normalize_text(description)
        if not normalized:
            fallback = rule_based_classify(description or "")
            return {
                "predicted_category": fallback["predicted_category"],
                "confidence": 0.0,
                "model_name": "Rule-Based Fallback",
                "source": fallback["source"],
                "fallback_used": True,
                "fallback_reason": fallback["reason"],
                "matched_keywords": fallback["matched_keywords"],
            }

        if not self.is_model_loaded:
            fallback = rule_based_classify(description or "")
            return {
                "predicted_category": fallback["predicted_category"],
                "confidence": fallback["confidence"] if fallback["confidence"] is not None else 0.0,
                "model_name": "Rule-Based Fallback (Model Unavailable)",
                "source": fallback["source"],
                "fallback_used": True,
                "fallback_reason": f"ML model unavailable ({self.load_error}). {fallback['reason']}",
                "matched_keywords": fallback["matched_keywords"],
            }

        classes = [str(c) for c in self.pipeline.classes_]
        probs = self.pipeline.predict_proba([description or ""])[0]
        top_idx = int(np.argmax(probs))
        top_category = classes[top_idx]
        top_confidence = round(float(probs[top_idx]), 4)

        prob_map = {
            cls: round(float(p), 4)
            for cls, p in sorted(zip(classes, probs), key=lambda item: item[1], reverse=True)
        }

        if top_confidence < self.confidence_threshold:
            fallback = rule_based_classify(description or "")
            return {
                "predicted_category": fallback["predicted_category"],
                "confidence": top_confidence,
                "model_name": f"{self.model_name} -> Rule-Based Fallback",
                "source": fallback["source"],
                "fallback_used": True,
                "fallback_reason": (
                    f"ML confidence ({top_confidence:.4f}) is below threshold "
                    f"({self.confidence_threshold:.2f}). Top ML guess was '{top_category}'. "
                    f"{fallback['reason']}"
                ),
                "ml_top_category": top_category,
                "matched_keywords": fallback["matched_keywords"],
                "probabilities": prob_map,
            }

        return {
            "predicted_category": top_category,
            "confidence": top_confidence,
            "model_name": self.model_name,
            "source": "ML",
            "fallback_used": False,
            "fallback_reason": None,
            "probabilities": prob_map,
        }


if __name__ == "__main__":
    import sys

    predictor = ComplaintPredictor()
    text = " ".join(sys.argv[1:]) if len(sys.argv) > 1 else "The classroom fan is not working"
    print(json.dumps(predictor.predict_category(text), indent=2))
