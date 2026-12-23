FROM python:3.13-slim
WORKDIR /app

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PORT=5001

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app.py fallback.py predict.py predict_priority.py preprocessing.py safety_rules.py ./
COPY models/ ./models/
COPY evaluation/ ./evaluation/

EXPOSE 5001
CMD ["sh", "-c", "gunicorn --bind 0.0.0.0:${PORT:-5001} --workers 2 --timeout 60 app:app"]
