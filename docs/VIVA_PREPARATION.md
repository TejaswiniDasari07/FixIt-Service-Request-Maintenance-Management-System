# Chapter 15: Viva Preparation Guide (85 Questions & Answers)

**Project:** AI-Powered Service Request Classification and Intelligent Maintenance Management System (`FixIt`)  
All answers match the actual implemented code, database schema, evaluation metrics, and test results.

---

## A. Basic Project Questions (1–30)

1. **What is the title and main goal of your project?**  
   *AI-Powered Service Request Classification and Intelligent Maintenance Management System (`FixIt`).* Its goal is to automate maintenance complaint categorization, urgency/priority suggestion with safety escalation, technician recommendation, role-based workflow tracking, and live analytics/reporting without using paid cloud AI APIs.

2. **Why did you upgrade an existing system instead of building from scratch?**  
   To demonstrate realistic software engineering: analyzing legacy code, preserving existing MySQL records (`3` service requests, `1` technician), fixing bugs incrementally, adding versioned Flyway migrations, and integrating modular AI and security features without breaking working CRUD operations.

3. **Who are the three user roles in the system?**  
   `ADMIN` (full control, reviews AI, assigns technicians, manages users/technicians, views analytics, exports reports), `USER` (submits and tracks own requests, edits/cancels `PENDING` requests), and `TECHNICIAN` (views assigned requests, adds maintenance notes, updates status, completes jobs).

4. **What problem did the original manual system have?**  
   It had no authentication, no category classification, no automated priority or safety escalation, manual unfiltered technician selection, full-table scans for availability, no resolution timestamps, no analytics, and no PDF/Excel/CSV reports.

5. **What technologies are used across the three tiers?**  
   Frontend: React 19 + Vite 8 + React Router + Recharts. Backend: Java 25 + Spring Boot 4.2.1 + Spring Security + Flyway + MySQL 8.0.46. AI/ML Service: Python 3.13 + Flask 3.1.3 + Scikit-learn 1.10.0 + Pandas + NumPy + Joblib.

6. **Did you use ChatGPT, OpenAI, or any paid external API?**  
   No. All machine-learning models are trained and served locally using Scikit-learn and Flask on `http://127.0.0.1:5001`.

7. **What maintenance categories does your classifier support?**  
   Seven categories: `Electrical`, `Plumbing`, `HVAC`, `Civil`, `Cleaning`, `IT Support`, and `Other`.

8. **What priority levels are supported?**  
   Four levels: `LOW` (neutral), `MEDIUM` (informational), `HIGH` (warning), and `CRITICAL` (urgent).

9. **What happens when a user enters a complaint like "The classroom fan is not working"?**  
   Flask classifies it as `Electrical` (confidence `0.8574`, `Calibrated Linear SVM`), predicts priority using structured context (`locationType`, `peopleAffected`, etc.), returns an explanation, and Spring Boot saves both the prediction audit fields and confirmed values.

10. **What happens if the Python AI service is turned off or crashes?**  
    Spring Boot catches the connection/timeout error (`2s` connect, `5s` read), logs a warning safely, returns `"AI analysis unavailable"` with `aiAvailable=false`, never fabricates a prediction, and still allows the service request to be saved (`HTTP 201`).

11. **Does the system blindly trust AI predictions?**  
    No. Original AI predictions (`predictedCategory`, `suggestedPriority`) are stored separately from final confirmed values (`category`, `priority`). Administrators can accept or override them via `PUT /api/requests/{id}/ai-review`, recording `aiOverridden`, `aiReviewedBy`, and `aiReviewedAt`.

12. **What safety hazards trigger automatic escalation?**  
    Fire/smoke/gas leaks, electrical sparks/short circuits/exposed live wires/shocks, major water leakage near electrical equipment/servers, and structural collapse/shattered glass/trapped-elevator/chemical-spill/sewage-overflow hazards.

13. **Is technician recommendation powered by machine learning?**  
    No — it is explicitly implemented as a **transparent rule-based weighted scoring algorithm** (50% specialization match, 25% availability, 25% workload balance) using live MySQL counts. We do not claim it is ML because no historical dispatch training dataset exists yet.

14. **Can a `USER` assign a technician or view analytics?**  
    No. Both frontend routes and backend Spring Security endpoints enforce `ROLE_ADMIN` and return `HTTP 403 Forbidden` to non-admins.

15. **Can a `USER` view or delete another user's request?**  
    No. `ServiceRequestService` checks ownership (`createdBy.id == currentUser.id`) and throws `ForbiddenException` (`403`).

16. **Can a `USER` edit or cancel a request that is already `IN_PROGRESS` or `COMPLETED`?**  
    No. Users can only edit or cancel their own `PENDING` requests.

17. **What can a `TECHNICIAN` do on an assigned request?**  
    View details, add or update `maintenanceNotes`, change status (`IN_PROGRESS`, `COMPLETED`), and mark work completed. Technicians cannot create requests, delete requests, reassign technicians, cancel requests, or access unassigned requests.

18. **How is technician availability updated?**  
    Automatically whenever a request is created with an assignee, reassigned, unassigned, deleted, completed, or cancelled, using a single centralized method in `TechnicianService` backed by an indexed `EXISTS` query.

19. **Do `COMPLETED` or `CANCELLED` requests count as active workload?**  
    No. Both are excluded from `activeWorkload` calculations (`status NOT IN ('COMPLETED', 'CANCELLED')`).

20. **Can an admin delete a technician who still has assigned requests?**  
    No. The backend throws `ConflictException` (`409 Conflict`): *"Cannot delete technician. Please unassign their service requests first."*

21. **Can an admin assign the same technician twice to the same request?**  
    No. Duplicate assignment is blocked with `409 Conflict`.

22. **Can an admin assign an unavailable (`BUSY`) technician?**  
    Only by providing an explicit override (`overrideUnavailable: true`) and a non-blank `overrideReason`, which is persisted in `service_requests.assignment_override_reason`.

23. **What report formats can an admin download?**  
    PDF (`maintenance_report.pdf` via OpenPDF), Excel (`maintenance_report.xlsx` via Apache POI with 4 sheets), and CSV (`maintenance_report.csv`, RFC-4180 escaped and formula-safe).

24. **Do report exports respect the selected date filter?**  
    Yes. Passing `?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD` filters all analytics endpoints and all three downloadable reports consistently.

25. **What charts are shown in the Analytics dashboard?**  
    Six Recharts visualizations: Requests by Status (donut), Requests by Category (bar), Requests by Priority (bar), Open vs. Completed (bar), Monthly Trends (line), and Weekly Trends (grouped bar), plus Accepted vs. Overridden AI review donut and AI Predicted Category bar chart.

26. **How is the project version-controlled and backed up?**  
    Before making edits, we created a full project ZIP backup (`backups/project_backup_20261220.zip`) and a UTF-8 MySQL 8.0 dump (`backups/service_management_backup_20261220.sql`), initialized a local Git repo, and excluded secrets/backups via `.gitignore`.

27. **How are database passwords kept out of Git?**  
    `application.properties` uses environment placeholders (`${DB_PASSWORD:}`) and imports optional gitignored `application-local.properties`, where local credentials and the JWT secret live.

28. **What does the `PriorityBadge` component do for accessibility?**  
    It never relies on color alone — it combines distinct icons, uppercase labels, and color/border styling: `▽ LOW`, `● MEDIUM`, `▲ HIGH`, `⚠ CRITICAL`.

29. **What are the three commands to run the full system?**  
    Terminal 1: `.\ai-service\.venv\Scripts\python.exe .\ai-service\app.py` (`:5001`).  
    Terminal 2: `.\service-management\mvnw.cmd -f .\service-management\pom.xml spring-boot:run` (`:8080`).  
    Terminal 3: `npm --prefix .\frontend run dev` (`:5173`).

30. **What was the biggest bug you discovered in the original codebase?**  
    `TechnicianController.deleteTechnician` caught `RuntimeException` and converted `IllegalStateException` into an empty `404 Not Found` instead of `409 Conflict`, and availability logic scanned the entire `service_requests` table using `findAll().stream()`.

---

## B. Technical Questions (31–50)

31. **Why did you use `RestClient` instead of `RestTemplate` or `WebClient`?**  
    `RestClient` is Spring Boot 4's modern synchronous HTTP client with a clean fluent API, zero extra reactive dependencies, and direct timeout support via `JdkClientHttpRequestFactory`.

32. **Why did you choose `spring-boot-starter-oauth2-resource-server` (Nimbus) instead of `jjwt`?**  
    Spring Boot 4.2 ships Jackson 3 (`tools.jackson`), whereas `jjwt-jackson` depends on Jackson 2 (`com.fasterxml.jackson`). Native Spring Security Nimbus JWT integrates directly with Spring Security 7.2 and avoids Jackson dependency conflicts.

33. **How do React and Spring Boot share cookies across ports `5173` and `8080`?**  
    Spring Security's `CorsConfigurationSource` explicitly allows origin `http://localhost:5173` with `allowCredentials(true)`, and React's `client.js` sends `credentials: 'include'` on every `fetch` call.

34. **What is the role of `GlobalExceptionHandler`?**  
    Annotated with `@RestControllerAdvice`, it catches `ResourceNotFoundException` (`404`), `ConflictException`/`IllegalStateException` (`409`), `BadRequestException`/`MethodArgumentNotValidException` (`400`), `UnauthorizedException` (`401`), `ForbiddenException` (`403`), and unexpected errors (`500`) to return a uniform `ErrorResponse` JSON structure without leaking stack traces.

35. **How did you fix the non-atomic request creation + assignment bug?**  
    We added optional `technicianId` and `unassignTechnician` fields to `ServiceRequestInputDto` and handled request persistence, assignment, and availability recalculation inside a single `@Transactional` method (`ServiceRequestService`), avoiding duplicate requests when the second call failed.

36. **What is the difference between `PUT /api/requests/{id}` and `PUT /api/requests/{id}/ai-review`?**  
    `PUT /api/requests/{id}` updates general request details (role-scoped for `ADMIN`, `USER`, or `TECHNICIAN`). `PUT /api/requests/{id}/ai-review` is `ADMIN`-only, confirms final `category` and `priority`, preserves immutable `predictedCategory` and `suggestedPriority`, sets `aiOverridden`, and records reviewer and timestamp.

37. **Why do you use DTOs instead of accepting JPA entities directly in controllers?**  
    DTOs prevent mass-assignment vulnerabilities (e.g., a user injecting `role: "ADMIN"` or `status: "COMPLETED"`), decouple API contracts from database schema, and apply Bean Validation (`@NotBlank`, `@Email`, `@Size`, `@Pattern`, `@Min`, `@Max`).

38. **How does `@JsonIgnore` protect sensitive fields?**  
    `User.password` has `@JsonIgnore` **and** user endpoints always map through the `UserResponseDto` record (defense in depth). `ServiceRequest.createdBy`, `ServiceRequest.aiReviewedBy`, and `Technician.user` also carry `@JsonIgnore`, exposing only safe derived fields (`createdByName`, `userId`).

39. **How does `React Router` prevent manual URL access to restricted pages?**  
    `ProtectedRoute` checks `AuthContext` (`user`, `loading`) and `allowedRoles`. Unauthenticated users navigating to `/`, `/technicians`, `/users`, or `/analytics` are redirected to `/login`; authenticated non-admins navigating to admin pages are redirected to `/unauthorized`.

40. **Why did you encounter a `react-hooks/set-state-in-effect` ESLint error and how did you fix it?**  
    Calling a helper function that synchronously calls `setState` inside `useEffect` triggers React 19 ESLint warnings. Moving the `async` fetch function directly inside `useEffect` with an `active` cancellation flag fixed it cleanly.

41. **Why did `TechnicianRepository.findByUserId` fail with `UnknownPathException` during Phase 3?**  
    Adding a helper getter `public Long getUserId()` caused Spring Data JPA to parse `findByUserId` as property `t.userId` instead of traversing `t.user.id`. Replacing it with explicit `@Query("SELECT t FROM Technician t WHERE t.user.id = :userId")` resolved it.

42. **Why does `OpenPDF` work for PDF exports and `Apache POI` for Excel exports?**  
    OpenPDF generates lightweight standards-compliant A4 PDF documents (`%PDF` header) directly in memory (`ByteArrayOutputStream`). Apache POI `XSSFWorkbook` produces native `.xlsx` OOXML multi-sheet workbooks (`Summary`, `Distributions`, `Technicians`, `Service Requests`).

43. **How do you prevent CSV formula injection?**  
    In `ReportExportService.escapeCsv`, any cell value starting with `=`, `+`, `-`, or `@` is prefixed with a single quote (`'`) before RFC-4180 quoting, preventing spreadsheet apps from executing injected formulas.

44. **How is the Flask model loaded without retraining on every HTTP request?**  
    `ComplaintPredictor` and `PriorityPredictor` call `joblib.load(...)` once when `create_app()` initializes the Flask app at startup, keeping inference latency low (`97ms` category, `656ms` priority on localhost).

45. **How does `frontend/src/api/client.js` handle `401` responses?**  
    It registers an `onUnauthorized` callback from `AuthContext` that clears React user state when a protected endpoint returns `401`, redirecting cleanly to `/login` (ignoring `/api/auth/login`, `/api/auth/register`, and initial `/api/auth/me` probe).

46. **How did you fix the conflicting Vite starter `index.css`?**  
    Removed the template `#root { width: 1126px; text-align: center; }` and dark-mode variable overrides so `App.css` controls the full-width responsive dashboard layout.

47. **What HTTP status codes does your API return?**  
    `200 OK`, `201 Created` (POST resource creation), `400 Bad Request` (validation/malformed JSON/invalid date range), `401 Unauthorized` (missing/invalid/expired JWT or disabled user), `403 Forbidden` (insufficient role or ownership violation), `404 Not Found` (missing entity), `409 Conflict` (duplicate email, duplicate assignment, deleting assigned tech, busy tech without override), `500 Internal Server Error` (sanitized unexpected failure).

48. **How does Spring Boot validate `locationType` passed to Flask?**  
    `AiIntegrationService.normalizeLocationType` maps uppercase/enum-style inputs (`CLASSROOM`, `LAB`, `SERVER_ROOM`, `OUTDOOR_PARKING`) to the exact labels seen by `OneHotEncoder` (`Classroom`, `Laboratory`, `Server Room`, `Outdoor / Parking`).

49. **Why is `DataInitializer` safe for Git?**  
    It reads `app.bootstrap.admin.email` and `app.bootstrap.admin.password` from env vars / gitignored `application-local.properties`, hashes with BCrypt, and does nothing if the config is blank or the email already exists.

50. **What are the benefits of the `mvn test` suite you wrote in Phase 9?**  
    11 JUnit 5 tests cover recommendation scoring/filtering, safety escalation priority floor, cross-user/cross-tech isolation, duplicate/busy override conflicts, admin override auditing, date-range validation, CSV formula neutralization, PDF/Excel binary signatures, empty DB handling, and Spring/MySQL/Flyway context startup.

---

## C. AIML Questions (51–65)

51. **What is TF-IDF and why did you use n-grams `(1, 2)` with `sublinear_tf=True`?**  
    TF-IDF weights words higher when frequent in a complaint but rare across all complaints. Bigrams `(1, 2)` capture critical phrases like `"water leak"`, `"short circuit"`, `"live wire"`, and `"warm air"`. `sublinear_tf=True` applies `1 + log(tf)` to reduce dominance of repeated words.

52. **Why did you compare Multinomial Naive Bayes, Logistic Regression, and Linear SVM for category classification?**  
    All three are strong, fast, interpretable linear/probabilistic baselines for sparse high-dimensional TF-IDF text features on modest datasets without risking overfitting like deep neural networks.

53. **Why did you wrap `LinearSVC` in `CalibratedClassifierCV(method="sigmoid", cv=5)`?**  
    Raw `LinearSVC.decision_function` returns signed distances to hyperplanes, **not probabilities**. Platt/sigmoid calibration via 5-fold CV converts those margins into calibrated probabilities suitable for confidence thresholding (`0.40`).

54. **How did you prevent data leakage during training?**  
    The stratified `80/20` split (category) and `60/20/20` split (priority) execute **before** fitting any `TfidfVectorizer`, `OneHotEncoder`, `SimpleImputer`, or `StandardScaler`. Everything is wrapped inside `sklearn.pipeline.Pipeline` and evaluated via cross-validation strictly on the training split.

55. **Which category model won and what were its exact metrics?**  
    **Calibrated Linear SVM**: 5-fold CV Accuracy `0.6964 ± 0.0315`, CV Macro F1 `0.6978 ± 0.0300`, Held-Out Test Accuracy **`0.8061`**, Macro Precision **`0.8084`**, Macro Recall **`0.8061`**, Macro F1 **`0.8038`**.

56. **Which category was easiest and which was hardest for the model?**  
    From the test confusion matrix (14 samples each): `HVAC` was easiest (`14/14` recalled, F1 `0.9655`), followed by `Plumbing` (`13/14`, F1 `0.8966`). `Cleaning` was hardest (`8/14` recalled, F1 `0.6400`), overlapping slightly with `Civil` on dust/stain/surface descriptions.

57. **Why do you use macro F1-score instead of accuracy alone?**  
    Macro F1 treats every class equally regardless of support size, ensuring rare or harder classes (especially `CRITICAL` priority at `14.1%` of the dataset) are not hidden behind majority-class accuracy.

58. **How did you handle class imbalance in the priority dataset?**  
    `LOW` (160), `MEDIUM` (210), `HIGH` (180), `CRITICAL` (90). We used `class_weight="balanced"` for Logistic Regression/Decision Tree, `class_weight="balanced_subsample"` for Random Forest, and `compute_sample_weight("balanced", y_train)` for Gradient Boosting.

59. **Why did you select `Gradient Boosting` for priority when `Logistic Regression` had higher test Macro F1 (`0.9340` vs. `0.9051`)?**  
    Proper ML methodology requires selecting on the **validation set** without peeking at the held-out test set. On validation, both tied on `CRITICAL` recall (`17/18 = 0.9444`) and accuracy (`0.9062`), and Gradient Boosting achieved higher validation Macro F1 (`0.9158` vs. `0.9047`). On the test set, both caught `18/18` (`0` missed) `CRITICAL` cases.

60. **What is `ColumnTransformer` and why did you use it for priority prediction?**  
    It applies distinct preprocessing pipelines to heterogeneous columns in one leak-free object: TF-IDF for `description`, `OneHotEncoder` for `category` and `location_type`, and `SimpleImputer` + `StandardScaler` for numeric/binary columns.

61. **Why do safety rules override ML predictions?**  
    ML models are probabilistic and can misclassify rare or novel dangerous wording. In life-safety situations (fire, smoke, gas, electrical sparks, exposed live wires, water near electrical panels), deterministic safety rules guarantee `CRITICAL` escalation with emergency guidance even if the ML model is offline.

62. **Are your datasets real customer tickets?**  
    No. Both `maintenance_complaints.csv` (`490` rows) and `maintenance_priority.csv` (`640` rows) are **manually curated synthetic datasets** explicitly tagged `data_origin='synthetic_curated'`. Real-world accuracy will likely be lower and must be re-evaluated after collecting real tickets.

63. **What explainability bug did you catch when inspecting `Gradient Boosting` output?**  
    `StandardScaler` turns binary `0` (`false`) into a non-zero z-score, so checking `val != 0` falsely surfaced `safety_concern` and `essential_service_interrupted` even when they were `false`. We fixed `predict_priority.py` to check raw boolean input values and filter display stopwords.

64. **Why is `confidence` returned as `null` when a safety rule overrides ML?**  
    Because the decision came from a deterministic rule rather than a probabilistic model. Returning a fake confidence like `1.0` would blur the distinction between rule overrides and ML probabilities (the underlying ML prediction is still attached inside `ml_prediction` for auditing).

65. **Why can't production override counts be called "ML model accuracy"?**  
    Because human overrides reflect real-world agreement (including policy decisions, shifting priorities, or unreviewed items) rather than a controlled, independently labeled held-out benchmark. Formal metrics are served separately at `GET /metrics` and `GET /priority-metrics`.

---

## D. Database Questions (66–75)

66. **Why did you switch from `hibernate.ddl-auto=update` to Flyway + `ddl-auto=validate`?**  
    `ddl-auto=update` can silently alter schemas unpredictably and cannot be versioned or audited. Flyway applies deterministic, ordered SQL migrations (`V1`–`V5`), while `validate` verifies JPA entities match the schema exactly at startup.

67. **How did you introduce Flyway without deleting existing records?**  
    By setting `spring.flyway.baseline-on-migrate=true` and `spring.flyway.baseline-version=1` alongside `V1__baseline_existing_schema.sql`. Flyway recorded version `1` on the existing database without executing `V1`, then applied strictly additive migrations `V2`–`V5`.

68. **What are the four tables in the final database?**  
    `users`, `technicians`, `service_requests`, and `ai_classification_logs` (plus `flyway_schema_history`).

69. **Describe the relationships between the tables.**  
    `users` 1—0..1 `technicians` (`user_id` unique FK); `users` 1—* `service_requests` (`created_by_user_id` and `ai_reviewed_by_user_id`); `technicians` 1—* `service_requests` (`technician_id`); `service_requests` 1—* `ai_classification_logs` (`request_id`).

70. **Why is `ON DELETE SET NULL` used on audit foreign keys?**  
    To preserve historical maintenance records and AI logs even if a referencing user or request is later deleted.

71. **How did you eliminate full-table scans when updating technician availability?**  
    Replaced `findAll().stream()` with Spring Data JPA derived queries: `existsByTechnicianIdAndStatusNotIn`, `countByTechnicianIdAndStatusNotIn`, `countByTechnicianIdAndStatusIgnoreCase`, and `existsByTechnicianId`.

72. **Why is `resolved_at` nullable for legacy completed requests?**  
    Legacy rows (`id=3, 4, 5`) existed before Phase 8. Leaving `resolved_at` as `NULL` avoids inventing fake completion timestamps; Analytics honestly displays `"Insufficient data"` for them.

73. **Why is `ai_classification_logs` a separate table instead of only storing columns on `service_requests`?**  
    Users can run preview analyses via `POST /api/ai/analyze` without submitting a request. A dedicated log table tracks **all** AI predictions (both previews and saved requests) with timestamps for date-range AI analytics.

74. **Why are both `category` and `predicted_category` stored on `service_requests`?**  
    `predicted_category` (and `suggested_priority`) are immutable audit records of what AI originally suggested; `category` (and `priority`) store the confirmed operational values after optional admin override.

75. **How does `@Transactional` protect assignment operations?**  
    Assigning or reassigning a technician updates the request row, optional override reason, old technician availability, and new technician availability in one database transaction — if any step fails, the entire update rolls back cleanly.

---

## E. Architecture and Security Questions (76–85)

76. **Why use a separate Python Flask microservice instead of rewriting ML in Java?**  
    Python's Scikit-learn, Pandas, and NumPy ecosystem is the industry standard for NLP/ML training and calibration. Decoupling keeps Java focused on transactional business logic and security, lets each service scale/retrain independently, and prevents Python downtime from crashing the core web app.

77. **Why store JWT in an HttpOnly cookie instead of `localStorage`?**  
    `localStorage` is readable by any JavaScript running on the page, making tokens vulnerable to XSS theft. An `HttpOnly` cookie cannot be read by `document.cookie`, reducing XSS token-exposure risk.

78. **What are the trade-offs of `SameSite=Lax` HttpOnly cookies?**  
    `SameSite=Lax` protects well against classic CSRF on cross-origin POSTs, and CORS restricts allowed origins strictly. For production HTTPS deployment, `COOKIE_SECURE=true` must be enabled and an explicit CSRF token / double-submit cookie can be added if non-JSON endpoints are introduced.

79. **How does your backend revoke access immediately when an admin disables a user?**  
    JWTs are normally stateless until expiration. Our custom `EnabledUserJwtValidator` plugs into `NimbusJwtDecoder` and checks `userRepository.findByEmail(sub)` on every authenticated request, rejecting disabled/deleted accounts immediately with `401`.

80. **How do you prevent privilege escalation during self-registration?**  
    `RegisterRequestDto` has no `role` field, and `AuthService.register` unconditionally assigns `Role.USER`. Only an authenticated `ADMIN` can create `ADMIN` or `TECHNICIAN` accounts via `POST /api/users`.

81. **How is SQL injection prevented?**  
    All database access uses Spring Data JPA / parameterized JPQL queries (`:param` bindings) with Bean Validation (`@Email`, `@Size`, `@Pattern`). Verified by sending `' OR '1'='1` to `/api/auth/login`, which returned `400`.

82. **Why is backend RBAC required even though React hides restricted buttons and routes?**  
    Client-side checks only improve UX; attackers can bypass React using `curl`, Postman, or browser DevTools. Every protected rule is enforced on the server via Spring Security URL matchers, `@PreAuthorize`, and service-layer ownership checks.

83. **Why does `CookieOrHeaderBearerTokenResolver` support both cookies and `Authorization: Bearer`?**  
    Browsers use the secure `HttpOnly` cookie automatically, while automated test scripts, `curl`, and Postman can pass `Authorization: Bearer <jwt>` cleanly through the exact same `NimbusJwtDecoder` pipeline.

84. **How do timeouts protect Spring Boot if the Flask microservice hangs?**  
    `AiClientConfig` sets a `2000ms` connection timeout and `5000ms` read timeout on `JdkClientHttpRequestFactory`, preventing exhausted servlet threads and ensuring requests fall back quickly to `aiAvailable=false`.

85. **What is the single most important thing to improve before deploying this to production?**  
    Collect and anonymize real historical maintenance tickets to retrain and re-evaluate both ML models, enable HTTPS with `COOKIE_SECURE=true` and rotated secrets, add Docker Compose orchestration, add rate limiting on `/api/auth/login`, and run automated browser E2E + load testing.
