# Maintenance Complaint Classification — Evaluation Summary

- **Generated (UTC):** 2026-12-20T16:38:54.651486+00:00
- **Data Origin:** synthetic_curated *(not real customer tickets)*
- **Dataset Size:** 490 unique samples (train: 392, test: 98)
- **Selected Model:** **Calibrated Linear SVM**
- **Selection Criterion:** Highest 5-fold CV macro F1-score (tie-break: CV accuracy)

## Model Comparison

| Model | 5-Fold CV Accuracy | 5-Fold CV Macro F1 | Test Accuracy | Test Macro Precision | Test Macro Recall | Test Macro F1 |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| Multinomial Naive Bayes | 0.6607 ± 0.0456 | 0.6586 ± 0.0471 | 0.7347 | 0.7578 | 0.7347 | 0.7271 |
| Logistic Regression | 0.6939 ± 0.0384 | 0.6949 ± 0.0368 | 0.7959 | 0.7906 | 0.7959 | 0.7898 |
| Calibrated Linear SVM | 0.6964 ± 0.0315 | 0.6978 ± 0.0300 | 0.8061 | 0.8084 | 0.8061 | 0.8038 |

## Confusion Matrix (Calibrated Linear SVM — Held-Out Test Set)

| True \ Pred | Civil | Cleaning | Electrical | HVAC | IT Support | Other | Plumbing |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Civil | 12 | 2 | 0 | 0 | 0 | 0 | 0 |
| Cleaning | 3 | 8 | 2 | 0 | 0 | 0 | 1 |
| Electrical | 0 | 0 | 10 | 1 | 2 | 0 | 1 |
| HVAC | 0 | 0 | 0 | 14 | 0 | 0 | 0 |
| IT Support | 0 | 0 | 3 | 0 | 10 | 1 | 0 |
| Other | 1 | 0 | 1 | 0 | 0 | 12 | 0 |
| Plumbing | 0 | 1 | 0 | 0 | 0 | 0 | 13 |
