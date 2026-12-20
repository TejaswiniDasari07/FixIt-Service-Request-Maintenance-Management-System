"""Flask API for local maintenance complaint classification."""

from __future__ import annotations

import json
import os
from pathlib import Path

from flask import Flask, jsonify, request

from predict import ComplaintPredictor, DEFAULT_REPORT_PATH


def create_app(predictor: ComplaintPredictor | None = None) -> Flask:
    app = Flask(__name__)
    active_predictor = predictor if predictor is not None else ComplaintPredictor()

    @app.get("/health")
    def health():
        info = active_predictor.health_info()
        return jsonify(info), 200

    @app.get("/metrics")
    def metrics():
        report_path = Path(DEFAULT_REPORT_PATH)
        if not report_path.exists():
            return jsonify({"error": "Evaluation report not found. Run train_model.py first."}), 404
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

    return app


app = create_app()

if __name__ == "__main__":
    host = os.getenv("FLASK_HOST", "127.0.0.1")
    port = int(os.getenv("FLASK_PORT", "5001"))
    debug = os.getenv("FLASK_DEBUG", "false").lower() == "true"
    app.run(host=host, port=port, debug=debug)
