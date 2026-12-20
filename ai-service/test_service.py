"""Pytest test suite for the standalone Flask maintenance classifier & priority service."""

from __future__ import annotations

from pathlib import Path

from app import create_app
from predict import ComplaintPredictor
from predict_priority import PriorityPredictor


def _client(
    predictor: ComplaintPredictor | None = None,
    priority_predictor: PriorityPredictor | None = None,
):
    app = create_app(predictor=predictor, priority_predictor=priority_predictor)
    app.config["TESTING"] = True
    return app.test_client()


def test_health_endpoint():
    client = _client()
    resp = client.get("/health")
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["status"] == "ok"
    assert data["model_available"] is True
    assert data["priority_model_available"] is True
    assert data["safety_rules_enabled"] is True
    assert len(data["categories"]) == 7


def test_metrics_endpoints():
    client = _client()
    cat_resp = client.get("/metrics")
    assert cat_resp.status_code == 200
    assert len(cat_resp.get_json()["models"]) == 3

    pri_resp = client.get("/priority-metrics")
    assert pri_resp.status_code == 200
    pri_data = pri_resp.get_json()
    assert len(pri_data["models"]) == 4
    assert pri_data["selected_model"]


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
        assert 0.0 <= data["confidence"] <= 1.0


def test_empty_and_whitespace_category_fallback():
    client = _client()
    for text in ["", "   ", "!!!"]:
        resp = client.post("/predict-category", json={"description": text})
        assert resp.status_code == 200
        data = resp.get_json()
        assert data["predicted_category"] == "Other"
        assert data["fallback_used"] is True
        assert data["source"] == "RULE_FALLBACK_EMPTY"


def test_unknown_category_routes_honestly():
    client = _client()
    resp = client.post("/predict-category", json={"description": "xyzzy frobnicate purple telemetry"})
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["predicted_category"] in {"Other", "Electrical", "Plumbing", "HVAC", "Civil", "Cleaning", "IT Support"}
    if data["fallback_used"]:
        assert data["predicted_category"] == "Other"


def test_low_confidence_category_forces_fallback():
    strict_predictor = ComplaintPredictor(confidence_threshold=0.99)
    client = _client(predictor=strict_predictor)
    resp = client.post("/predict-category", json={"description": "something strange near the corridor"})
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["fallback_used"] is True
    assert "below threshold" in data["fallback_reason"]


def test_category_model_unavailable_fallback():
    missing_predictor = ComplaintPredictor(
        model_path=Path("models/does_not_exist.joblib"),
        metadata_path=Path("models/does_not_exist.json"),
    )
    client = _client(predictor=missing_predictor)
    assert client.get("/health").get_json()["status"] == "degraded"
    data = client.post("/predict-category", json={"description": "water pipe is leaking badly"}).get_json()
    assert data["predicted_category"] == "Plumbing"
    assert data["fallback_used"] is True


def test_invalid_category_json_returns_400():
    client = _client()
    assert client.post("/predict-category", data="not json", content_type="application/json").status_code == 400
    assert client.post("/predict-category", json={"description": 12345}).status_code == 400


# --- Phase 5: Priority Prediction & Safety Rules Tests ---

def test_priority_minor_complaint():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "Minor scuff marks and faded paint along the office wall",
        "category": "Civil",
        "location_type": "Office",
        "people_affected": 2,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] == "LOW"
    assert data["safety_escalated"] is False
    assert data["factors"]


def test_priority_medium_issue():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "Washbasin tap drips steadily after shutting off",
        "category": "Plumbing",
        "location_type": "Washroom",
        "people_affected": 8,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": True,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] in {"MEDIUM", "HIGH"}
    assert data["safety_escalated"] is False
    assert data["confidence"] is not None


def test_priority_major_service_interruption():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "Central AC chiller down across entire fourth floor",
        "category": "HVAC",
        "location_type": "Office",
        "people_affected": 50,
        "safety_concern": False,
        "essential_service_interrupted": True,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] in {"HIGH", "CRITICAL"}
    assert data["reason"]


def test_priority_safety_electrical_sparks_escalates():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "Electrical switch board is sparking with exposed live wires",
        "category": "Electrical",
        "location_type": "Classroom",
        "people_affected": 2,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] == "CRITICAL"
    assert data["safety_escalated"] is True
    assert data["requires_admin_review"] is True
    assert data["emergency_guidance"]
    assert data["triggered_rules"]


def test_priority_fire_or_smoke_escalates_even_without_ml_model():
    missing_priority = PriorityPredictor(
        model_path=Path("models/does_not_exist.joblib"),
        metadata_path=Path("models/does_not_exist.json"),
    )
    client = _client(priority_predictor=missing_priority)
    resp = client.post("/predict-priority", json={
        "description": "Thick smoke and fire seen inside the utility room panel",
        "category": "Electrical",
        "location_type": "Utility Room",
        "people_affected": 1,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] == "CRITICAL"
    assert data["safety_escalated"] is True
    assert data["source"] == "SAFETY_RULE"
    assert "Evacuate" in data["emergency_guidance"]


def test_priority_empty_description_fallback():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "   ",
        "category": "Other",
        "location_type": "Office",
        "people_affected": 1,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["source"] == "FALLBACK_EMPTY_INPUT"
    assert data["requires_admin_review"] is True


def test_priority_invalid_structured_inputs_return_400():
    client = _client()
    bad_payloads = [
        {"description": "Leak", "people_affected": -5},
        {"description": "Leak", "people_affected": "many"},
        {"description": "Leak", "people_affected": True},
        {"description": "Leak", "safety_concern": "yes"},
        {"description": "Leak", "essential_service_interrupted": 1},
        {"description": 42},
    ]
    for payload in bad_payloads:
        resp = client.post("/predict-priority", json=payload)
        assert resp.status_code == 400, f"Expected 400 for {payload}, got {resp.status_code}"


def test_priority_unknown_complaint():
    client = _client()
    resp = client.post("/predict-priority", json={
        "description": "Unusual unspecified request near courtyard",
        "category": "Other",
        "location_type": "Outdoor / Parking",
        "people_affected": 1,
        "safety_concern": False,
        "essential_service_interrupted": False,
        "recurring_issue": False,
    })
    assert resp.status_code == 200
    data = resp.get_json()
    assert data["suggested_priority"] in {"LOW", "MEDIUM", "HIGH", "CRITICAL"}
    assert data["reason"]
