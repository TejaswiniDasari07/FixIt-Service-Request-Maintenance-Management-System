"""Text preprocessing utilities for maintenance complaint classification.

Keeps domain-specific technical abbreviations (e.g., ac, hvac, mcb, led, ups,
lan, wifi, vpn, hdmi, dns, pc) intact while normalizing whitespace, punctuation,
and common spelling variants found in user complaints.
"""

from __future__ import annotations

import re

# Normalize common spelling variants / shorthand without stripping meaning.
_TERM_NORMALIZATION: list[tuple[re.Pattern[str], str]] = [
    (re.compile(r"\bwi[\s\-]?fi\b"), "wifi"),
    (re.compile(r"\ba\s*/\s*c\b"), "ac"),
    (re.compile(r"\bair[\s\-]?con(?:ditioner|ditioning)?\b"), "air conditioner"),
    (re.compile(r"\bgeas?er\b"), "geyser"),
    (re.compile(r"\bleakge\b|\bleakng\b|\bleeking\b"), "leaking"),
    (re.compile(r"\bflickring\b|\bflikering\b"), "flickering"),
    (re.compile(r"\bcloged\b|\bcloggd\b"), "clogged"),
    (re.compile(r"\bbrokn\b|\bbroekn\b"), "broken"),
    (re.compile(r"\bprojecor\b|\bprojectr\b"), "projector"),
    (re.compile(r"\bprintr\b"), "printer"),
    (re.compile(r"\bswithc\b|\bswch\b"), "switch"),
    (re.compile(r"\bwirng\b"), "wiring"),
    (re.compile(r"\belevatr\b"), "elevator"),
    (re.compile(r"\bwashrm\b|\brestrm\b"), "washroom"),
    (re.compile(r"\bfurnitre\b"), "furniture"),
    (re.compile(r"\bventilation\b"), "ventilation"),
    (re.compile(r"\bthermostate\b"), "thermostat"),
    (re.compile(r"\bnot\s+workng\b|\bnot\s+wrking\b|\bnt\s+working\b"), "not working"),
]

_NON_ALNUM_PATTERN = re.compile(r"[^a-z0-9\s]")
_WHITESPACE_PATTERN = re.compile(r"\s+")


def normalize_text(text: str | None) -> str:
    """Normalize a complaint description for TF-IDF feature extraction."""
    if not text:
        return ""

    cleaned = str(text).lower().strip()

    for pattern, replacement in _TERM_NORMALIZATION:
        cleaned = pattern.sub(replacement, cleaned)

    cleaned = _NON_ALNUM_PATTERN.sub(" ", cleaned)
    cleaned = _WHITESPACE_PATTERN.sub(" ", cleaned).strip()
    return cleaned
