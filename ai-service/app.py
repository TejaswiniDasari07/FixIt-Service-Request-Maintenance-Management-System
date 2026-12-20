"""Flask API for local maintenance complaint classification and priority prediction."""

from __future__ import annotations

import json
import os
from pathlib import Path

from flask import Flask, jsonify, request

from predict import ComplaintPredictor, DEFAULT_REPORT_PATH
from predict_priority import DEFAULT_PRIORITY_REPORT_PATH, PriorityPredictor


def create_app(
    predictor: ComplaintPredictor | None = None,
    priority_predictor: PriorityPredictor | None = None,
) -> Flask:
    app = Flask(__name__)
    active_predictor = predictor if predictor is not None else ComplaintPredictor()
    active_priority = (
        priority_predictor if priority_predictor is not None else PriorityPredictor()
    )

    @app.get("/health")
    def health():
        info = active_predictor.health_info()
        info.update(active_priority.health_info())
        if not active_predictor.is_model_loaded or not active_priority.is_model_loaded:
            info["status"] = "degraded"
        return jsonify(info), 200

    @app.get("/metrics")
    def metrics():
        report_path = Path(DEFAULT_REPORT_PATH)
        if not report_path.exists():
            return jsonify({"error": "Evaluation report not found. Run train_model.py first."}), 404
        return jsonify(json.loads(report_path.read_text(encoding="utf-8"))), 200

    @app.get("/priority-metrics")
    def priority_metrics():
        report_path = Path(DEFAULT_PRIORITY_REPORT_PATH)
        if not report_path.exists():
            return jsonify({
                "error": "Priority evaluation report not found. Run train_priority_model.py first."
            }), 404
        return jsonify(json.loads(report_path.read_text(encoding="utf-8"))), 200

    @app.post("/predict-category")
    def predict_category():
        payload = request.get_json(silent=True)
        if payload is None or not isinstance(payload, dict):
            return jsonify({
                "error": "Invalid JSON body. Expected {\"description\": \"...\"}."
            }), 400

        description = payload.get("description", "")
        if description is not None and not isinstance(description, str):
            return jsonify({
                "error": "'description' must be a string."
            }), 400

        result = active_predictor.predict_category(description)
        return jsonify(result), 200

    @app.post("/predict-priority")
    def predict_priority():
        payload = request.get_json(silent=True)
        if payload is None or not isinstance(payload, dict):
            return jsonify({
                "error": "Invalid JSON body. Expected JSON object with complaint details."
            }), 400

        try:
            result = active_priority.predict_priority(payload)
        except ValueError as exc:
            return jsonify({"error": str(exc)}), 400

        return jsonify(result), 200

    return app


app = create_app()

if __name__ == "__main__":
    host = os.getenv("FLASK_HOST", "127.0.0.1")
    port = int(os.getenv("FLASK_PORT", "5001"))
    debug = os.getenv("FLASK_DEBUG", "false").lower() == "true"
    app.run(host=host, port=port, debug=debug)
