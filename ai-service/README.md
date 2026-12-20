# AI Maintenance Complaint Classification Service (`ai-service`)

Independent local Python ML microservice using **Flask**, **Scikit-learn**, **TF-IDF**, **Pandas**, **NumPy**, and **Joblib** to classify maintenance complaints into seven categories:

1. `Electrical`
2. `Plumbing`
3. `HVAC`
4. `Civil`
5. `Cleaning`
6. `IT Support`
7. `Other`

No paid APIs, external LLMs, or cloud AI services are used.

## Dataset Transparency
`dataset/maintenance_complaints.csv` is a **manually curated synthetic dataset** (`data_origin='synthetic_curated'`) created for local development and academic demonstration. It is **not** real customer ticket data. Duplicate texts and contradictory labels are automatically checked and rejected before training.

## Project Structure
```text
ai-service/
├── app.py                   # Flask API (/health, /metrics, /predict-category)
├── build_dataset.py         # Reproducible curated dataset generator
├── preprocessing.py         # Text normalization preserving technical terms
├── fallback.py              # Transparent keyword rule-based fallback
├── train_model.py           # Zero-leakage training, CV comparison, calibration, evaluation
├── predict.py               # Joblib model loader + prediction & fallback wrapper
├── test_service.py          # Pytest test suite
├── requirements.txt
├── dataset/
│   └── maintenance_complaints.csv
├── models/
│   ├── complaint_classifier.joblib
│   └── model_metadata.json
└── evaluation/
    ├── evaluation_report.json
    ├── confusion_matrix.csv
    └── evaluation_summary.md
```

## Setup (Windows PowerShell)
```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

## Generate Dataset & Train Model
```powershell
.\.venv\Scripts\python.exe build_dataset.py
.\.venv\Scripts\python.exe train_model.py
```
`train_model.py` splits the dataset (`80/20` stratified) **before** fitting any TF-IDF vectorizer, compares **Multinomial Naive Bayes**, **Logistic Regression**, and **Calibrated Linear SVM** (`CalibratedClassifierCV` wrapping `LinearSVC`) via **5-fold Stratified Cross-Validation on the training split only**, selects the best model by mean CV macro F1-score, and evaluates once on the held-out 20% test set.

## Run Flask API
```powershell
.\.venv\Scripts\python.exe app.py
```
Default address: `http://127.0.0.1:5001` (configurable via `FLASK_HOST`, `FLASK_PORT`, `FLASK_DEBUG`, and `CONFIDENCE_THRESHOLD`).

## Endpoints
- `GET /health` — Service status, model availability, active model name, categories, and threshold.
- `GET /metrics` — Real saved `evaluation/evaluation_report.json`.
- `POST /predict-category` — Body: `{"description": "The classroom fan is not working"}`

## Fallback Logic
The service triggers `fallback.py` whenever:
- Input description is empty or contains no usable text (`RULE_FALLBACK_EMPTY`).
- The trained Joblib model artifact is unavailable or fails to load (`RULE_FALLBACK` / `RULE_FALLBACK_NO_MATCH`).
- The calibrated ML probability is below `CONFIDENCE_THRESHOLD` (default `0.40`).

## Run Tests
```powershell
.\.venv\Scripts\python.exe -m pytest -v
```
