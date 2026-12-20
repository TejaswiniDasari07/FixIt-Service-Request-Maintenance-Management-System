# Maintenance Priority Prediction — Evaluation Summary

- **Generated (UTC):** 2026-12-20T16:45:51.033502+00:00
- **Data Origin:** synthetic_curated *(synthetic, not real-world urgency logs)*
- **Dataset Size:** 640 unique rows (train: 384, val: 128, test: 128)
- **Selected Model:** **Gradient Boosting**
- **Selection Criterion:** Highest validation CRITICAL recall, then validation macro F1, then validation accuracy

## Model Comparison (Validation & Held-Out Test)

| Model | Val Accuracy | Val Macro F1 | Val CRITICAL Recall (Missed) | Test Accuracy | Test Macro F1 | Test CRITICAL Recall (Missed) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| Logistic Regression | 0.9062 | 0.9047 | 0.9444 (1/18) | 0.9297 | 0.9340 | 1.0000 (0/18) |
| Decision Tree | 0.7266 | 0.7315 | 0.9444 (1/18) | 0.7422 | 0.7419 | 0.9444 (1/18) |
| Random Forest | 0.9062 | 0.9024 | 0.7778 (4/18) | 0.8828 | 0.8821 | 0.7778 (4/18) |
| Gradient Boosting | 0.9062 | 0.9158 | 0.9444 (1/18) | 0.8984 | 0.9051 | 1.0000 (0/18) |

## Confusion Matrix (Gradient Boosting — Held-Out Test Set)

| True \ Pred | LOW | MEDIUM | HIGH | CRITICAL |
| :--- | :---: | :---: | :---: | :---: |
| LOW | 29 | 3 | 0 | 0 |
| MEDIUM | 4 | 35 | 3 | 0 |
| HIGH | 0 | 1 | 33 | 2 |
| CRITICAL | 0 | 0 | 0 | 18 |
