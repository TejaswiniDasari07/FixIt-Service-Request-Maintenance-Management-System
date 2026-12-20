"""Generates a curated, clearly labeled SYNTHETIC maintenance priority dataset.

IMPORTANT DATA TRANSPARENCY NOTE:
Every record in ``dataset/maintenance_priority.csv`` is SYNTHETICALLY generated
from realistic facility-maintenance scenarios for academic development and
evaluation. It does NOT represent real-world customer tickets or historical
SLA logs. Each row explicitly carries ``data_origin='synthetic_curated'``.

Class distribution mirrors realistic facility operations (CRITICAL is rarer):
- LOW (~25%)
- MEDIUM (~33%)
- HIGH (~28%)
- CRITICAL (~14%)

Duplicates and label contradictions are strictly prevented before saving.
"""

from __future__ import annotations

import csv
import random
from pathlib import Path

DATASET_PATH = Path(__file__).resolve().parent / "dataset" / "maintenance_priority.csv"

CATEGORIES = ["Electrical", "Plumbing", "HVAC", "Civil", "Cleaning", "IT Support", "Other"]
LOCATION_TYPES = [
    "Classroom",
    "Laboratory",
    "Office",
    "Washroom",
    "Corridor",
    "Hostel",
    "Cafeteria",
    "Server Room",
    "Outdoor / Parking",
    "Utility Room",
]

# Base realistic complaint templates per (priority, category) with structured variations.
TEMPLATES: dict[str, list[tuple[str, str, str]]] = {
    "LOW": [
        ("Civil", "Office", "Minor scuff marks visible along the cabin wall paint"),
        ("Civil", "Corridor", "Paint touch up needed near the notice board corner"),
        ("Civil", "Classroom", "Hairline crack in decorative plaster near the back wall"),
        ("Civil", "Office", "Small laminate chip on side edge of spare filing cabinet"),
        ("Civil", "Hostel", "Faded paint on balcony door outer frame"),
        ("Civil", "Corridor", "Door stopper rubber cap worn slightly in wing C"),
        ("Civil", "Classroom", "Window blind cord slightly tangled on the left side"),
        ("Civil", "Office", "Minor scratch on reception wooden counter top"),
        ("Cleaning", "Corridor", "Light dust noticed along the top edge of notice board"),
        ("Cleaning", "Classroom", "Chalk dust residue left along whiteboard tray"),
        ("Cleaning", "Outdoor / Parking", "A few dry leaves gathered near the garden bench"),
        ("Cleaning", "Office", "Fingerprint smudges visible on the glass cabin door"),
        ("Cleaning", "Cafeteria", "Table mat slightly stained near corner window seat"),
        ("Cleaning", "Hostel", "Cobweb observed near upper staircase ceiling corner"),
        ("Cleaning", "Corridor", "Recycling bin is nearly full near printer area"),
        ("Electrical", "Office", "Single decorative lobby spotlight bulb is dim"),
        ("Electrical", "Hostel", "Small bedside reading lamp switch feels slightly stiff"),
        ("Electrical", "Outdoor / Parking", "One garden pathway bollard light is dimmer than others"),
        ("Electrical", "Corridor", "Wall clock battery seems weak and runs two minutes slow"),
        ("Plumbing", "Washroom", "Very slow occasional drip from unused corner tap"),
        ("Plumbing", "Outdoor / Parking", "Drinking fountain knob feels slightly tight to turn"),
        ("Plumbing", "Hostel", "Shower head angle swivel is loose though water flows fine"),
        ("HVAC", "Office", "Air vent grille louver is slightly tilted toward one side"),
        ("HVAC", "Classroom", "AC remote holder bracket came loose from wall tape"),
        ("IT Support", "Office", "Requesting shortcut cleanup and minor app update on spare PC"),
        ("IT Support", "Classroom", "Second HDMI adapter needed as backup at podium"),
        ("IT Support", "Office", "Desktop wallpaper policy sync requested for new workstation"),
        ("IT Support", "Office", "Mouse scroll wheel feels slightly stiff on cubicle 4"),
        ("Other", "Office", "Requesting updated nameplate sticker outside cabin 207"),
        ("Other", "Corridor", "Last month event poster still pinned to hallway board"),
        ("Other", "Outdoor / Parking", "Inquiry about adding extra bicycle rack near block D"),
        ("Other", "Cafeteria", "General feedback requesting healthier snack options"),
        ("Other", "Office", "Asking about office timings during upcoming festival break"),
        ("Other", "Classroom", "Need three spare whiteboard markers delivered this week"),
        ("Other", "Hostel", "Requesting schedule details for next month fire drill"),
        ("Other", "Office", "Lost water bottle inquiry from yesterday afternoon meeting"),
    ],
    "MEDIUM": [
        ("Electrical", "Classroom", "One tube light near the rear row stopped turning on"),
        ("Electrical", "Office", "Power socket beside desk six has no output"),
        ("Electrical", "Hostel", "Ceiling fan regulator stuck on speed three in room 204"),
        ("Electrical", "Corridor", "Corridor LED panel keeps flickering intermittently"),
        ("Electrical", "Cafeteria", "Exhaust fan in pantry rotates slowly and hums"),
        ("Electrical", "Classroom", "Charging outlet near front bench is loose and unreliable"),
        ("Electrical", "Office", "Conference room spotlight switch feels unresponsive"),
        ("Electrical", "Outdoor / Parking", "Two parking pole lights did not turn on last evening"),
        ("Plumbing", "Washroom", "Washbasin tap drips steadily after shutting off"),
        ("Plumbing", "Washroom", "Toilet flush button sticks occasionally and needs second press"),
        ("Plumbing", "Cafeteria", "Kitchen sink drains slowly leaving shallow standing water"),
        ("Plumbing", "Hostel", "Shower head sprays water sideways due to worn nozzle"),
        ("Plumbing", "Utility Room", "Slow leak from faucet gasket into bucket below"),
        ("Plumbing", "Washroom", "Hand shower holder cracked and detached from wall"),
        ("Plumbing", "Office", "Pantry water filter outlet pipe has slow drip"),
        ("HVAC", "Office", "Room feels slightly warm in afternoon despite AC running"),
        ("HVAC", "Classroom", "Air conditioner swing flap stuck pointing downward"),
        ("HVAC", "Office", "Thermostat buttons require firm press to change temperature"),
        ("HVAC", "Hostel", "Window AC makes mild vibrating hum on high fan mode"),
        ("HVAC", "Cafeteria", "Ventilation fan feels weak during peak lunch crowd"),
        ("HVAC", "Laboratory", "Musty odor noticed for first minute when AC turns on"),
        ("Civil", "Classroom", "Student bench leg wobbles and needs tightening"),
        ("Civil", "Office", "Office swivel chair caster wheel cracked and rolls unevenly"),
        ("Civil", "Hostel", "Cupboard door hinge loose and does not shut flush"),
        ("Civil", "Corridor", "One loose ceramic floor tile shifts slightly when stepped on"),
        ("Civil", "Office", "Sliding window track is stiff and hard to open fully"),
        ("Civil", "Classroom", "Whiteboard bottom marker tray bracket came loose"),
        ("Civil", "Washroom", "Restroom stall latch bolt does not line up smoothly"),
        ("Cleaning", "Cafeteria", "Food crumbs and sticky stains left on corner tables"),
        ("Cleaning", "Classroom", "Classroom needs sweeping and mopping after workshop"),
        ("Cleaning", "Washroom", "Hand soap dispenser empty and mirror needs wiping"),
        ("Cleaning", "Corridor", "Muddy footprints tracked across main lobby tiles"),
        ("Cleaning", "Hostel", "Garbage bin overflowing on second floor landing"),
        ("Cleaning", "Office", "Coffee spill stain on reception hallway carpet"),
        ("IT Support", "Office", "Office printer shows low toner warning on floor 3"),
        ("IT Support", "Classroom", "Projector focus looks slightly blurry on lecture screen"),
        ("IT Support", "Office", "Shared scanner occasionally feeds crooked pages"),
        ("IT Support", "Hostel", "WiFi speed slows down noticeably in wing B evenings"),
        ("IT Support", "Office", "VPN disconnects periodically during remote sessions"),
        ("IT Support", "Laboratory", "Lab keyboard keys sticking on workstation 9"),
        ("IT Support", "Office", "Need email password reset for returning staff member"),
        ("Other", "Outdoor / Parking", "Torn welcome banner at main gate needs replacement"),
        ("Other", "Office", "Need trolley assistance moving three archived boxes"),
        ("Other", "Classroom", "Requesting seating rearrangement for Friday seminar"),
        ("Other", "Corridor", "Directional arrow sign peeled off near staircase"),
    ],
    "HIGH": [
        ("Electrical", "Classroom", "Ceiling fan stopped working completely during afternoon class"),
        ("Electrical", "Laboratory", "Entire lab bench row lost power mid experiment"),
        ("Electrical", "Office", "Main floor circuit breaker tripped twice within an hour"),
        ("Electrical", "Hostel", "Electric geyser stopped heating water for wing A rooms"),
        ("Electrical", "Server Room", "UPS backup battery failed self test and alarms loudly"),
        ("Electrical", "Corridor", "Complete outage of lighting circuit along floor two"),
        ("Electrical", "Cafeteria", "Power outage cut supply to kitchen refrigerators"),
        ("Electrical", "Office", "Severe voltage fluctuation rebooting staff computers"),
        ("Plumbing", "Washroom", "No running water supply on entire third floor restrooms"),
        ("Plumbing", "Laboratory", "Water is leaking steadily from the ceiling into lab"),
        ("Plumbing", "Washroom", "Drainage line completely blocked and backing up onto floor"),
        ("Plumbing", "Hostel", "Overhead water tank overflowing continuously onto terrace"),
        ("Plumbing", "Utility Room", "Main water inlet valve jammed preventing supply shutoff"),
        ("Plumbing", "Cafeteria", "Grease trap overflowing wastewater into kitchen corridor"),
        ("Plumbing", "Washroom", "Multiple toilets out of order with zero flush pressure"),
        ("HVAC", "Server Room", "Server room AC stopped cooling and temperature rising fast"),
        ("HVAC", "Classroom", "Split AC blowing warm air leaving full room uncomfortably hot"),
        ("HVAC", "Laboratory", "Lab exhaust fume hood suction dropped sharply"),
        ("HVAC", "Office", "Central AC chiller down across entire fourth floor"),
        ("HVAC", "Classroom", "Water dripping heavily from indoor AC unit over desks"),
        ("HVAC", "Cafeteria", "Kitchen exhaust ventilation stopped leaving room smoky"),
        ("Civil", "Office", "Main office door lock jammed preventing room from closing"),
        ("Civil", "Corridor", "Staircase handrail snapped loose creating fall hazard"),
        ("Civil", "Classroom", "Window glass pane cracked deeply and vibrates in wind"),
        ("Civil", "Outdoor / Parking", "Large deep pothole at main driveway damaging vehicles"),
        ("Civil", "Hostel", "Waterproofing failure peeling ceiling plaster onto bed"),
        ("Civil", "Office", "Fire exit metal door rusted shut at lower corner"),
        ("Cleaning", "Cafeteria", "Cockroaches and rodents sighted around kitchen pantry"),
        ("Cleaning", "Washroom", "Vomit and foul biohazard spill blocking corridor entrance"),
        ("Cleaning", "Outdoor / Parking", "Oil spill across steep parking ramp creating slip risk"),
        ("Cleaning", "Washroom", "Strong sewage stench and wet slippery restroom floor"),
        ("IT Support", "Classroom", "Campus WiFi completely down across entire block A"),
        ("IT Support", "Laboratory", "Exam portal network unreachable on all lab desktops"),
        ("IT Support", "Server Room", "Database backup server offline since early morning"),
        ("IT Support", "Office", "Biometric attendance and access reader totally dead"),
        ("IT Support", "Classroom", "Auditorium projector and audio failed before keynote"),
        ("IT Support", "Outdoor / Parking", "Main gate CCTV cameras offline with black feed"),
        ("IT Support", "Office", "Core router blinking red with total internet outage"),
    ],
    "CRITICAL": [
        ("Electrical", "Laboratory", "Electric switch board is sparking violently near wet bench"),
        ("Electrical", "Corridor", "Exposed live wires hanging low across student stairwell"),
        ("Electrical", "Server Room", "Thick smoke and burning smell coming from UPS rack"),
        ("Electrical", "Hostel", "Strong electric shock felt from metal water cooler body"),
        ("Electrical", "Utility Room", "Short circuit flames inside main distribution panel"),
        ("Electrical", "Classroom", "Power strip melted with smoke pouring out beside desks"),
        ("Electrical", "Office", "Junction box sparking and popping loudly above ceiling"),
        ("Plumbing", "Server Room", "Water pouring heavily onto live server rack cables"),
        ("Plumbing", "Utility Room", "Major burst pipe flooding electrical switchgear room"),
        ("Plumbing", "Laboratory", "Water leaking from ceiling directly onto electrical panel"),
        ("Plumbing", "Outdoor / Parking", "Raw sewage overflowing rapidly across cafeteria entry"),
        ("HVAC", "Laboratory", "Toxic chemical fumes backing up inside closed chemistry lab"),
        ("HVAC", "Server Room", "Complete cooling failure with server room over 42 degrees"),
        ("HVAC", "Cafeteria", "Strong gas leak smell coming from kitchen pipeline"),
        ("Civil", "Corridor", "Heavy ceiling concrete chunk fell onto busy hallway"),
        ("Civil", "Classroom", "Shattered window glass shards scattered across front seats"),
        ("Civil", "Outdoor / Parking", "Deep structural cracks opening along concrete balcony wall"),
        ("Civil", "Corridor", "Two people trapped inside stuck elevator between floors"),
        ("Cleaning", "Laboratory", "Uncontained chemical spill spreading across lab doorway"),
        ("IT Support", "Server Room", "Critical malware alert actively encrypting shared servers"),
        ("IT Support", "Server Room", "Smoke alarm triggered above main core network rack"),
    ],
}

# Realistic phrasing variations so distinct rows stay natural and diverse.
PREFIXES = [
    "",
    "Please check — ",
    "Observed today: ",
    "Since morning, ",
    "Reported by staff: ",
    "Noticed recently: ",
    "Follow up needed: ",
]

SUFFIXES = [
    "",
    " in block A",
    " on the second floor",
    " near wing B",
    " affecting daily work",
    " since yesterday",
]


def sample_structured_features(priority: str, rng: random.Random) -> dict[str, int | bool]:
    """Sample realistic structured context matching each priority level with overlap/noise."""
    if priority == "LOW":
        people = rng.choices([1, 2, 3, 5, 8], weights=[35, 30, 20, 10, 5])[0]
        safety = rng.random() < 0.01
        essential = rng.random() < 0.02
        recurring = rng.random() < 0.12
    elif priority == "MEDIUM":
        people = rng.choices([1, 3, 5, 10, 15, 25], weights=[15, 20, 25, 20, 15, 5])[0]
        safety = rng.random() < 0.04
        essential = rng.random() < 0.12
        recurring = rng.random() < 0.30
    elif priority == "HIGH":
        people = rng.choices([5, 10, 20, 35, 50, 80], weights=[10, 15, 25, 25, 15, 10])[0]
        safety = rng.random() < 0.28
        essential = rng.random() < 0.72
        recurring = rng.random() < 0.45
    else:  # CRITICAL
        people = rng.choices([10, 25, 40, 60, 100, 150], weights=[10, 15, 20, 25, 15, 15])[0]
        safety = rng.random() < 0.88
        essential = rng.random() < 0.90
        recurring = rng.random() < 0.38

    return {
        "people_affected": people,
        "safety_concern": safety,
        "essential_service_interrupted": essential,
        "recurring_issue": recurring,
    }


def build_priority_dataset(seed: int = 42) -> None:
    rng = random.Random(seed)
    DATASET_PATH.parent.mkdir(parents=True, exist_ok=True)

    target_counts = {
        "LOW": 160,
        "MEDIUM": 210,
        "HIGH": 180,
        "CRITICAL": 90,
    }

    rows: list[dict[str, object]] = []
    seen_keys: set[tuple[str, str, str, int, bool, bool, bool]] = set()
    seen_desc_only: set[str] = set()

    for priority, target in target_counts.items():
        base_items = TEMPLATES[priority]
        created = 0
        attempts = 0

        # First emit every base template cleanly once.
        for category, loc_type, desc in base_items:
            feats = sample_structured_features(priority, rng)
            key = (
                desc.lower(),
                category,
                loc_type,
                int(feats["people_affected"]),
                bool(feats["safety_concern"]),
                bool(feats["essential_service_interrupted"]),
                bool(feats["recurring_issue"]),
            )
            seen_keys.add(key)
            seen_desc_only.add(desc.lower())
            rows.append({
                "description": desc,
                "category": category,
                "location_type": loc_type,
                **feats,
                "priority": priority,
                "data_origin": "synthetic_curated",
            })
            created += 1

        # Expand with distinct natural phrasing & context variants (no duplicate descriptions).
        while created < target and attempts < target * 25:
            attempts += 1
            category, default_loc, base_desc = rng.choice(base_items)
            prefix = rng.choice(PREFIXES)
            suffix = rng.choice(SUFFIXES)
            if not prefix and not suffix:
                continue

            desc_body = base_desc[0].lower() + base_desc[1:] if prefix else base_desc
            full_desc = " ".join(f"{prefix}{desc_body}{suffix}".strip().split())
            if full_desc.lower() in seen_desc_only:
                continue

            loc_type = default_loc if rng.random() < 0.75 else rng.choice(LOCATION_TYPES)
            feats = sample_structured_features(priority, rng)
            key = (
                full_desc.lower(),
                category,
                loc_type,
                int(feats["people_affected"]),
                bool(feats["safety_concern"]),
                bool(feats["essential_service_interrupted"]),
                bool(feats["recurring_issue"]),
            )
            if key in seen_keys:
                continue

            seen_keys.add(key)
            seen_desc_only.add(full_desc.lower())
            rows.append({
                "description": full_desc,
                "category": category,
                "location_type": loc_type,
                **feats,
                "priority": priority,
                "data_origin": "synthetic_curated",
            })
            created += 1

    rng.shuffle(rows)

    fieldnames = [
        "description",
        "category",
        "location_type",
        "people_affected",
        "safety_concern",
        "essential_service_interrupted",
        "recurring_issue",
        "priority",
        "data_origin",
    ]
    with DATASET_PATH.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(rows)

    print(f"Priority dataset written to: {DATASET_PATH}")
    print(f"Total unique samples: {len(rows)}")
    for p in ["LOW", "MEDIUM", "HIGH", "CRITICAL"]:
        count = sum(1 for r in rows if r["priority"] == p)
        pct = 100.0 * count / len(rows)
        print(f"  - {p}: {count} ({pct:.1f}%)")


if __name__ == "__main__":
    build_priority_dataset()
