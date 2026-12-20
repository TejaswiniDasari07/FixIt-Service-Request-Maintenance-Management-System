"""Pytest test suite for the standalone Flask maintenance classifier."""

from __future__ import annotations

from pathlib import Path

from app import create_app
from predict import ComplaintPredictor


def _client(predictor: ComplaintPredictor | None = None):
    app = create_app(predictor=predictor)
    app.config["TESTING"] = True
    return app.test_client()


def test_health_endpoint():
    client = _client()
    resp = client.get("/health")
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["status"] == "ok"
    assert data["model_available"] is True
    assert data["model_name"]
    assert len(data["categories"]) == 7


def test_metrics_endpoint():
    client = _client()
    resp = client.get("/metrics")
    assert resp.status_code == 200
    data = resp.get_json()
    assert len(data["models"]) == 3
    assert data["selected_model"]


def test_category_predictions():
    client = _client()
    cases = [
        ("The classroom fan is not working", "Electrical"),
        ("Water pipe is leaking under the washroom sink", "Plumbing"),
        ("Split AC is blowing warm air and not cooling", "HVAC"),
        ("Deep crack appeared in the concrete wall and peeling plaster", "Civil"),
        ("Washroom is very dirty and garbage bin is overflowing", "Cleaning"),
        ("Campus WiFi keeps disconnecting and projector has no HDMI signal", "IT Support"),
    ]
    for description, expected in cases:
        resp = client.post("/predict-category", json={"description": description})
        assert resp.status_code == 200
        data = resp.get_json()
        assert data["predicted_category"] == expected, f"Expected {expected} for '{description}', got {data}"
        assert data["confidence"] is not None
        assert 0.0 <= data["confidence"] <= 1.0
        assert data["model_name"]


def test_empty_and_whitespace_input_triggers_fallback():
    client = _client()
    for text in ["", "   ", "!!!"]:
        resp = client.post("/predict-category", json={"description": text})
        assert resp.status_code == 200
        data = resp.get_json()
        assert data["predicted_category"] == "Other"
        assert data["fallback_used"] is True
        assert data["source"] == "RULE_FALLBACK_EMPTY"
        assert data["confidence"] == 0.0


def test_unknown_complaint_routes_honestly():
    client = _client()
    resp = client.post("/predict-category", json={"description": "xyzzy frobnicate purple telemetry"})
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["predicted_category"] in {"Other", "Electrical", "Plumbing", "HVAC", "Civil", "Cleaning", "IT Support"}
    if data["fallback_used"]:
        assert data["predicted_category"] == "Other"


def test_low_confidence_threshold_forces_fallback():
    strict_predictor = ComplaintPredictor(confidence_threshold=0.99)
    client = _client(predictor=strict_predictor)
    resp = client.post("/predict-category", json={"description": "something strange near the corridor"})
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["fallback_used"] is True
    assert "below threshold" in data["fallback_reason"]


def test_model_unavailable_triggers_transparent_fallback():
    missing_predictor = ComplaintPredictor(
        model_path=Path("models/does_not_exist.joblib"),
        metadata_path=Path("models/does_not_exist.json"),
    )
    assert missing_predictor.is_model_loaded is False

    client = _client(predictor=missing_predictor)
    health = client.get("/health").get_json()
    assert health["status"] == "degraded"
    assert health["model_available"] is False

    resp = client.post("/predict-category", json={"description": "water pipe is leaking badly"})
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["predicted_category"] == "Plumbing"
    assert data["fallback_used"] is True
    assert data["source"] == "RULE_FALLBACK"


def test_invalid_json_returns_400():
    client = _client()
    resp = client.post("/predict-category", data="not json", content_type="application/json")
    assert resp.status_code == 400
    resp2 = client.post("/predict-category", json={"description": 12345})
    assert resp2.status_code == 400
