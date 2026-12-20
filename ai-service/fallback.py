"""Transparent rule-based fallback classifier.

Invoked only when:
- Input description is empty/whitespace.
- The trained ML model artifact is unavailable or fails to load.
- The ML model's calibrated confidence is below the configured threshold.
"""

from __future__ import annotations

import re
from typing import Any

from preprocessing import normalize_text

CATEGORY_RULES: dict[str, list[str]] = {
    "Electrical": [
        "fan", "ceiling fan", "light", "tube light", "bulb", "led", "switch",
        "socket", "plug", "outlet", "power", "voltage", "breaker", "mcb",
        "fuse", "short circuit", "spark", "sparking", "wire", "wiring",
        "ups", "inverter", "generator", "blackout", "shock", "geyser",
        "water heater", "heater", "lamp", "flickering", "stabilizer", "earthing",
        "extension board", "street light", "emergency light",
    ],
    "Plumbing": [
        "pipe", "leak", "leaking", "water", "tap", "faucet", "sink", "basin",
        "flush", "toilet", "urinal", "drain", "drainage", "clogged", "blocked",
        "overflow", "overflowing", "sewage", "shower", "cistern", "valve",
        "water tank", "pump", "seepage", "pipeline", "washbasin", "commode",
        "water pressure", "no water", "jet spray", "plumbing",
    ],
    "HVAC": [
        "ac", "air conditioner", "cooling", "chiller", "duct", "vent",
        "ventilation", "thermostat", "exhaust", "blower", "compressor",
        "refrigerant", "hvac", "room temperature", "too hot", "too cold",
        "stuffy", "airflow", "warm air", "filter", "split ac", "window ac",
        "central ac", "condenser", "ahu", "humid", "fumes",
    ],
    "Civil": [
        "wall", "crack", "cracked", "ceiling", "plaster", "paint", "peeling",
        "tile", "tiles", "floor", "flooring", "door", "hinge", "lock", "latch",
        "handle", "window", "glass", "shattered", "frame", "roof", "roofing",
        "staircase", "railing", "pavement", "pothole", "concrete", "brick",
        "masonry", "bench", "desk", "chair", "table", "cupboard", "shelf",
        "false ceiling", "wood", "carpentry", "whiteboard", "blackboard",
        "partition", "damp", "mortar", "curtain", "blind",
    ],
    "Cleaning": [
        "clean", "cleaning", "dirty", "dust", "dusty", "trash", "garbage",
        "bin", "dustbin", "waste", "spill", "spilled", "stain", "smell",
        "foul smell", "odor", "odour", "washroom", "restroom", "sweep",
        "mop", "sanitize", "sanitation", "hygiene", "pest", "cockroach",
        "rodent", "rat", "mosquito", "cobweb", "litter", "mud", "housekeeping",
        "soap", "tissue", "janitor", "unclean", "mess", "dead",
    ],
    "IT Support": [
        "wifi", "internet", "network", "lan", "ethernet", "router", "modem",
        "computer", "pc", "laptop", "desktop", "monitor", "screen", "keyboard",
        "mouse", "printer", "scanner", "projector", "smart board", "hdmi",
        "usb", "software", "os", "windows", "login", "password", "account",
        "email", "vpn", "server", "firewall", "biometric", "cctv", "camera",
        "mic", "microphone", "speaker", "audio", "ip address", "dns", "port",
        "system", "software crash", "virus", "malware", "slow network",
    ],
}


def _match_phrase(normalized_text: str, phrase: str) -> bool:
    pattern = r"\b" + re.escape(phrase) + r"\b"
    return re.search(pattern, normalized_text) is not None


def rule_based_classify(description: str) -> dict[str, Any]:
    """Classify text using transparent keyword matching as a fallback."""
    normalized = normalize_text(description)
    if not normalized:
        return {
            "predicted_category": "Other",
            "confidence": 0.0,
            "source": "RULE_FALLBACK_EMPTY",
            "matched_keywords": [],
            "reason": "Input description is empty or contains no usable text.",
        }

    matches_by_category: dict[str, list[str]] = {}
    for category, keywords in CATEGORY_RULES.items():
        matched = [kw for kw in keywords if _match_phrase(normalized, kw)]
        if matched:
            matches_by_category[category] = matched

    if not matches_by_category:
        return {
            "predicted_category": "Other",
            "confidence": 0.0,
            "source": "RULE_FALLBACK_NO_MATCH",
            "matched_keywords": [],
            "reason": "No confident ML prediction and no rule keywords matched; routed to Other for manual review.",
        }

    # Prefer the category with more distinct keyword matches; break ties by longer phrase specificity.
    best_category, best_keywords = max(
        matches_by_category.items(),
        key=lambda item: (len(item[1]), sum(len(k) for k in item[1])),
    )

    return {
        "predicted_category": best_category,
        "confidence": None,
        "source": "RULE_FALLBACK",
        "matched_keywords": best_keywords,
        "reason": f"Rule-based fallback matched keywords for {best_category}: {', '.join(best_keywords)}.",
    }
