"""Priority prediction service combining independent safety escalation rules
with the persisted scikit-learn ColumnTransformer + classifier pipeline.

Safety rules ALWAYS run independently and take precedence over ordinary ML
predictions for hazardous or emergency complaints.
"""

from __future__ import annotations

import json
import os
from pathlib import Path
from typing import Any

import joblib
import numpy as np
import pandas as pd

from preprocessing import normalize_text
from safety_rules import evaluate_safety_rules

BASE_DIR = Path(__file__).resolve().parent
MODELS_DIR = BASE_DIR / "models"
EVAL_DIR = BASE_DIR / "evaluation"

DEFAULT_PRIORITY_MODEL_PATH = MODELS_DIR / "priority_classifier.joblib"
DEFAULT_PRIORITY_METADATA_PATH = MODELS_DIR / "priority_metadata.json"
DEFAULT_PRIORITY_REPORT_PATH = EVAL_DIR / "priority_evaluation_report.json"

PRIORITY_ORDER = {"LOW": 0, "MEDIUM": 1, "HIGH": 2, "CRITICAL": 3}

_DISPLAY_STOPWORDS = {
    "a", "an", "and", "are", "as", "at", "be", "by", "for", "from", "in",
    "into", "is", "it", "of", "on", "or", "that", "the", "this", "to", "with",
    "inside", "across", "near", "since",
}


def validate_priority_payload(payload: dict[str, Any]) -> tuple[dict[str, Any] | None, list[str]]:
    """Validate incoming JSON fields for POST /predict-priority."""
    errors: list[str] = []

    description = payload.get("description", "")
    if description is None:
        description = ""
    elif not isinstance(description, str):
        errors.append("'description' must be a string.")

    category = payload.get("category", "Other")
    if category is None or (isinstance(category, str) and not category.strip()):
        category = "Other"
    elif not isinstance(category, str):
        errors.append("'category' must be a string.")

    location_type = payload.get("location_type", "Office")
    if location_type is None or (isinstance(location_type, str) and not location_type.strip()):
        location_type = "Office"
    elif not isinstance(location_type, str):
        errors.append("'location_type' must be a string.")

    people_affected = payload.get("people_affected", 1)
    if isinstance(people_affected, bool) or not isinstance(people_affected, int):
        errors.append("'people_affected' must be a non-negative integer.")
    elif people_affected < 0 or people_affected > 100000:
        errors.append("'people_affected' must be between 0 and 100000.")

    bool_values: dict[str, bool] = {}
    for field in ["safety_concern", "essential_service_interrupted", "recurring_issue"]:
        val = payload.get(field, False)
        if not isinstance(val, bool):
            errors.append(f"'{field}' must be a boolean (true or false).")
        else:
            bool_values[field] = val

    if errors:
        return None, errors

    return {
        "description": description.strip(),
        "category": category.strip(),
        "location_type": location_type.strip(),
        "people_affected": people_affected,
        "safety_concern": bool_values["safety_concern"],
        "essential_service_interrupted": bool_values["essential_service_interrupted"],
        "recurring_issue": bool_values["recurring_issue"],
    }, []


class PriorityPredictor:
    """Thread-safe wrapper around the trained priority pipeline and safety rules."""

    def __init__(
        self,
        model_path: Path = DEFAULT_PRIORITY_MODEL_PATH,
        metadata_path: Path = DEFAULT_PRIORITY_METADATA_PATH,
        confidence_threshold: float | None = None,
    ) -> None:
        self.model_path = Path(model_path)
        self.metadata_path = Path(metadata_path)
        self.pipeline = None
        self.metadata: dict[str, Any] = {}
        self.load_error: str | None = None

        self._load_artifacts()

        env_threshold = os.getenv("PRIORITY_CONFIDENCE_THRESHOLD")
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
            self.load_error = f"Priority model not found: {self.model_path}"
            return
        try:
            self.pipeline = joblib.load(self.model_path)
            if self.metadata_path.exists():
                self.metadata = json.loads(self.metadata_path.read_text(encoding="utf-8"))
            self.load_error = None
        except Exception as exc:  # pragma: no cover
            self.pipeline = None
            self.load_error = f"Failed to load priority model: {exc}"

    @property
    def is_model_loaded(self) -> bool:
        return self.pipeline is not None

    @property
    def model_name(self) -> str:
        return self.metadata.get("model_name", "Unknown")

    def health_info(self) -> dict[str, Any]:
        return {
            "priority_model_available": self.is_model_loaded,
            "priority_model_name": self.model_name if self.is_model_loaded else None,
            "priority_confidence_threshold": self.confidence_threshold,
            "priority_labels": self.metadata.get("priority_labels", ["LOW", "MEDIUM", "HIGH", "CRITICAL"]),
            "safety_rules_enabled": True,
            "priority_load_error": self.load_error,
        }

    def _extract_structured_factors(self, data: dict[str, Any]) -> list[str]:
        factors: list[str] = []
        if data["safety_concern"]:
            factors.append("Safety concern flagged (safety_concern=true)")
        if data["essential_service_interrupted"]:
            factors.append("Essential service interrupted (essential_service_interrupted=true)")
        if data["people_affected"] >= 25:
            factors.append(f"Large number of people affected ({data['people_affected']})")
        elif data["people_affected"] >= 10:
            factors.append(f"Multiple people affected ({data['people_affected']})")
        elif data["people_affected"] >= 0:
            factors.append(f"People affected reported as {data['people_affected']}")
        if data["recurring_issue"]:
            factors.append("Recurring issue reported (recurring_issue=true)")
        factors.append(f"Category: {data['category']}")
        factors.append(f"Location type: {data['location_type']}")
        return factors

    def _extract_top_model_features(
        self, frame: pd.DataFrame, data: dict[str, Any], predicted_class: str, top_k: int = 5
    ) -> list[dict[str, Any]]:
        """Extract genuine model-supported active features for explainability."""
        if not self.is_model_loaded:
            return []

        try:
            prep = self.pipeline.named_steps["prep"]
            clf = self.pipeline.named_steps["clf"]
            feature_names = prep.get_feature_names_out()
            X_vec = prep.transform(frame)
            row = X_vec.toarray()[0] if hasattr(X_vec, "toarray") else np.asarray(X_vec)[0]

            contributions: list[tuple[str, float]] = []
            for idx, (fname, val) in enumerate(zip(feature_names, row)):
                raw_name = str(fname)
                if raw_name == "num__safety_concern" and not data["safety_concern"]:
                    continue
                if raw_name == "num__essential_service_interrupted" and not data["essential_service_interrupted"]:
                    continue
                if raw_name == "num__recurring_issue" and not data["recurring_issue"]:
                    continue
                if raw_name.startswith("text__"):
                    token = raw_name[len("text__"):]
                    if token in _DISPLAY_STOPWORDS or (val == 0):
                        continue
                elif raw_name.startswith("cat__") and val == 0:
                    continue

                if hasattr(clf, "coef_"):
                    classes = list(clf.classes_)
                    if predicted_class not in classes:
                        continue
                    score = float(val * clf.coef_[classes.index(predicted_class)][idx])
                elif hasattr(clf, "feature_importances_"):
                    score = float(clf.feature_importances_[idx])
                else:
                    score = 0.0

                if score > 0:
                    contributions.append((raw_name, score))

            contributions.sort(key=lambda item: item[1], reverse=True)
            return [
                {"feature": _prettify_feature_name(name), "score": round(score, 4)}
                for name, score in contributions[:top_k]
            ]
        except Exception:
            return []

    def _run_ml(self, data: dict[str, Any]) -> dict[str, Any] | None:
        if not self.is_model_loaded:
            return None

        frame = pd.DataFrame([{
            "description": data["description"],
            "category": data["category"],
            "location_type": data["location_type"],
            "people_affected": data["people_affected"],
            "safety_concern": 1 if data["safety_concern"] else 0,
            "essential_service_interrupted": 1 if data["essential_service_interrupted"] else 0,
            "recurring_issue": 1 if data["recurring_issue"] else 0,
        }])

        classes = [str(c) for c in self.pipeline.classes_]
        probs = self.pipeline.predict_proba(frame)[0]
        top_idx = int(np.argmax(probs))
        predicted = classes[top_idx]
        confidence = round(float(probs[top_idx]), 4)
        prob_map = {
            cls: round(float(p), 4)
            for cls, p in sorted(zip(classes, probs), key=lambda item: item[1], reverse=True)
        }
        top_features = self._extract_top_model_features(frame, data, predicted)

        return {
            "predicted_priority": predicted,
            "confidence": confidence,
            "probabilities": prob_map,
            "top_features": top_features,
        }

    def predict_priority(self, raw_payload: dict[str, Any]) -> dict[str, Any]:
        data, errors = validate_priority_payload(raw_payload)
        if errors or data is None:
            raise ValueError(" ".join(errors))

        normalized_desc = normalize_text(data["description"])
        factors = self._extract_structured_factors(data)

        # 1. Safety rules ALWAYS execute independently of ML.
        safety = evaluate_safety_rules(
            data["description"],
            safety_concern=data["safety_concern"],
            essential_service_interrupted=data["essential_service_interrupted"],
            people_affected=data["people_affected"],
            category=data["category"],
        )

        # 2. Run ML model if available and description is present (kept for audit/transparency).
        ml_result = self._run_ml(data) if normalized_desc else None

        # 3. Safety escalation ALWAYS takes precedence.
        if safety["escalated"]:
            forced = safety["forced_priority"]
            rule_titles = ", ".join(r["title"] for r in safety["triggered_rules"])
            return {
                "suggested_priority": forced,
                "confidence": None,
                "reason": (
                    f"Safety escalation rule triggered ({rule_titles}). "
                    f"Safety rules take precedence over ordinary ML recommendations."
                ),
                "model_name": (
                    f"Safety Rule Override (ML: {self.model_name})"
                    if ml_result
                    else "Safety Rule Engine"
                ),
                "source": "SAFETY_RULE",
                "safety_escalated": True,
                "emergency_guidance": safety["emergency_guidance"],
                "triggered_rules": safety["triggered_rules"],
                "factors": factors,
                "top_model_features": ml_result["top_features"] if ml_result else [],
                "ml_prediction": (
                    {
                        "predicted_priority": ml_result["predicted_priority"],
                        "confidence": ml_result["confidence"],
                        "probabilities": ml_result["probabilities"],
                    }
                    if ml_result
                    else None
                ),
                "requires_admin_review": True,
            }

        # 4. Empty description fallback (no safety rule fired).
        if not normalized_desc:
            if data["essential_service_interrupted"] or data["people_affected"] >= 25:
                fallback_priority = "HIGH"
                reason = (
                    "Complaint description is empty, but structured indicators show high impact "
                    "(essential service interrupted or >=25 people affected). Admin review required."
                )
            else:
                fallback_priority = "MEDIUM"
                reason = (
                    "Complaint description is empty. Defaulting to MEDIUM for manual admin review."
                )
            return {
                "suggested_priority": fallback_priority,
                "confidence": None,
                "reason": reason,
                "model_name": "Fallback (Empty Description)",
                "source": "FALLBACK_EMPTY_INPUT",
                "safety_escalated": False,
                "emergency_guidance": None,
                "triggered_rules": [],
                "factors": factors,
                "top_model_features": [],
                "ml_prediction": None,
                "requires_admin_review": True,
            }

        # 5. Model unavailable fallback.
        if ml_result is None:
            fallback_priority = _structured_fallback_priority(data, safety["minor_cosmetic_signal"])
            return {
                "suggested_priority": fallback_priority,
                "confidence": None,
                "reason": (
                    f"Priority ML model unavailable ({self.load_error}). "
                    f"Suggested {fallback_priority} from structured impact factors."
                ),
                "model_name": "Fallback (Model Unavailable)",
                "source": "FALLBACK_MODEL_UNAVAILABLE",
                "safety_escalated": False,
                "emergency_guidance": None,
                "triggered_rules": [],
                "factors": factors,
                "top_model_features": [],
                "ml_prediction": None,
                "requires_admin_review": True,
            }

        # 6. Normal ML recommendation (plus cosmetic lower-priority check & confidence guard).
        suggested = ml_result["predicted_priority"]
        confidence = ml_result["confidence"]
        reason_parts = [
            f"Predicted {suggested} by {self.model_name} (confidence: {confidence:.4f})."
        ]
        source = "ML"
        requires_review = False

        if safety["minor_cosmetic_signal"] and PRIORITY_ORDER[suggested] > PRIORITY_ORDER["LOW"]:
            suggested = "LOW"
            source = "ML_WITH_COSMETIC_RULE"
            terms = ", ".join(safety.get("cosmetic_matched_terms", []))
            reason_parts.append(
                f"Minor cosmetic damage rule applied ({terms}) with no safety/essential interruption flags."
            )
            requires_review = True

        if confidence < self.confidence_threshold:
            requires_review = True
            reason_parts.append(
                f"Confidence is below threshold ({self.confidence_threshold:.2f}); manual admin review recommended."
            )

        if suggested == "CRITICAL":
            requires_review = True
            reason_parts.append("CRITICAL priority recommendations always require admin review.")

        top_terms = [f["feature"] for f in ml_result["top_features"][:4]]
        if top_terms:
            reason_parts.append(f"Key active features: {', '.join(top_terms)}.")

        return {
            "suggested_priority": suggested,
            "confidence": confidence,
            "reason": " ".join(reason_parts),
            "model_name": self.model_name,
            "source": source,
            "safety_escalated": False,
            "emergency_guidance": None,
            "triggered_rules": [],
            "factors": factors,
            "top_model_features": ml_result["top_features"],
            "probabilities": ml_result["probabilities"],
            "requires_admin_review": requires_review,
        }


def _prettify_feature_name(raw: str) -> str:
    if raw.startswith("text__"):
        return f"text:'{raw[len('text__'):]}'"
    if raw.startswith("cat__"):
        return raw[len("cat__"):]
    if raw.startswith("num__"):
        return raw[len("num__"):]
    return raw


def _structured_fallback_priority(data: dict[str, Any], minor_cosmetic: bool) -> str:
    if data["essential_service_interrupted"] and data["people_affected"] >= 20:
        return "HIGH"
    if data["essential_service_interrupted"] or data["people_affected"] >= 15:
        return "HIGH"
    if minor_cosmetic and not data["recurring_issue"] and data["people_affected"] <= 5:
        return "LOW"
    if data["people_affected"] >= 5 or data["recurring_issue"]:
        return "MEDIUM"
    return "LOW"
