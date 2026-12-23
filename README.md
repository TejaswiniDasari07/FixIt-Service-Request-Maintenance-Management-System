# FixIt — AI-Powered Service Request Classification & Intelligent Maintenance Management System

A full-stack three-tier maintenance management platform combining **React 19 + Vite 8**, **Java 25 + Spring Boot 4.2.1 + MySQL 8.0 (Flyway)**, and an independent local **Python 3.13 + Flask + Scikit-learn** AI/ML microservice (zero paid APIs or external LLMs).

## Key Features
- **Authentication & RBAC:** Single login page with Spring Security + native Nimbus HS256 JWT via HttpOnly `SameSite=Lax` cookies (`ADMIN`, `USER`, `TECHNICIAN`), immediate disabled-user & role-change token revocation, public registration locked to `USER`, and React protected routes.
- **AI Complaint Classification:** Locally trained `TF-IDF + Calibrated Linear SVM` pipeline (`7` categories, `80.61%` held-out test accuracy on curated synthetic dataset) with transparent rule-based fallback.
- **AI Priority Prediction & Safety Escalation:** `ColumnTransformer + Gradient Boosting` pipeline (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`; `89.84%` test accuracy, `18/18` `CRITICAL` recall on curated synthetic dataset) paired with an independent emergency safety rule engine covering **Home**, Classroom, Laboratory, Office, and more.
- **Human-in-the-Loop Admin Review:** Immutable AI prediction audit fields, accept/override workflow, emergency attention flags, and graceful non-blocking fallback when the Python service is offline.
- **Automatic Technician Assignment & Recommendation:** Transactional auto-assignment on complaint submission using rule-based weighted scoring (`50%` specialization, `25%` availability, `25%` workload balance) with sub-role keyword tie-breaking, pessimistic row locking (`FOR UPDATE`), active-account checks, manual-assignment fallback when unavailable, and admin override tracking.
- **Expanded Technician Management:** Idempotently seeded roster across **8 maintenance categories** (`Electrical`, `Plumbing`, `HVAC`, `Civil`, `IT Support`, `Cleaning`, `Security and Safety`, `General Maintenance`) with `role_title`, `skills`, `experience_years`, `AVAILABLE`/`BUSY`/`UNAVAILABLE` tracking, search/filter UI, details view, and account activation/deactivation.
- **Analytics & Reports:** Recharts dashboard with date filters, live MySQL KPIs, Requests by Location Type, technician workload & AI log analytics, plus downloadable **PDF**, **Excel (`.xlsx`)**, and **CSV** reports.

## Project Structure
```text
├── frontend/            # React 19 + Vite 8 web application (:5173)
├── service-management/  # Spring Boot 4.2.1 / Java 25 REST API (:8080) + Flyway v1-v7
├── ai-service/          # Python 3.13 + Flask + Scikit-learn microservice (:5001)
└── docs/
    ├── PROJECT_DOCUMENTATION.md  # Final-year B.Tech AIML report (Chapters 1–14)
    └── VIVA_PREPARATION.md       # 85 Viva questions & answers (Chapter 15)
```

## Quick Start (Windows PowerShell)
```powershell
# Terminal 1 — Python Flask AI/ML Microservice (http://127.0.0.1:5001)
.\ai-service\.venv\Scripts\python.exe .\ai-service\app.py

# Terminal 2 — Spring Boot Backend (http://localhost:8080)
.\service-management\mvnw.cmd -f .\service-management\pom.xml spring-boot:run

# Terminal 3 — React + Vite Frontend (http://localhost:5173)
npm --prefix .\frontend run dev
```

*(Configure local DB credentials, JWT secret, and optional bootstrap admin inside `service-management/src/main/resources/application-local.properties` — see `application-local.properties.example`.)*

## Run Automated Tests
```powershell
.\service-management\mvnw.cmd -f .\service-management\pom.xml test
.\ai-service\.venv\Scripts\python.exe -m pytest .\ai-service\test_service.py -v
npm --prefix .\frontend run lint
npm --prefix .\frontend run build
```

## Documentation
- **Complete Project Report (Chapters 1–14):** [docs/PROJECT_DOCUMENTATION.md](docs/PROJECT_DOCUMENTATION.md)
- **Viva Preparation Guide (85 Q&A):** [docs/VIVA_PREPARATION.md](docs/VIVA_PREPARATION.md)
- **AI Microservice Guide:** [ai-service/README.md](ai-service/README.md)
