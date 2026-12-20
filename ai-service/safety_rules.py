"""Independent rule-based safety escalation engine for maintenance priority.

Safety rules ALWAYS execute independently of ML predictions and ALWAYS take
precedence for hazardous or emergency complaints. They never rely on the ML
model alone to protect people or property.
"""

from __future__ import annotations

import re
from typing import Any

from preprocessing import normalize_text

# Order matters: highest-severity emergency rules are evaluated first.
SAFETY_RULES: list[dict[str, Any]] = [
    {
        "id": "FIRE_SMOKE_GAS",
        "title": "Fire, Smoke, or Gas Hazard",
        "priority": "CRITICAL",
        "patterns": [
            r"\bfire\b",
            r"\bsmoke\b",
            r"\bsmoking\s+(?:panel|wire|box|socket|unit|board|machine)\b",
            r"\bflames?\b",
            r"\bgas\s+leak(?:age|ing)?\b",
            r"\bsmell\s+of\s+gas\b",
            r"\bexplosion\b",
            r"\bexplod(?:ed|ing)\b",
            r"\bfumes?\b.*\b(?:toxic|chemical|burning)\b",
            r"\bburning\s+smell\b",
            r"\bburnt\s+smell\b",
            r"\bmelted\s+plastic\b",
        ],
        "guidance": (
            "EMERGENCY: Evacuate the affected area immediately, trigger the nearest "
            "fire alarm if safe, do not use elevators, and contact emergency services "
            "and facility safety immediately."
        ),
    },
    {
        "id": "ELECTRICAL_SHOCK_OR_SPARK",
        "title": "Electrical Spark, Short Circuit, or Live Wire Hazard",
        "priority": "CRITICAL",
        "patterns": [
            r"\bspark(?:s|ing)?\b",
            r"\bshort\s+circuit\b",
            r"\bexposed\s+(?:live\s+)?wire(?:s|ing)?\b",
            r"\blive\s+terminals?\b",
            r"\belectric\s+shock\b",
            r"\bshock\s+felt\b",
            r"\belectrocut(?:ed|ion)\b",
            r"\bhanging\s+electric\s+wire\b",
            r"\bcracking\s+sound\b.*\b(?:panel|socket|plug)\b",
            r"\bpopping\s+sounds?\b.*\b(?:board|panel|breaker)\b",
        ],
        "guidance": (
            "URGENT SAFETY HAZARD: Keep everyone away from the affected fixture or panel. "
            "Do not touch exposed wires or wet switches. Isolate the main breaker only if "
            "safe and authorized, and dispatch a licensed electrician immediately."
        ),
    },
    {
        "id": "WATER_NEAR_ELECTRICAL",
        "title": "Major Water Leakage Near Electrical Equipment",
        "priority": "CRITICAL",
        "patterns": [
            r"(?:water|leak(?:ing|age)?|flood(?:ing|ed)?|seepage).{0,40}(?:electrical|panel|switch\s*board|socket|server|ups|wiring|outlet|junction\s*box)",
            r"(?:electrical|panel|switch\s*board|socket|server|ups|wiring|outlet|junction\s*box).{0,40}(?:water|leak(?:ing|age)?|flood(?:ing|ed)?|wet|dripping)",
            r"\bburst\s+(?:water\s+)?pipe\b",
            r"\bmajor\s+water\s+leak(?:age)?\b",
        ],
        "guidance": (
            "URGENT SAFETY HAZARD: Water near electrical or server equipment poses a "
            "severe electrocution and fire risk. Restrict access, avoid stepping in "
            "standing water, and arrange immediate power isolation and plumbing shutoff."
        ),
    },
    {
        "id": "STRUCTURAL_OR_ENTRAPMENT",
        "title": "Structural Failure, Broken Glass Hazard, or Entrapment",
        "priority": "CRITICAL",
        "patterns": [
            r"\btrapped\s+in(?:side)?\s+(?:the\s+)?(?:lift|elevator)\b",
            r"\belevator\s+stuck\s+with\b",
            r"\bceiling\s+collaps(?:e|ed|ing)\b",
            r"\bwall\s+collaps(?:e|ed|ing)\b",
            r"\bfalling\s+(?:concrete|plaster|ceiling|debris)\b",
            r"\bstructural\s+cracks?\b",
            r"\bshattered\s+glass\b",
            r"\bbroken\s+glass\s+shards\b",
            r"\bchemical\s+spill\b",
            r"\bsewage\s+(?:water\s+)?overflow(?:ing)?\b",
        ],
        "guidance": (
            "URGENT SAFETY HAZARD: Cordon off the area immediately to prevent injuries "
            "and notify facility safety / emergency response teams right away."
        ),
    },
]

_COSMETIC_LOW_PATTERNS: list[str] = [
    r"\bfaded\s+paint\b",
    r"\bminor\s+(?:scratch|scuff|crack|dent|stain|chip)\b",
    r"\bcosmetic\b",
    r"\bpaint\s+touch\s*up\b",
    r"\bnameplate\s+sticker\b",
    r"\bloose\s+poster\b",
    r"\bhairline\s+crack\b",
    r"\bnotice\s+board\s+poster\b",
    r"\bfingerprint\s+smudges?\b",
    r"\bdecorative\b",
]


def evaluate_safety_rules(
    description: str,
    *,
    safety_concern: bool = False,
    essential_service_interrupted: bool = False,
    people_affected: int = 0,
    category: str = "",
) -> dict[str, Any]:
    """Evaluate safety escalation rules independently of ML.

    Returns a structured dict containing whether escalation fired, forced
    priority (if any), matched rules, emergency guidance, and minor-cosmetic flag.
    """
    normalized = normalize_text(description)
    raw_lower = (description or "").lower()

    triggered_rules: list[dict[str, Any]] = []
    guidance_messages: list[str] = []

    for rule in SAFETY_RULES:
        matched_phrases: list[str] = []
        for pattern in rule["patterns"]:
            for match in re.finditer(pattern, normalized):
                matched_phrases.append(match.group(0))
            if not matched_phrases:
                for match in re.finditer(pattern, raw_lower):
                    matched_phrases.append(match.group(0))
        if matched_phrases:
            unique_matches = list(dict.fromkeys(matched_phrases))
            triggered_rules.append({
                "rule_id": rule["id"],
                "title": rule["title"],
                "priority": rule["priority"],
                "matched_terms": unique_matches,
            })
            if rule["guidance"] not in guidance_messages:
                guidance_messages.append(rule["guidance"])

    if triggered_rules:
        return {
            "escalated": True,
            "forced_priority": "CRITICAL",
            "triggered_rules": triggered_rules,
            "emergency_guidance": " ".join(guidance_messages),
            "minor_cosmetic_signal": False,
        }

    # Secondary safety-flag check: explicit safety_concern=true guarantees at least HIGH.
    if safety_concern:
        if essential_service_interrupted or people_affected >= 25 or category.strip().lower() == "electrical":
            return {
                "escalated": True,
                "forced_priority": "CRITICAL",
                "triggered_rules": [{
                    "rule_id": "EXPLICIT_SAFETY_HIGH_IMPACT",
                    "title": "Reported Safety Concern With High Impact",
                    "priority": "CRITICAL",
                    "matched_terms": ["safety_concern=true"],
                }],
                "emergency_guidance": (
                    "SAFETY ESCALATION: A safety concern was flagged together with "
                    "high impact or electrical risk. Inspect immediately and restrict "
                    "access until cleared by qualified staff."
                ),
                "minor_cosmetic_signal": False,
            }
        return {
            "escalated": True,
            "forced_priority": "HIGH",
            "triggered_rules": [{
                "rule_id": "EXPLICIT_SAFETY_CONCERN",
                "title": "User-Reported Safety Concern",
                "priority": "HIGH",
                "matched_terms": ["safety_concern=true"],
            }],
            "emergency_guidance": (
                "SAFETY NOTICE: Because a safety concern was reported, this request "
                "requires prompt inspection and admin review."
            ),
            "minor_cosmetic_signal": False,
        }

    # Minor cosmetic signal (never overrides risk flags or large crowd impact).
    cosmetic_matches: list[str] = []
    if not essential_service_interrupted and people_affected <= 5:
        for pattern in _COSMETIC_LOW_PATTERNS:
            for match in re.finditer(pattern, normalized):
                cosmetic_matches.append(match.group(0))

    return {
        "escalated": False,
        "forced_priority": None,
        "triggered_rules": [],
        "emergency_guidance": None,
        "minor_cosmetic_signal": bool(cosmetic_matches),
        "cosmetic_matched_terms": list(dict.fromkeys(cosmetic_matches)),
    }
