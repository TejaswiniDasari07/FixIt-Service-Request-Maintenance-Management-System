# AI-Powered Service Request Classification and Intelligent Maintenance Management System

**Final-Year B.Tech Project Report (Artificial Intelligence & Machine Learning)**  
**System Name:** FixIt — AI-Powered Service Request Classification & Intelligent Maintenance Management System  
**Repository Baseline Commit (Final Verified State):** `7789843`  
**Date:** December 2026  

---

## Table of Contents

1. [Abstract](#1-abstract)
2. [Introduction](#2-introduction)
   - 2.1 Background
   - 2.2 Motivation
   - 2.3 Problem Definition
   - 2.4 Project Objectives
   - 2.5 Project Scope
3. [Existing System](#3-existing-system)
   - 3.1 Traditional Maintenance Request Management
   - 3.2 Manual Complaint Classification
   - 3.3 Manual Technician Assignment
   - 3.4 Limitations of Existing Approaches
4. [Proposed System](#4-proposed-system)
   - 4.1 Centralized Request Management
   - 4.2 AI Complaint Classification
   - 4.3 Priority Prediction and Safety Escalation
   - 4.4 Intelligent Technician Recommendation
   - 4.5 Role-Based Dashboards and Security
   - 4.6 Analytics and Report Generation
5. [System Requirements](#5-system-requirements)
   - 5.1 Hardware Requirements
   - 5.2 Software Requirements
   - 5.3 Functional Requirements
   - 5.4 Non-Functional Requirements
6. [System Architecture](#6-system-architecture)
   - 6.1 Overall Three-Tier Microservice Architecture
   - 6.2 Frontend Architecture
   - 6.3 Backend Architecture
   - 6.4 Python AI/ML Microservice Architecture
   - 6.5 Database Architecture and Evolution
   - 6.6 End-to-End API Communication Flow
7. [UML and Design Diagrams](#7-uml-and-design-diagrams)
   - 7.1 Use Case Diagram
   - 7.2 Class Diagram
   - 7.3 Sequence Diagram
   - 7.4 Activity Diagram
   - 7.5 Data Flow Diagrams (Level 0 and Level 1)
   - 7.6 Entity-Relationship (ER) Diagram
8. [Database Design](#8-database-design)
   - 8.1 Flyway Migration History
   - 8.2 Table Schemas and Constraints
   - 8.3 Relationships and Data Integrity
9. [Machine Learning Methodology](#9-machine-learning-methodology)
   - 9.1 Dataset Source, Provenance, and Preparation
   - 9.2 Text Preprocessing
   - 9.3 Feature Extraction (TF-IDF and ColumnTransformer)
   - 9.4 Category Classification Models and Training Methodology
   - 9.5 Category Classification Evaluation Results
   - 9.6 Priority Prediction Models and Training Methodology
   - 9.7 Priority Prediction Evaluation Results
   - 9.8 Independent Rule-Based Safety Escalation
   - 9.9 Fallback Strategy and Explainability
10. [Implementation](#10-implementation)
    - 10.1 Authentication and Authorization Module
    - 10.2 User Management Module
    - 10.3 Service Request Management Module
    - 10.4 Technician Management Module
    - 10.5 AI Classification and Priority Integration Module
    - 10.6 Technician Recommendation and Assignment Module
    - 10.7 Role-Based Dashboards Module
    - 10.8 Analytics and Reporting Module
11. [Testing and Results](#11-testing-and-results)
    - 11.1 Automated Test Suite Summary
    - 11.2 Functional and API Testing
    - 11.3 End-to-End Integration Workflow Testing
    - 11.4 Security Testing
    - 11.5 Performance Measurements
    - 11.6 Bugs Identified and Resolved
    - 11.7 Honest Disclosure of Testing Limitations
12. [Screenshot Checklist](#12-screenshot-checklist)
13. [Conclusion and Future Scope](#13-conclusion-and-future-scope)
    - 13.1 Key Achievements
    - 13.2 Known Limitations
    - 13.3 Future Enhancements (Not Yet Implemented)
14. [References](#14-references)

---

## 1. Abstract

Educational institutions, corporate offices, and residential campuses routinely process maintenance complaints covering electrical failures, plumbing leaks, HVAC malfunctions, civil repairs, housekeeping issues, and IT support incidents. In traditional workflows, these complaints are submitted via informal channels, manually read and categorized by administrative staff, assigned subjectively to technicians without structured workload visibility, and tracked with limited analytics or auditability. This leads to delayed triage, misrouted tickets, uneven technician workload, missed safety escalations, and poor reporting.

This project upgrades an existing full-stack **Service Request & Maintenance Management System** into an **AI-Powered Service Request Classification and Intelligent Maintenance Management System (`FixIt`)** using a decoupled three-tier architecture: **React 19 + Vite 8** on the frontend, **Java 25 + Spring Boot 4.2.1** on the backend with **MySQL 8.0** managed via **Flyway**, and an independent local **Python 3.13 + Flask + Scikit-learn** machine-learning microservice. No paid APIs, external Large Language Models (LLMs), or cloud AI services are used.

For automated complaint triage, a zero-leakage **TF-IDF + Calibrated Linear SVM** pipeline (selected via 5-fold stratified cross-validation over Multinomial Naive Bayes and Logistic Regression) classifies complaints into seven categories (`Electrical`, `Plumbing`, `HVAC`, `Civil`, `Cleaning`, `IT Support`, `Other`), achieving **`80.61%` held-out test accuracy** and **`0.8038` macro F1-score** on a curated 490-sample synthetic dataset. For urgency estimation, a **`ColumnTransformer` + Gradient Boosting** pipeline (selected on validation performance prioritizing `CRITICAL` recall over Logistic Regression, Decision Tree, and Random Forest) combines complaint text with structured context (`category`, `location_type`, `people_affected`, `safety_concern`, `essential_service_interrupted`, `recurring_issue`), achieving **`89.84%` held-out test accuracy**, **`0.9051` macro F1-score**, and **`18/18` (`100%`) `CRITICAL` recall** on a curated 640-sample synthetic dataset. An independent rule-based **safety escalation engine** runs alongside ML and always takes precedence for fire, smoke, gas, electrical spark, exposed wire, water-near-electrical, and structural/entrapment hazards.

For dispatch, a transparent **rule-based weighted scoring algorithm** (specialization 50%, availability 25%, workload balance 25%) recommends suitable available technicians using live MySQL counts and enforces duplicate-assignment prevention and override-reason auditing. The platform is secured with **Spring Security** and native **Nimbus HS256 JWT** stored in **HttpOnly `SameSite=Lax` cookies** enforcing role-based access control (`ADMIN`, `USER`, `TECHNICIAN`). Finally, an interactive **Recharts** analytics dashboard and **PDF (OpenPDF), Excel (Apache POI), and formula-safe CSV** report exporters operate directly on live MySQL records. All 52 executed verification checks across JUnit 5, Pytest, ESLint/Vite build, MySQL/Flyway audit, and live end-to-end integration tests passed.

---

## 2. Introduction

### 2.1 Background
Facility and campus maintenance operations involve continuous coordination among end users (students, staff, residents), administrative coordinators, and skilled field technicians. As organizations scale, the volume and diversity of service requests grow quickly, spanning urgent life-safety risks (such as sparking electrical panels or gas leaks) as well as routine cosmetic work (such as faded paint or signage updates).

### 2.2 Motivation
Prior to this upgrade, the baseline system supported only basic manual CRUD operations for service requests and technicians without authentication, automated triage, structured safety checks, intelligent dispatch, analytics, or formal report exports. Integrating local, explainable machine learning directly into an existing production-style Spring Boot + React + MySQL stack demonstrates how AI can augment operational workflows safely, cost-effectively, and transparently without relying on proprietary third-party APIs.

### 2.3 Problem Definition
Organizations relying on manual maintenance request handling face four core challenges:
1. **Slow and inconsistent classification:** Free-text complaints contain spelling variations, informal phrasing, and domain abbreviations (`a/c`, `wi-fi`, `mcb`, `geaser`), causing manual triage delays and misrouting.
2. **Unstructured priority assessment:** Without standardized urgency modeling and explicit safety rules, critical hazards can be buried behind routine requests.
3. **Inefficient technician assignment:** Assigning work without live specialization matching, availability checks, and workload awareness creates bottlenecks and overloaded staff.
4. **Lack of security, auditability, and analytics:** Unauthenticated access, missing ownership checks, and absence of exportable reports prevent accountable facility governance.

### 2.4 Project Objectives
- Preserve and stabilize the existing Spring Boot + React + MySQL application and all existing database records using Flyway migrations.
- Implement secure stateless authentication and Role-Based Access Control (`ADMIN`, `USER`, `TECHNICIAN`) using Spring Security and native Nimbus JWT.
- Build an independent local Python ML microservice (Flask + Scikit-learn) for seven-class complaint category classification with calibrated probabilities and transparent rule-based fallback.
- Implement multi-modal priority prediction (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) combining TF-IDF text features and structured context features, protected by an independent safety escalation engine.
- Integrate Spring Boot and React cleanly with the Flask AI service, supporting graceful degradation (`"AI analysis unavailable"`), human-in-the-loop admin acceptance/override, and audit logging.
- Implement transparent, rule-based technician recommendation and guarded assignment management.
- Deliver a live MySQL-backed analytics dashboard (Recharts) with date-range filters and downloadable PDF, Excel (`.xlsx`), and CSV reports.
- Verify the complete system using automated unit tests, integration tests, security checks, and real performance measurements.

### 2.5 Project Scope
**Implemented Scope (Phases 1–9):**
- Stabilized Spring Boot 4.2.1 / Java 25 REST API with DTO validation, global exception handling, centralized CORS, and Flyway `v1`–`v5` migrations.
- Authentication (`register`, `login`, `logout`, `me`) using HttpOnly JWT cookies and RBAC (`ADMIN`, `USER`, `TECHNICIAN`).
- Admin user management and technician management (with automatic email-based linking of `TECHNICIAN` user accounts).
- Standalone Python 3.13 Flask AI service (`ai-service/`) with two locally trained Joblib pipelines, transparent fallback rules, safety escalation rules, and evaluation endpoints.
- Full-stack integration allowing AI preview analysis, submission-time auto-analysis, admin accept/override review, and non-blocking operation when Flask is unavailable.
- Transparent rule-based technician recommendation (`POST /api/technicians/recommend`) and guarded assignment with optional override reason auditing.
- Live analytics dashboard (8 KPI cards, 6 Recharts visualizations, technician workload table, AI analytics section, date presets/custom range) and PDF/Excel/CSV report exports.

**Out of Scope (Documented under Future Scope):**
- Real-world customer ticket datasets (current ML models are trained on curated synthetic seed data, explicitly tagged `data_origin='synthetic_curated'`).
- Cloud deployment, Docker orchestration, email/SMS push notifications, image uploads, and automated browser E2E suites (e.g., Playwright/Cypress).

---

## 3. Existing System

### 3.1 Traditional Maintenance Request Management
In the initial baseline version of this project (and in typical manual helpdesks), service requests were submitted directly through an unauthenticated form containing only `title`, `description`, `location`, `priority`, and an optional manual technician dropdown. Requests were listed in a flat table with basic client-side search and filtering.

### 3.2 Manual Complaint Classification
The baseline system stored **no `category` field** at all. Administrators had to manually read every incoming title and description to determine whether the complaint belonged to Electrical, Plumbing, HVAC, Civil, Cleaning, IT Support, or general administrative handling.

### 3.3 Manual Technician Assignment
Administrators manually selected a technician from an unfiltered dropdown without specialization compatibility checks, workload scoring, duplicate-assignment protection, or override audit reasons.

### 3.4 Limitations of Existing Approaches
Analysis of the initial codebase (Phase 1 audit) identified concrete technical and operational gaps:
- **Security:** `SecurityConfig` allowed `anyRequest().permitAll()` with no authentication or user roles; MySQL credentials were hardcoded in `application.properties`.
- **Exception Handling & Validation:** Missing entities returned HTTP `500` instead of `404`; deleting an assigned technician swallowed `IllegalStateException` and returned an empty `404` instead of `409 Conflict`; Bean Validation (`@Valid`) and DTOs were unused.
- **Database Efficiency & Atomicity:** Availability recalculation was duplicated across `ServiceRequestService` and `TechnicianService` using full-table `findAll().stream()` scans; request creation and technician assignment required two non-atomic frontend HTTP calls, risking duplicate requests on partial failure.
- **Schema Management:** Hibernate `ddl-auto=update` mutated tables implicitly instead of using versioned migrations.
- **Absence of Intelligence & Reporting:** No AI classification, no priority prediction, no safety escalation, no resolution timestamp (`resolved_at`), no analytics dashboard, and no exportable reports.

---

## 4. Proposed System

The upgraded **FixIt** platform resolves every limitation of the baseline system while preserving backward compatibility with existing database records and core CRUD workflows.

### 4.1 Centralized Request Management
All requests are managed through validated REST endpoints (`ServiceRequestInputDto`) backed by atomic `@Transactional` service operations, indexed JPA queries (`existsByTechnicianIdAndStatusNotIn`, `countByTechnicianIdAndStatusIgnoreCase`), and Flyway-managed MySQL tables.

### 4.2 AI Complaint Classification
A decoupled Flask microservice processes free-text complaint descriptions via text normalization and TF-IDF n-grams into seven maintenance categories using a locally trained **Calibrated Linear SVM**. Predictions include calibrated probability confidence and fall back transparently to keyword rules when confidence is below `0.40`, when input is empty, or when the model artifact is unavailable.

### 4.3 Priority Prediction and Safety Escalation
A second locally trained pipeline (**Gradient Boosting** with `ColumnTransformer`) evaluates both text and structured context (`category`, `location_type`, `people_affected`, `safety_concern`, `essential_service_interrupted`, `recurring_issue`) to suggest `LOW`, `MEDIUM`, `HIGH`, or `CRITICAL`. An independent **safety escalation engine** always runs first and forces `CRITICAL` priority with actionable emergency guidance for fire, smoke, gas, electrical spark, exposed live wire, water-near-electrical, and structural/entrapment hazards.

### 4.4 Intelligent Technician Recommendation
Administrators receive ranked, **rule-based** candidate recommendations (explicitly labeled as non-ML weighted scoring: 50% specialization match, 25% availability, 25% workload balance) derived strictly from live MySQL counts. Unavailable technicians are excluded from normal recommendations and require an explicit admin override reason to assign.

### 4.5 Role-Based Dashboards and Security
- **`ADMIN`:** Complete request overview, AI accept/override review, technician recommendations & assignment, technician CRUD, user account management (create/enable/disable/role change), analytics dashboard, and PDF/Excel/CSV exports.
- **`USER`:** Self-registration, AI complaint analysis preview, request submission, viewing only own requests, editing or cancelling eligible `PENDING` requests, and deleting `PENDING`/`CANCELLED` requests.
- **`TECHNICIAN`:** Scoped queue displaying only assigned requests, priority badges, maintenance notes editing, starting work (`IN_PROGRESS`), and marking requests completed (`COMPLETED`, recording `resolved_at`).

### 4.6 Analytics and Report Generation
Administrators monitor 8 live KPIs, 6 interactive Recharts charts, technician workload/resolution tables (with fairness disclaimers), and AI classification log analytics with date-range filtering (`All Time`, `Today`, `Last 7 Days`, `Last 30 Days`, `Last 3 Months`, and custom dates). Reports export cleanly to **PDF**, **Excel (`.xlsx`)**, and **CSV**.

---

## 5. System Requirements

### 5.1 Hardware Requirements
| Component | Minimum | Recommended |
| :--- | :--- | :--- |
| Processor | Dual-core 2.0 GHz | Quad-core 2.5 GHz+ (Intel i5 / Ryzen 5 or higher) |
| RAM | 8 GB | 16 GB (for running IDE + MySQL + Spring Boot + Flask + Vite simultaneously) |
| Storage | 5 GB free disk space | 10 GB+ SSD |
| Network | Localhost loopback (no internet required at runtime) | Localhost / LAN for multi-device demo |

### 5.2 Software Requirements
| Layer | Technology / Exact Version Verified in Project |
| :--- | :--- |
| Operating System | Windows 10/11 (compatible with Linux/macOS) |
| Frontend Runtime | Node.js + npm, React `^19.3.1`, Vite `^8.4.3` |
| Frontend Libraries | `react-router-dom`, `recharts`, ESLint `^10.17.0` |
| Backend Runtime | Java `25` (`25.0.5.1`), Spring Boot `4.2.1`, Maven Wrapper (`mvnw`) |
| Backend Libraries | Spring WebMVC, Spring Data JPA (Hibernate `7.4.18.Final`), Spring Security `7.2.1`, `spring-boot-starter-oauth2-resource-server` (Nimbus JOSE JWT `10.9.1`), Spring Validation, `spring-boot-starter-flyway` / `flyway-mysql` (`12.11.0`), `mysql-connector-j`, OpenPDF `2.0.3`, Apache POI `poi-ooxml` `5.3.0` |
| Database | MySQL Server `8.0.46` |
| AI/ML Microservice | Python `3.13.2`, Flask `3.1.3`, Scikit-learn `1.10.0`, Pandas `2.3.3`, NumPy `2.5.5`, Joblib `1.6.0`, Pytest `8.4.2` |
| Version Control | Git (local repository) |

### 5.3 Functional Requirements
- **FR1:** Users shall register (`USER` role), log in, log out, and retrieve their current profile via `/api/auth/*`.
- **FR2:** Disabled users shall be blocked from logging in and immediately rejected on existing tokens.
- **FR3:** `ADMIN` users shall manage user accounts, technician profiles, and service requests globally.
- **FR4:** `USER` accounts shall submit requests, view only their own requests, and edit/cancel only `PENDING` requests.
- **FR5:** `TECHNICIAN` accounts shall view only assigned requests, update status, add maintenance notes, and complete jobs.
- **FR6:** The AI service shall classify complaint text into seven categories with calibrated confidence and transparent rule-based fallback.
- **FR7:** The AI service shall predict four priority levels (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) with independent safety escalation rules and human-readable explanations.
- **FR8:** Spring Boot shall integrate with Flask via HTTP timeouts and allow request submission even when Flask is unreachable.
- **FR9:** Administrators shall accept or override AI suggestions while preserving original predictions and review audit metadata.
- **FR10:** Administrators shall request ranked technician recommendations and assign technicians with duplicate-assignment and unavailable-override guards.
- **FR11:** Administrators shall view live date-filtered analytics charts and export PDF, Excel (`.xlsx`), and CSV reports matching the database.

### 5.4 Non-Functional Requirements
- **Security:** BCrypt password hashing; HttpOnly `SameSite=Lax` JWT cookies; strict server-side RBAC and resource ownership checks; parameterized JPA queries; CSV formula-injection neutralization; secrets excluded from Git via `application-local.properties`.
- **Reliability & Fault Tolerance:** Graceful degradation when the Python AI service is offline; Flyway versioned migrations preserving existing records; `@Transactional` consistency across assignment and availability updates.
- **Maintainability:** Decoupled 3-tier architecture; DTO validation; centralized `@RestControllerAdvice` error handling; single source of truth for technician availability.
- **Usability & Accessibility:** Responsive layout across desktop and mobile viewports; accessible `PriorityBadge` combining icons, text labels, and colors (not color-only); clear loading, empty, and error states.
- **Performance:** Sub-second API responses for core CRUD, classification, recommendation, and analytics queries on local hardware (measured in Section 11.5).

---

## 6. System Architecture

### 6.1 Overall Three-Tier Microservice Architecture
```mermaid
flowchart LR
    User["Users / Admins / Technicians<br/>(Web Browser)"]
    FE["Frontend Tier<br/>React 19 + Vite 8<br/>(http://localhost:5173)"]
    BE["Application Tier<br/>Spring Boot 4.2.1 / Java 25<br/>Security + Nimbus JWT + REST API<br/>(http://localhost:8080)"]
    DB[("Data Tier<br/>MySQL 8.0.46<br/>Flyway v1-v5<br/>(localhost:3306)")]
    AI["AI/ML Microservice<br/>Python 3.13 + Flask 3.1.3<br/>Scikit-learn Pipelines + Safety Rules<br/>(http://127.0.0.1:5001)"]

    User --> FE
    FE -->|"HTTP/JSON + HttpOnly JWT Cookie"| BE
    BE -->|"JDBC / JPA / Flyway"| DB
    BE -->|"Spring RestClient (2s/5s timeout)"| AI
```

### 6.2 Frontend Architecture
Organized under `frontend/src/`:
- **`main.jsx`:** Wraps `App` inside `BrowserRouter` and `AuthProvider`.
- **`api/`:** Centralized `client.js` (reads `VITE_API_BASE_URL`, attaches `credentials: 'include'`, normalizes JSON/text errors, handles `401` session clearing) plus domain modules: `authApi.js`, `requestsApi.js`, `techniciansApi.js`, `usersApi.js`, `aiApi.js`, `analyticsApi.js`.
- **`context/AuthContext.jsx`:** Hydrates session via `GET /api/auth/me` and exposes `user`, `loading`, `login`, `register`, `logout`.
- **`components/`:** `ProtectedRoute.jsx` (route + role guards) and `PriorityBadge.jsx` (icon + label + color accessibility).
- **`pages/`:** `LoginPage.jsx`, `RegisterPage.jsx`, `UnauthorizedPage.jsx`, `UsersPage.jsx`, `AnalyticsPage.jsx` (Recharts visualizations + report downloads).
- **Root Views:** `App.jsx` (role-aware shell, sidebar, dashboard, AI analysis card, admin AI review, technician recommendations, technician notes/completion workflow) and `Technicians.jsx`.

### 6.3 Backend Architecture
Organized under `service-management/src/main/java/com/maintenance/servicemanagement/`:
- **`config/`:** `SecurityConfig.java` (Nimbus HS256 JWT encoder/decoder, CORS bean, RBAC filter chain), `AiClientConfig.java` (native `RestClient` with `JdkClientHttpRequestFactory` timeouts), `DataInitializer.java` (opt-in admin bootstrap).
- **`security/`:** `JwtService.java`, `CookieOrHeaderBearerTokenResolver.java`, `EnabledUserJwtValidator.java`, `SecurityJsonErrorWriter.java`.
- **`controller/`:** `AuthController`, `UserController`, `TechnicianController`, `ServiceRequestController`, `AiController`, `AnalyticsController`, `ReportController`.
- **`service/`:** `AuthService`, `UserService`, `TechnicianService`, `ServiceRequestService`, `AiIntegrationService`, `TechnicianRecommendationService`, `AnalyticsService`, `ReportExportService`.
- **`repository/`:** `UserRepository`, `TechnicianRepository`, `ServiceRequestRepository`, `AiClassificationLogRepository`.
- **`entity/`:** `Role`, `User`, `Technician`, `ServiceRequest`, `AiClassificationLog`.
- **`dto/` & `exception/`:** Validated input/output DTOs and `GlobalExceptionHandler` (`@RestControllerAdvice`).

### 6.4 Python AI/ML Microservice Architecture
Organized under `ai-service/`:
- **`app.py`:** Flask HTTP API exposing `GET /health`, `GET /metrics`, `GET /priority-metrics`, `POST /predict-category`, and `POST /predict-priority`.
- **`preprocessing.py`:** Shared domain-preserving text normalizer (preserves `ac`, `hvac`, `mcb`, `led`, `ups`, `lan`, `wifi`, `vpn`, `hdmi`, etc., and normalizes common typos).
- **`predict.py` & `fallback.py`:** Loads `models/complaint_classifier.joblib` once at startup; routes empty, missing-model, or low-confidence (`< 0.40`) inputs to transparent keyword rules.
- **`predict_priority.py` & `safety_rules.py`:** Evaluates independent emergency safety rules first, then runs `models/priority_classifier.joblib`, providing grounded explanations (active structured factors + non-stopword model features).
- **`build_dataset.py` / `build_priority_dataset.py` / `train_model.py` / `train_priority_model.py`:** Reproducible dataset creation, zero-leakage training, model comparison, calibration, and JSON/CSV/Markdown report generation.

### 6.5 Database Architecture and Evolution
Hibernate operates in strict **`ddl-auto=validate`** mode while **Flyway** manages all schema evolution (`src/main/resources/db/migration/V1`–`V5`). Existing MySQL tables and rows were baselined at version 1 (`baseline-on-migrate=true`, `baseline-version=1`), ensuring zero data loss across all five migrations.

### 6.6 End-to-End API Communication Flow
1. Browser submits credentials to `POST /api/auth/login` → Spring Boot validates BCrypt hash & `enabled=true` → returns `Set-Cookie: ACCESS_TOKEN=<HS256 JWT>; HttpOnly; SameSite=Lax`.
2. Browser sends authenticated requests with `credentials: 'include'`.
3. `CookieOrHeaderBearerTokenResolver` extracts JWT from the `Authorization: Bearer` header (for API clients/tests) or the `ACCESS_TOKEN` cookie (for browsers).
4. `NimbusJwtDecoder` verifies HS256 signature, issuer, expiration, and `EnabledUserJwtValidator` confirms the user account is still active in MySQL.
5. For AI operations, `AiIntegrationService` invokes Flask over localhost (`2s` connect / `5s` read timeout), validates response fields, persists `ai_classification_logs`, and degrades safely if Flask is down.

---

## 7. UML and Design Diagrams

### 7.1 Use Case Diagram
```mermaid
flowchart LR
    U(["USER"])
    T(["TECHNICIAN"])
    A(["ADMIN"])

    UC1["Register / Login / Logout"]
    UC2["Analyze Complaint with AI"]
    UC3["Create Service Request"]
    UC4["View / Edit / Cancel Own Requests"]
    UC5["View Assigned Requests"]
    UC6["Add Maintenance Notes & Complete Job"]
    UC7["Manage Users & Technicians"]
    UC8["Review / Override AI Suggestions"]
    UC9["Get Recommendations & Assign Tech"]
    UC10["View Analytics & Export PDF/Excel/CSV"]

    U --- UC1
    U --- UC2
    U --- UC3
    U --- UC4

    T --- UC1
    T --- UC5
    T --- UC6

    A --- UC1
    A --- UC2
    A --- UC3
    A --- UC7
    A --- UC8
    A --- UC9
    A --- UC10
```

### 7.2 Class Diagram
```mermaid
classDiagram
    class Role {
        <<enumeration>>
        ADMIN
        USER
        TECHNICIAN
    }
    class User {
        +Long id
        +String fullName
        +String email
        +String password
        +String phone
        +Role role
        +boolean enabled
        +LocalDateTime createdAt
    }
    class Technician {
        +Long id
        +String name
        +String email
        +String phone
        +String specialization
        +String availability
        +LocalDateTime createdAt
    }
    class ServiceRequest {
        +Long id
        +String title
        +String description
        +String location
        +String locationType
        +Integer peopleAffected
        +boolean safetyConcern
        +boolean essentialServiceInterrupted
        +boolean recurringIssue
        +String category
        +String predictedCategory
        +Double categoryConfidence
        +String priority
        +String suggestedPriority
        +Double priorityConfidence
        +String status
        +boolean aiSafetyEscalated
        +boolean aiRequiresAdminReview
        +boolean aiAvailable
        +boolean aiOverridden
        +String maintenanceNotes
        +String assignmentOverrideReason
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
        +LocalDateTime resolvedAt
    }
    class AiClassificationLog {
        +Long id
        +String predictedCategory
        +Double categoryConfidence
        +boolean categoryFallbackUsed
        +String suggestedPriority
        +Double priorityConfidence
        +boolean safetyEscalated
        +boolean aiAvailable
        +boolean requiresAdminReview
        +LocalDateTime createdAt
    }

    User "1" --> "1" Role : has
    User "0..1" -- "0..1" Technician : linked account
    User "0..1" --> "*" ServiceRequest : createdBy
    User "0..1" --> "*" ServiceRequest : aiReviewedBy
    Technician "0..1" --> "*" ServiceRequest : assigned to
    ServiceRequest "0..1" --> "*" AiClassificationLog : logged analyses
```

### 7.3 Sequence Diagram (Complaint Submission, AI Triage, Assignment & Completion)
```mermaid
sequenceDiagram
    actor User
    actor Admin
    actor Tech as Technician
    participant React as React UI
    participant Boot as Spring Boot API
    participant Flask as Flask AI Service
    participant DB as MySQL 8.0

    User->>React: Fill complaint & click "Analyze with AI"
    React->>Boot: POST /api/ai/analyze (HttpOnly JWT)
    Boot->>Flask: POST /predict-category
    Flask-->>Boot: predicted_category, confidence, source
    Boot->>Flask: POST /predict-priority
    Flask-->>Boot: suggested_priority, safety_escalated, guidance
    Boot->>DB: INSERT ai_classification_logs
    Boot-->>React: Validated AiAnalysisResponseDto
    User->>React: Submit request
    React->>Boot: POST /api/requests
    Boot->>Flask: Re-analyze (non-blocking if offline)
    Boot->>DB: INSERT service_requests + ai_classification_logs
    Boot-->>React: 201 Created

    Admin->>React: Open Request Details & click "Get Recommendations"
    React->>Boot: POST /api/technicians/recommend
    Boot->>DB: Query matching AVAILABLE technicians & live workload
    Boot-->>React: Ranked recommendations (score / 100)
    Admin->>React: Confirm assignment
    React->>Boot: PUT /api/requests/{id}/assign/{techId}
    Boot->>DB: Update request + set technician BUSY (Tx)
    Boot-->>React: 200 OK

    Tech->>React: Add notes & click "Mark Completed"
    React->>Boot: PUT /api/requests/{id} (status=COMPLETED)
    Boot->>DB: Set resolved_at & update technician AVAILABLE (Tx)
    Boot-->>React: 200 OK
```

### 7.4 Activity Diagram (AI Priority & Safety Escalation Workflow)
```mermaid
flowchart TD
    Start(["Receive Complaint + Context"]) --> Validate{"Valid JSON and<br/>structured types?"}
    Validate -- No --> Err400["Return HTTP 400"]
    Validate -- Yes --> Safety["Evaluate Independent Safety Rules"]
    Safety --> RunML{"Description non-empty<br/>and ML model loaded?"}
    RunML -- Yes --> ML["Run Gradient Boosting Pipeline"]
    RunML -- No --> SkipML["ml_result = None"]
    ML --> CheckEsc{"Safety rule<br/>triggered?"}
    SkipML --> CheckEsc
    CheckEsc -- Yes --> Force["Force CRITICAL/HIGH +<br/>Emergency Guidance + Admin Review"]
    CheckEsc -- No --> Empty{"Description<br/>empty?"}
    Empty -- Yes --> FbEmpty["Structured Fallback + Admin Review"]
    Empty -- No --> ModelAvail{"ML model<br/>available?"}
    ModelAvail -- No --> FbNoModel["Structured Fallback + Admin Review"]
    ModelAvail -- Yes --> CheckCos{"Minor cosmetic &<br/>no risk flags?"}
    CheckCos -- Yes --> LowerLow["Set LOW + Admin Review"]
    CheckCos -- No --> CheckConf{"Confidence < 0.40<br/>or CRITICAL?"}
    CheckConf -- Yes --> FlagRev["Set requires_admin_review = true"]
    CheckConf -- No --> ReturnOK["Return ML Suggestion + Explanation"]
    Force --> End(["JSON Response"])
    FbEmpty --> End
    FbNoModel --> End
    LowerLow --> End
    FlagRev --> End
    ReturnOK --> End
```

### 7.5 Data Flow Diagrams (Level 0 and Level 1)

**DFD Level 0 (Context Diagram)**
```mermaid
flowchart LR
    U["USER"] -->|"Complaint, Credentials"| SYS(("FixIt AI Maintenance<br/>Management System"))
    SYS -->|"AI Suggestions, Status"| U
    A["ADMIN"] -->|"Reviews, Assignments, Filters"| SYS
    SYS -->|"KPIs, Recommendations,<br/>PDF / Excel / CSV Reports"| A
    T["TECHNICIAN"] -->|"Status Updates, Notes"| SYS
    SYS -->|"Assigned Queue"| T
    SYS <-->|"Text & Features / Predictions"| ML["Python Flask<br/>ML Microservice"]
```

**DFD Level 1**
```mermaid
flowchart TD
    U(["User / Admin / Tech"]) --> P1["1.0 Auth & RBAC"]
    P1 <--> D1[("users")]
    P1 --> P2["2.0 Request Management"]
    P2 <--> D2[("service_requests")]
    P2 --> P3["3.0 AI Classification & Priority"]
    P3 <--> ML["Flask ML Models"]
    P3 --> D3[("ai_classification_logs")]
    P2 --> P4["4.0 Recommendation & Assignment"]
    P4 <--> D4[("technicians")]
    P4 <--> D2
    D2 --> P5["5.0 Analytics & Reports"]
    D3 --> P5
    D4 --> P5
    P5 --> Out(["Dashboards, PDF, Excel, CSV"])
```

### 7.6 Entity-Relationship (ER) Diagram
```mermaid
erDiagram
    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password
        varchar phone
        varchar role
        bit enabled
        datetime created_at
    }
    TECHNICIANS {
        bigint id PK
        varchar name
        varchar email UK
        varchar phone
        varchar specialization
        varchar availability
        datetime created_at
        bigint user_id FK,UK
    }
    SERVICE_REQUESTS {
        bigint id PK
        varchar title
        varchar description
        varchar location
        varchar location_type
        int people_affected
        bit safety_concern
        bit essential_service_interrupted
        bit recurring_issue
        varchar category
        varchar predicted_category
        double category_confidence
        varchar category_model_name
        varchar category_source
        varchar priority
        varchar suggested_priority
        double priority_confidence
        varchar priority_model_name
        varchar priority_source
        varchar status
        varchar ai_reason
        varchar ai_emergency_guidance
        bit ai_safety_escalated
        bit ai_requires_admin_review
        bit ai_available
        varchar ai_error_message
        bit ai_overridden
        bigint ai_reviewed_by_user_id FK
        datetime ai_reviewed_at
        varchar maintenance_notes
        varchar assignment_override_reason
        bigint created_by_user_id FK
        bigint technician_id FK
        datetime created_at
        datetime updated_at
        datetime resolved_at
    }
    AI_CLASSIFICATION_LOGS {
        bigint id PK
        bigint request_id FK
        varchar predicted_category
        double category_confidence
        bit category_fallback_used
        varchar suggested_priority
        double priority_confidence
        bit safety_escalated
        bit ai_available
        bit requires_admin_review
        datetime created_at
    }

    USERS ||--o| TECHNICIANS : "authenticates"
    USERS ||--o{ SERVICE_REQUESTS : "creates"
    USERS ||--o{ SERVICE_REQUESTS : "reviews AI"
    TECHNICIANS ||--o{ SERVICE_REQUESTS : "assigned to"
    SERVICE_REQUESTS ||--o{ AI_CLASSIFICATION_LOGS : "has logs"
```

---

## 8. Database Design

### 8.1 Flyway Migration History (Verified on MySQL `8.0.46`)
| Rank | Version | Script / Description | Type | Status |
| :---: | :---: | :--- | :---: | :---: |
| 1 | `1` | `V1__baseline_existing_schema.sql` (`<< Flyway Baseline >>`) | BASELINE | `success=1` |
| 2 | `2` | `V2__add_users_auth_and_notes.sql` | SQL | `success=1` |
| 3 | `3` | `V3__add_ai_fields_and_review.sql` | SQL | `success=1` |
| 4 | `4` | `V4__add_assignment_override_reason.sql` | SQL | `success=1` |
| 5 | `5` | `V5__add_resolved_at_and_ai_logs.sql` | SQL | `success=1` |

### 8.2 Table Schemas and Constraints

**Table `users`**
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, `AUTO_INCREMENT` | Surrogate key |
| `full_name` | `VARCHAR(255)` | `NOT NULL` | Display name |
| `email` | `VARCHAR(255)` | `NOT NULL`, `UNIQUE` (`UK_users_email`) | Lowercased login identifier |
| `password` | `VARCHAR(255)` | `NOT NULL` | BCrypt hash (`$2a$...`), `@JsonIgnore` |
| `phone` | `VARCHAR(30)` | Nullable | Contact number |
| `role` | `VARCHAR(32)` | `NOT NULL` | `ADMIN`, `USER`, or `TECHNICIAN` |
| `enabled` | `BIT(1)` | `NOT NULL DEFAULT 1` | Immediate token revocation when `0` |
| `created_at` | `DATETIME(6)` | `NOT NULL` | Registration timestamp |

**Table `technicians`**
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, `AUTO_INCREMENT` | Preserved legacy IDs (e.g., `id=2`) |
| `name` | `VARCHAR(255)` | Nullable (validated via DTO) | Full name |
| `email` | `VARCHAR(255)` | `UNIQUE` (`UK9miamdt1dkijdehwsr5kc4mgp`) | Auto-links matching `TECHNICIAN` user |
| `phone` | `VARCHAR(255)` | Nullable (validated via DTO) | Phone number |
| `specialization` | `VARCHAR(255)` | Nullable (validated via DTO) | Electrical, Plumbing, Air Conditioning, Carpentry, General Maintenance, etc. |
| `availability` | `VARCHAR(255)` | Default `AVAILABLE` | Auto-computed from active assignments |
| `created_at` | `DATETIME(6)` | Nullable | Creation timestamp |
| `user_id` | `BIGINT` | Nullable, `UNIQUE`, FK → `users(id)` (`ON DELETE SET NULL`) | Optional linked login account |

**Table `service_requests`**
- **Core fields:** `id` (PK), `title` (`NOT NULL`), `description` (`VARCHAR(1000) NOT NULL`), `location`, `priority`, `status`, `created_at`, `updated_at`, `resolved_at`, `maintenance_notes` (`VARCHAR(2000)`), `assignment_override_reason` (`VARCHAR(500)`).
- **Structured AI context:** `location_type`, `people_affected`, `safety_concern`, `essential_service_interrupted`, `recurring_issue`.
- **Immutable AI audit & confirmed fields:** `category`, `predicted_category`, `category_confidence`, `category_model_name`, `category_source`, `suggested_priority`, `priority_confidence`, `priority_model_name`, `priority_source`, `ai_reason` (`VARCHAR(2000)`), `ai_emergency_guidance` (`VARCHAR(1000)`), `ai_safety_escalated`, `ai_requires_admin_review`, `ai_available`, `ai_error_message` (`VARCHAR(500)`), `ai_overridden`, `ai_reviewed_at`.
- **Foreign keys:** `technician_id` → `technicians(id)`, `created_by_user_id` → `users(id)` (`ON DELETE SET NULL`), `ai_reviewed_by_user_id` → `users(id)` (`ON DELETE SET NULL`).

**Table `ai_classification_logs`**
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, `AUTO_INCREMENT` | Log entry ID |
| `request_id` | `BIGINT` | Nullable, FK → `service_requests(id)` (`ON DELETE SET NULL`) | `NULL` for preview `/api/ai/analyze` calls |
| `predicted_category` | `VARCHAR(100)` | Nullable | Model/fallback output |
| `category_confidence` | `DOUBLE` | Nullable | Calibrated probability |
| `category_fallback_used` | `BIT(1)` | `NOT NULL DEFAULT 0` | True if fallback fired |
| `suggested_priority` | `VARCHAR(32)` | Nullable | `LOW`/`MEDIUM`/`HIGH`/`CRITICAL` |
| `priority_confidence` | `DOUBLE` | Nullable | Model probability (`NULL` on safety override) |
| `safety_escalated` | `BIT(1)` | `NOT NULL DEFAULT 0` | True when safety rule fired |
| `ai_available` | `BIT(1)` | `NOT NULL DEFAULT 0` | False when Flask was down |
| `requires_admin_review` | `BIT(1)` | `NOT NULL DEFAULT 0` | Escalation/low-conf flag |
| `created_at` | `DATETIME(6)` | `NOT NULL` | Timestamp for date-range analytics |

### 8.3 Relationships and Data Integrity
- **Preservation of Legacy Data:** Initial records (`service_requests` IDs `3, 4, 5` and `technicians` ID `2` — `Rahul Kumar`) remain completely intact.
- **Deletion Guards:** Technicians with assigned service requests cannot be deleted (`409 Conflict` via `existsByTechnicianId`).
- **On-Delete Semantics:** Deleting a `User` or `ServiceRequest` sets referencing audit FKs to `NULL` rather than cascading deletes across historical records.

---

## 9. Machine Learning Methodology

### 9.1 Dataset Source, Provenance, and Preparation
> **Data Transparency Declaration:** Both datasets used in this project are **manually curated synthetic datasets** tagged `data_origin='synthetic_curated'`. They were created solely for academic development and local evaluation, and are **not** real customer or production ticket logs.

1. **Category Dataset (`ai-service/dataset/maintenance_complaints.csv`):**
   - Generated reproducibly by `build_dataset.py` with duplicate and contradictory-label checks.
   - **490 unique balanced rows** (`70` each for `Civil`, `Cleaning`, `Electrical`, `HVAC`, `IT Support`, `Other`, `Plumbing`; `0` duplicates removed).
   - Includes realistic typos and shorthand (`wi-fi`, `a/c`, `geaser`, `leakge`, `flickring`, `cloged`, `swithc`, `thermostate`, `projecor`).
2. **Priority Dataset (`ai-service/dataset/maintenance_priority.csv`):**
   - Generated reproducibly by `build_priority_dataset.py` with neutral prefixes/suffixes to prevent shortcut leakage.
   - **640 unique imbalanced rows** mirroring realistic urgency frequency: `LOW` `160` (`25.0%`), `MEDIUM` `210` (`32.8%`), `HIGH` `180` (`28.1%`), `CRITICAL` `90` (`14.1%`).
   - Covers all 7 categories and 10 location types (`Classroom`, `Laboratory`, `Office`, `Washroom`, `Corridor`, `Hostel`, `Cafeteria`, `Server Room`, `Outdoor / Parking`, `Utility Room`).

### 9.2 Text Preprocessing (`preprocessing.py`)
- Lowercase conversion, stripping, punctuation normalization, and collapsing redundant whitespace.
- Targeted regex normalization mapping common typos and variants (`wi-fi` → `wifi`, `a/c` → `ac`, `geaser` → `geyser`, `leakge` → `leaking`, etc.).
- **Technical terms preserved** (no destructive stopword/stemming stripping that removes short domain tokens like `ac`, `pc`, `ip`, `os`, `ups`, `lan`, `mcb`, `led`, `vpn`, `dns`, `usb`).

### 9.3 Feature Extraction (TF-IDF and ColumnTransformer)
- **Category pipeline:** `TfidfVectorizer(preprocessor=normalize_text, ngram_range=(1, 2), sublinear_tf=True, min_df=1, max_features=10000)`.
- **Priority pipeline:** `sklearn.compose.ColumnTransformer` combining:
  - Text: `TfidfVectorizer(preprocessor=normalize_text, ngram_range=(1, 2), sublinear_tf=True, max_features=5000)` on `description`.
  - Categorical: `OneHotEncoder(handle_unknown="ignore")` on `["category", "location_type"]`.
  - Numeric/binary: `SimpleImputer(strategy="median")` + `StandardScaler()` on `["people_affected", "safety_concern", "essential_service_interrupted", "recurring_issue"]`.
- **Zero data leakage:** Train/test splits (and train/val/test splits for priority) execute **before** fitting any vectorizer, encoder, imputer, scaler, or classifier.

### 9.4 Category Classification Models and Training Methodology
- **Split:** Stratified `80% / 20%` (`392` train / `98` held-out test, `random_state=42`).
- **Validation:** 5-fold `StratifiedKFold` on the training split only.
- **Candidates compared:**
  1. `MultinomialNB(alpha=0.5)`
  2. `LogisticRegression(C=3.0, max_iter=2000)`
  3. `CalibratedClassifierCV(LinearSVC(C=1.0), method="sigmoid", cv=5)` — wraps Linear SVM so confidence scores are calibrated probabilities rather than raw decision margins.
- **Selection criterion:** Highest 5-fold CV macro F1-score (tie-break: CV accuracy).

### 9.5 Category Classification Evaluation Results (Actual Saved Metrics)
| Model | 5-Fold CV Accuracy | 5-Fold CV Macro F1 | Test Accuracy | Test Macro Precision | Test Macro Recall | Test Macro F1 |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| Multinomial Naive Bayes | `0.6607 ± 0.0456` | `0.6586 ± 0.0471` | `0.7347` | `0.7578` | `0.7347` | `0.7271` |
| Logistic Regression | `0.6939 ± 0.0384` | `0.6949 ± 0.0368` | `0.7959` | `0.7906` | `0.7959` | `0.7898` |
| **Calibrated Linear SVM** *(selected)* | **`0.6964 ± 0.0315`** | **`0.6978 ± 0.0300`** | **`0.8061`** | **`0.8084`** | **`0.8061`** | **`0.8038`** |

**Per-Class Held-Out Test Metrics — `Calibrated Linear SVM` (98 samples)**
| Category | Precision | Recall | F1-Score | Support |
| :--- | :---: | :---: | :---: | :---: |
| `Civil` | `0.7500` | `0.8571` | `0.8000` | 14 |
| `Cleaning` | `0.7273` | `0.5714` | `0.6400` | 14 |
| `Electrical` | `0.6250` | `0.7143` | `0.6667` | 14 |
| `HVAC` | `0.9333` | `1.0000` | `0.9655` | 14 |
| `IT Support` | `0.8333` | `0.7143` | `0.7692` | 14 |
| `Other` | `0.9231` | `0.8571` | `0.8889` | 14 |
| `Plumbing` | `0.8667` | `0.9286` | `0.8966` | 14 |

**Confusion Matrix — `Calibrated Linear SVM` (Test Set)**
| True \ Pred | Civil | Cleaning | Electrical | HVAC | IT Support | Other | Plumbing |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Civil** | 12 | 2 | 0 | 0 | 0 | 0 | 0 |
| **Cleaning** | 3 | 8 | 2 | 0 | 0 | 0 | 1 |
| **Electrical** | 0 | 0 | 10 | 1 | 2 | 0 | 1 |
| **HVAC** | 0 | 0 | 0 | 14 | 0 | 0 | 0 |
| **IT Support** | 0 | 0 | 3 | 0 | 10 | 1 | 0 |
| **Other** | 1 | 0 | 1 | 0 | 0 | 12 | 0 |
| **Plumbing** | 0 | 1 | 0 | 0 | 0 | 0 | 13 |

### 9.6 Priority Prediction Models and Training Methodology
- **Split:** Stratified **`60% / 20% / 20%`** (`384` train / `128` validation / `128` held-out test, `random_state=42`).
- **Imbalance handling:** `class_weight="balanced"` (or `"balanced_subsample"` for Random Forest) and balanced `sample_weight` computed from `y_train` for Gradient Boosting.
- **Selection criterion:** Highest **validation `CRITICAL` recall**, then validation macro F1, then validation accuracy (test set untouched during selection).

### 9.7 Priority Prediction Evaluation Results (Actual Saved Metrics)
| Model | Val Acc | Val Macro F1 | Val CRITICAL Recall (Missed) | Test Acc | Test Macro F1 | Test CRITICAL Recall (Missed) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| Logistic Regression | `0.9062` | `0.9047` | `0.9444` (`1/18`) | `0.9297` | `0.9340` | `1.0000` (`0/18`) |
| Decision Tree | `0.7266` | `0.7315` | `0.9444` (`1/18`) | `0.7422` | `0.7419` | `0.9444` (`1/18`) |
| Random Forest | `0.9062` | `0.9024` | `0.7778` (`4/18`) | `0.8828` | `0.8821` | `0.7778` (`4/18`) |
| **Gradient Boosting** *(selected)* | **`0.9062`** | **`0.9158`** | **`0.9444` (`1/18`)** | **`0.8984`** | **`0.9051`** | **`1.0000` (`0/18`)** |

*(Note: Logistic Regression achieved slightly higher held-out test Macro F1 at `0.9340` vs. Gradient Boosting's `0.9051`, but model selection strictly followed validation performance where Gradient Boosting led at `0.9158`. Both caught 18/18 CRITICAL cases on the test set.)*

**Per-Class Held-Out Test Metrics — `Gradient Boosting` (128 samples)**
| Priority | Precision | Recall | F1-Score | Support |
| :--- | :---: | :---: | :---: | :---: |
| `LOW` | `0.8788` | `0.9062` | `0.8923` | 32 |
| `MEDIUM` | `0.8974` | `0.8333` | `0.8642` | 42 |
| `HIGH` | `0.9167` | `0.9167` | `0.9167` | 36 |
| `CRITICAL` | `0.9000` | `1.0000` | `0.9474` | 18 |

**Confusion Matrix — `Gradient Boosting` (Test Set)**
| True \ Pred | LOW | MEDIUM | HIGH | CRITICAL |
| :--- | :---: | :---: | :---: | :---: |
| **LOW** | 29 | 3 | 0 | 0 |
| **MEDIUM** | 4 | 35 | 3 | 0 |
| **HIGH** | 0 | 1 | 33 | 2 |
| **CRITICAL** | 0 | 0 | 0 | 18 |

### 9.8 Independent Rule-Based Safety Escalation (`safety_rules.py`)
Safety rules execute **independently of ML** (even when the ML artifact is missing) and **always take precedence**:
- `FIRE_SMOKE_GAS` → `CRITICAL`: fire, smoke, flames, gas leak, explosion, burning/burnt smell, melted plastic + evacuation/fire-alarm guidance.
- `ELECTRICAL_SHOCK_OR_SPARK` → `CRITICAL`: sparks/sparking, short circuit, exposed live wire, electric shock + breaker isolation/electrician guidance.
- `WATER_NEAR_ELECTRICAL` → `CRITICAL`: water/leak/flood near electrical panel, socket, wiring, server, or burst pipe / major water leak + electrocution/shutoff guidance.
- `STRUCTURAL_OR_ENTRAPMENT` → `CRITICAL`: trapped in elevator, ceiling/wall collapse, falling concrete/debris, structural cracks, shattered glass, chemical spill, sewage overflow + cordon-off guidance.
- Explicit `safety_concern=true` floor: escalates to `CRITICAL` if combined with essential service interruption, `people_affected >= 25`, or `Electrical`; otherwise `HIGH`.
- Minor cosmetic rule: lowers over-predicted cosmetic items (e.g., `faded paint`, `minor scratch`) to `LOW` with `requires_admin_review=true` only when no safety, essential-service, or large-crowd signals apply.

### 9.9 Fallback Strategy and Explainability
- **Category fallback (`fallback.py`):** Fires on empty input (`RULE_FALLBACK_EMPTY`), missing/broken Joblib artifact (`RULE_FALLBACK`), or calibrated confidence `< 0.40` (routes via keyword match or `Other` with `RULE_FALLBACK_NO_MATCH`).
- **Priority explainability (`predict_priority.py`):** Reports triggered safety rules and matched terms, active structured factors (`people_affected`, `safety_concern`, `essential_service_interrupted`, `recurring_issue`, `category`, `location_type`), and model-supported non-stopword active features (filtering out zeroed binary flags after `StandardScaler`).

---

## 10. Implementation

### 10.1 Authentication and Authorization Module
- **Files:** `SecurityConfig.java`, `JwtService.java`, `CookieOrHeaderBearerTokenResolver.java`, `EnabledUserJwtValidator.java`, `SecurityJsonErrorWriter.java`, `AuthService.java`, `AuthController.java`, `DataInitializer.java`.
- **Key Features:** Native Spring Security 7.2 Nimbus HS256 JWT (`48`-byte random secret in gitignored `application-local.properties`); HttpOnly `SameSite=Lax` cookie (`ACCESS_TOKEN`) plus `Bearer` header support; stateless session policy; immediate revocation for disabled users; BCrypt password hashing; JSON `401`/`403` error responses.
- **Note on `/api/auth/refresh`:** Intentionally omitted because no rotated refresh-token table was required for this release.

### 10.2 User Management Module
- **Files:** `User.java`, `Role.java`, `UserRepository.java`, `UserService.java`, `UserController.java`, `UsersPage.jsx`.
- **Key Features:** Admin-only listing, account creation (any role), role updates, and enable/disable toggles. Prevents self-disable and self-demotion. Automatically links a newly created/updated `TECHNICIAN` user to an existing `Technician` profile with a matching email.

### 10.3 Service Request Management Module
- **Files:** `ServiceRequest.java`, `ServiceRequestInputDto.java`, `ServiceRequestRepository.java`, `ServiceRequestService.java`, `ServiceRequestController.java`.
- **Key Features:** Validated DTOs, atomic optional assignment/unassignment on create/update, strict ownership enforcement (`USER` sees/edits/cancels own `PENDING`; `TECHNICIAN` updates status and `maintenance_notes` on assigned jobs), `resolved_at` timestamping on `COMPLETED`, and `PUT /api/requests/{id}/ai-review` for `ADMIN` accept/override auditing.

### 10.4 Technician Management Module
- **Files:** `Technician.java`, `TechnicianInputDto.java`, `TechnicianRepository.java`, `TechnicianService.java`, `TechnicianController.java`, `Technicians.jsx`.
- **Key Features:** Unique normalized email check (`409 Conflict`), automatic `AVAILABLE`/`BUSY` recalculation using indexed `existsByTechnicianIdAndStatusNotIn` (`COMPLETED`/`CANCELLED` excluded), deletion protection when requests are assigned (`409 Conflict`), and read-only availability indicator in UI matching backend logic.

### 10.5 AI Classification and Priority Integration Module
- **Files:** `ai-service/*.py`, `AiClientConfig.java`, `AiIntegrationService.java`, `AiController.java`, `aiApi.js`, `PriorityBadge.jsx`.
- **Key Features:** `RestClient` with `2000ms` connect and `5000ms` read timeouts; `locationType` normalization (`CLASSROOM` → `Classroom`); response validation; logs every call into `ai_classification_logs`; allows request submission even if Flask is offline (`aiAvailable=false`, `"AI analysis unavailable"`).

### 10.6 Technician Recommendation and Assignment Module
- **Files:** `TechnicianRecommendationService.java`, `TechnicianRecommendRequestDto.java`, `TechnicianRecommendationItemDto.java`, `TechnicianRecommendationResponseDto.java`, `AssignTechnicianRequestDto.java`, `TechnicianController.java`, `ServiceRequestService.java`.
- **Key Features:** Rule-based weighted scoring (`50%` specialization, `25%` availability, `25%` workload balance; configurable via `application.properties`); excludes non-matching and unavailable technicians from normal recommendations; guards against duplicate assignment (`409`), assigning to `COMPLETED`/`CANCELLED` requests (`409`), and assigning unavailable technicians without explicit `overrideUnavailable=true` + non-blank `overrideReason` (`409`).

### 10.7 Role-Based Dashboards Module
- **Files:** `App.jsx`, `App.css`, `ProtectedRoute.jsx`, `AuthContext.jsx`, `LoginPage.jsx`, `RegisterPage.jsx`, `UnauthorizedPage.jsx`.
- **Key Features:** Real URL routing (`react-router-dom`) blocking unauthorized direct URL navigation (`/technicians`, `/users`, `/analytics` → `/unauthorized` for non-admins; unauthenticated → `/login`); role-tailored banners, stats cards, AI analysis card, admin review controls, technician notes editor, `Start Work`, and `Mark Completed`.

### 10.8 Analytics and Reporting Module
- **Files:** `AnalyticsService.java`, `AnalyticsController.java`, `ReportExportService.java`, `ReportController.java`, `AnalyticsPage.jsx`, `Analytics.css`, `analyticsApi.js`.
- **Key Features:** 8 live KPI cards, 6 Recharts visualizations (status donut, category bar, priority bar, open vs. completed bar, monthly line trends, weekly grouped bar), technician workload table (fairness note + `"Insufficient data"` when untimed), AI classification log analytics, date-range presets/custom range, and PDF (OpenPDF), Excel `.xlsx` (Apache POI, 4 sheets), and formula-safe CSV exports.

---

## 11. Testing and Results

### 11.1 Automated Test Suite Summary
| Test Suite | Executed | Passed | Failed | Result |
| :--- | :---: | :---: | :---: | :---: |
| JUnit 5 + Spring Boot Test (`service-management/`) | 11 | 11 | 0 | `BUILD SUCCESS` |
| Python AI/ML `pytest` (`ai-service/`) | 16 | 16 | 0 | `16 passed in 41.39s` |
| Frontend ESLint + Vite Production Build (`frontend/`) | 2 | 2 | 0 | `0 errors, built in 2.71s` |
| Live E2E, Security & Performance Suite (Flask + Spring + MySQL) | 18 | 18 | 0 | All assertions passed |
| MySQL 8.0 & Flyway Audit (`v1`–`v5`) | 5 | 5 | 0 | All `success=1` |
| **Total Executed Checks** | **52** | **52** | **0** | **100% Passed** |

### 11.2 Functional and API Testing
Key verified API behaviors:
- Unauthenticated protected requests (`/api/requests`, `/api/auth/me`, `/api/users`, `/api/technicians`, `/api/ai/analyze`, `/api/analytics/overview`, `/api/reports/pdf`) → **`401 Unauthorized`**.
- Self-registration forces `role=USER` (`201 Created`, HttpOnly cookie, zero password leak); duplicate email → **`409 Conflict`**.
- Invalid login / disabled user re-login / disabled user existing token / expired JWT / tampered JWT → **`401 Unauthorized`**.
- Empty or invalid request payloads (`peopleAffected: -1`, invalid types, `startDate > endDate`) → **`400 Bad Request`**.
- Missing request ID → **`404 Not Found`**.
- Deleting assigned technician / duplicate technician email / duplicate request assignment / assigning to `COMPLETED` / assigning `BUSY` technician without override → **`409 Conflict`**.
- Assigning `BUSY` technician with explicit override + reason → **`200 OK`**, reason persisted.
- Flask stopped intentionally → `GET /api/ai/health` returns `unavailable`, `POST /api/ai/analyze` returns `aiAvailable: false` (`"AI analysis unavailable"`), `POST /api/requests` still succeeds (`201 Created`).
- Export endpoints verified in Phase 8: CSV (`681` bytes, title + real row), Excel `.xlsx` (`6,350` bytes, `'PK'` OOXML signature), PDF (`2,425` bytes, `'%PDF'` signature).

### 11.3 End-to-End Integration Workflow Testing (12 Steps)
Executed live against Flask (`5001`), Spring Boot JAR (`8089`), and MySQL (`3306`):
1. Registered `UserA` (`201`) and `UserB` (`201`) — zero password leak.
2. `UserA` ran `POST /api/ai/analyze` (`"The classroom fan is not working"`, `Classroom`, `30`) → `200` (`Electrical`, `HIGH`).
3. `UserA` submitted `POST /api/requests` → `201`, AI predictions & audit fields saved in MySQL.
4. `ADMIN` requested `POST /api/technicians/recommend` → `200`, ranked `Rahul Kumar` first.
5. `ADMIN` assigned `TechA` → `200`.
6. `TechA` viewed request (`200`) and completed it with maintenance notes (`200`, `resolvedAtSet=True`).
7. `ADMIN` queried `GET /api/analytics/overview` → `200` (`total=4`, `completed=4`, reflecting live DB).
8. `ADMIN` exported CSV (`hasNew=True`), Excel `.xlsx`, and PDF.
9. Cleanup removed all temporary test records; final DB verified intact (`3` requests, `1` technician).

### 11.4 Security Testing
- Cross-user isolation (`UserB` → `UserA`'s request): `GET` → **`403`**, `DELETE` → **`403`**.
- Cross-technician isolation (`TechB` → `TechA`'s request): `GET` → **`403`**, `PUT /notes` → **`403`**.
- SQL injection probe (`email: "' OR '1'='1"` on `/api/auth/login`): **`400`** (rejected safely; parameterized JPA everywhere).
- Invalid JWT (`Bearer not.a.jwt`): **`401`**.
- Password hashing: MySQL `users.password` verified starting with **`$2a$`** (BCrypt).
- Sensitive data exposure: zero `"password"` keys present in `/api/users`, `/api/requests`, or `/api/technicians` JSON responses.
- CSV formula neutralization: verified `'=CMD|` prefixed with single quote by JUnit test `AnalyticsAndReportServiceTest`.

### 11.5 Performance Measurements (Actual Localhost Timings)
| Endpoint | Measured Latency |
| :--- | :---: |
| Flask `POST /predict-category` | `97 ms` |
| Flask `POST /predict-priority` | `656 ms` |
| Spring `POST /api/ai/analyze` (category + priority + DB log) | `655 ms` |
| Spring `POST /api/requests` (AI + MySQL insert + log) | `500 ms` |
| Spring `GET /api/requests` | `206 ms` |
| Spring `POST /api/technicians/recommend` | `220 ms` |
| Spring `GET /api/analytics/overview` | `94 ms` |
| Spring `GET /api/reports/csv` | `99 ms` |
| Spring `GET /api/reports/pdf` | `570 ms` |
| Spring `GET /api/reports/excel` *(cold Apache POI init)* | `2,868 ms` |

### 11.6 Bugs Identified and Resolved
- **Phase 2:** Swallowed `IllegalStateException` in `TechnicianController.deleteTechnician` returning empty `404` instead of `409`; `findAll().stream()` full-table scans in availability logic; non-atomic create+assign frontend save; residual Vite starter CSS constraints; duplicate `spring.application.name`; hardcoded DB password.
- **Phase 3:** Spring Data JPA derived `TechnicianRepository.findByUserId` collided with the helper getter `getUserId()` causing `500` — resolved with explicit `@Query("SELECT t FROM Technician t WHERE t.user.id = :userId")`.
- **Phase 5:** `StandardScaler` rendered `false` binary flags as non-zero in priority explainability features — filtered strictly by raw boolean input values and display stopwords.
- **Phases 2, 3, 8:** ESLint `react-hooks/set-state-in-effect` warnings fixed in `Technicians.jsx` and `AnalyticsPage.jsx`.
- **Phase 9:** Strict Mockito `UnnecessaryStubbingException` in `AnalyticsAndReportServiceTest` fixed by asserting `getAiPerformance(...)`.

### 11.7 Honest Disclosure of Testing Limitations
- No automated browser click-through suite (e.g., Playwright/Cypress) was executed; frontend checks cover ESLint, Vite production build, and live backend API verification.
- Localhost latency was measured under single-user conditions on small MySQL tables (not a high-concurrency load test).
- In the Phase 9 PowerShell script, `Invoke-WebRequest -OutFile` prints `$null` (`0`) for `$resp.StatusCode` in PowerShell 5.1; file creation (`hasNew=True`) succeeded, and HTTP `200` + binary signatures were explicitly verified in Phase 8.

---

## 12. Screenshot Checklist

> **Note:** No automated screenshots were generated during development. Before final university submission, start all three services (`ai-service`, `service-management`, `frontend`) and capture actual browser screenshots for each item below:

| # | Screen / Feature | Route / Location | What to Capture | Status |
| :---: | :--- | :--- | :--- | :---: |
| 1 | Login Page | `/login` | FixIt branding, email/password form, Sign In button | `[ ] To capture` |
| 2 | Registration Page | `/register` | Full name, email, phone, password confirmation | `[ ] To capture` |
| 3 | Admin Dashboard | `/` (`ADMIN`) | Summary KPIs, requests table with Category & PriorityBadge | `[ ] To capture` |
| 4 | User Dashboard | `/` (`USER`) | Scoped own requests, `+ New Request` button | `[ ] To capture` |
| 5 | Technician Dashboard | `/` (`TECHNICIAN`) | Assigned-only queue, notes editor, `Start Work` / `Mark Completed` | `[ ] To capture` |
| 6 | Create Request Form | Modal (`+ New Request`) | Structured context fields (`locationType`, `peopleAffected`, checkboxes) | `[ ] To capture` |
| 7 | AI Prediction & Safety Warning | Modal (`Analyze with AI`) | Predicted category + confidence, suggested priority, emergency guidance banner | `[ ] To capture` |
| 8 | Admin AI Review & Technician Recommendation | Request Details Modal | Accept/Override panel, rule-based score cards, manual override input | `[ ] To capture` |
| 9 | Technicians & Users Management | `/technicians`, `/users` | Technician table with auto availability; Users role/status management | `[ ] To capture` |
| 10 | Analytics Dashboard | `/analytics` | Date filters, 8 KPI cards, 6 Recharts charts, technician & AI analytics | `[ ] To capture` |
| 11 | Exported Reports | Downloaded files | Sample opened PDF report, Excel `.xlsx` workbook, and CSV file | `[ ] To capture` |

---

## 13. Conclusion and Future Scope

### 13.1 Key Achievements
The project successfully transforms a basic manual maintenance CRUD system into a secure, explainable, AI-assisted **Service Request & Maintenance Management Platform** running completely locally with zero paid APIs. It integrates real, leak-free **Scikit-learn** pipelines (`Calibrated Linear SVM` for classification and `Gradient Boosting` with `ColumnTransformer` for priority), an independent **safety escalation engine**, **Spring Security + Nimbus HS256 JWT (HttpOnly cookies)** RBAC, **Flyway** versioned migrations preserving all existing MySQL data, transparent **rule-based technician recommendations**, live **Recharts** analytics, and **PDF/Excel/CSV** report generation.

### 13.2 Known Limitations
- ML models are trained on **curated synthetic datasets** (`490` and `640` rows); real-world accuracy should be re-evaluated after collecting anonymized historical tickets.
- Priority `Gradient Boosting` uses native multiclass probabilities and global feature importances (filtered to active inputs) rather than SHAP local attributions.
- Binary technician availability (`AVAILABLE` at 0 active, `BUSY` at ≥1 active) preserves legacy semantics; multi-ticket concurrent capacity would require extending availability states.
- Vite emits a non-blocking bundle-size advisory (`794.96 kB`) due to bundling Recharts in the main chunk.
- Legacy requests (`id=3, 4, 5`) lack `resolved_at` and AI metadata.

### 13.3 Future Enhancements (Not Yet Implemented)
- **Active retraining loop:** Export admin-verified overrides (`category`/`priority` vs. `predicted_category`/`suggested_priority`) to periodically retrain and re-evaluate models on real tickets.
- **SHAP / LIME explainability** and probability recalibration (`CalibratedClassifierCV`) for the priority model.
- **SLA timers & automated escalation alerts** plus real-time WebSocket / email / SMS notifications.
- **Preventive / recurring maintenance scheduler** (`@Scheduled` Spring jobs) and asset/equipment QR tagging.
- **Image attachment uploads** with optional computer-vision damage detection.
- **Frontend code-splitting** (`React.lazy` for `AnalyticsPage`), **server-side pagination/sorting**, **Docker Compose** deployment, and **Playwright** browser E2E test automation.

---

## 14. References

1. **Spring Boot Documentation (4.x):** https://docs.spring.io/spring-boot/
2. **Spring Security Reference — OAuth 2.0 Resource Server (JWT):** https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
3. **Flyway Database Migrations Documentation:** https://documentation.red-gate.com/fd
4. **React Official Documentation:** https://react.dev/
5. **Vite Documentation:** https://vite.dev/
6. **Recharts Documentation:** https://recharts.org/
7. **Flask Documentation (3.x):** https://flask.palletsprojects.com/
8. **MySQL 8.0 Reference Manual:** https://dev.mysql.com/doc/refman/8.0/en/
9. **Pedregosa, F., et al. (2011).** *Scikit-learn: Machine Learning in Python.* Journal of Machine Learning Research (JMLR), 12, 2825–2830.
10. **Salton, G., & Buckley, C. (1988).** *Term-weighting approaches in automatic text retrieval.* Information Processing & Management, 24(5), 513–523. (Foundational TF-IDF weighting)
11. **Cortes, C., & Vapnik, V. (1995).** *Support-vector networks.* Machine Learning, 20(3), 273–297.
12. **Platt, J. C. (1999).** *Probabilistic outputs for support vector machines and comparisons to regularized likelihood methods.* Advances in Large Margin Classifiers. (Sigmoid calibration used by `CalibratedClassifierCV`)
13. **Friedman, J. H. (2001).** *Greedy function approximation: A gradient boosting machine.* Annals of Statistics, 29(5), 1189–1232.
14. **Jones, M., Bradley, J., & Sakimura, N. (2015).** *JSON Web Token (JWT).* RFC 7519, IETF.
