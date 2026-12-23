# FixIt — Production Deployment Guide (Vercel + Railway)

This guide deploys all four components of **FixIt** from your GitHub repository:
`https://github.com/TejaswiniDasari07/FixIt-Service-Request-Maintenance-Management-System`

## Architecture
| Component | Platform | Root Directory | Health Check |
|---|---|---|---|
| **MySQL 8.0 Database** | Railway | Managed service | Built-in |
| **Python AI/ML Service (Gunicorn + Flask)** | Railway | `ai-service` | `GET /health` |
| **Spring Boot Backend (Java 25)** | Railway | `service-management` | `GET /api/health` |
| **React + Vite Frontend** | Vercel | `frontend` | `GET /` |

> **Security:** Never commit passwords, JWT secrets, database URLs, or `.env` files. Set every secret only inside the Railway / Vercel **Variables** dashboard. Local development (`application-local.properties`, `localhost:5173`, `localhost:8080`, `127.0.0.1:5001`) remains unchanged.

---

## Step 1 — Deploy MySQL on Railway
1. Open https://railway.app and sign in with GitHub.
2. Click **New Project** → **Database** → **Add MySQL**.
3. Wait until MySQL shows **Active**.
4. Open the MySQL service → **Variables** tab and note the reference variables:
   - `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD`
   - *(Tip: Use Railway variable references like `${{MySQL.MYSQLPASSWORD}}` in Step 3 so credentials are never copied manually.)*

---

## Step 2 — Deploy Python AI/ML Service on Railway
1. In the **same** Railway project, click **+ New** → **GitHub Repo** → select `FixIt-Service-Request-Maintenance-Management-System`.
2. Open the new service → **Settings**:
   - **Root Directory:** `ai-service`
   - Railway automatically detects `ai-service/railway.toml` and `ai-service/Dockerfile` (runs `gunicorn` with 2 workers on `${PORT:-5001}` and includes `models/*.joblib` + `evaluation/*`).
3. Under **Networking**, click **Generate Domain** (or note the private URL `http://<ai-service-name>.railway.internal:5001`).
4. Verify after deploy:
   - `GET https://<ai-service-domain>/health` → `"status": "ok"`, `"model_available": true`, `"priority_model_available": true`.

Optional variables:
- `CONFIDENCE_THRESHOLD` (default `0.40`)
- `PRIORITY_CONFIDENCE_THRESHOLD` (default `0.40`)

---

## Step 3 — Deploy Spring Boot Backend on Railway
1. In the **same** Railway project, click **+ New** → **GitHub Repo** → select `FixIt-Service-Request-Maintenance-Management-System`.
2. Open the new service → **Settings**:
   - **Root Directory:** `service-management`
   - Railway automatically detects `service-management/railway.toml` and `service-management/Dockerfile` (Java 25 multi-stage build, health check `/api/health`).
3. Under **Variables**, add:

| Variable Name | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `JWT_SECRET` | Generate a random string of **at least 32 characters** (never reuse dev secret) |
| `JWT_ISSUER` | `service-management` |
| `COOKIE_SECURE` | `true` |
| `COOKIE_SAME_SITE` | `None` *(required for cross-site Vercel ↔ Railway HttpOnly cookies)* |
| `CORS_ALLOWED_ORIGINS` | `https://<your-vercel-app>.vercel.app` *(update immediately after Step 4)* |
| `AI_SERVICE_BASE_URL` | `https://<ai-service-domain>` *(or `http://<ai-service>.railway.internal:5001`)* |
| `BOOTSTRAP_ADMIN_NAME` | `System Admin` |
| `BOOTSTRAP_ADMIN_EMAIL` | Your admin email |
| `BOOTSTRAP_ADMIN_PASSWORD` | Strong admin password |
| `SEED_TECHNICIAN_PASSWORD` | Strong initial password for the 26 seeded technicians *(optional; leave blank to skip creating logins)* |
| `JPA_SHOW_SQL` | `false` |
| `JPA_FORMAT_SQL` | `false` |

4. Under **Networking**, click **Generate Domain**.
5. On startup, Flyway automatically executes migrations **`V1` → `V7`**, initializes the bootstrap `ADMIN` account (if missing), and seeds the 26 technicians idempotently.
6. Verify:
   - `GET https://<backend-domain>/api/health` → `{"status":"ok","service":"fixit-backend"}`.

---

## Step 4 — Deploy React Frontend on Vercel
1. Open https://vercel.com and sign in with GitHub.
2. Click **Add New…** → **Project** → import `FixIt-Service-Request-Maintenance-Management-System`.
3. Configure:
   - **Framework Preset:** `Vite`
   - **Root Directory:** `frontend`
   - **Build Command:** `npm run build`
   - **Output Directory:** `dist`
   - `frontend/vercel.json` is automatically applied for React Router SPA refresh handling (`/*` → `/index.html`).
4. Under **Environment Variables**, add:
   - `VITE_API_BASE_URL` = `https://<backend-domain>` *(no trailing slash)*
5. Click **Deploy**.
6. Copy your live Vercel URL (`https://<your-vercel-app>.vercel.app`), go back to **Railway → Spring Boot Backend → Variables**, set `CORS_ALLOWED_ORIGINS` to that exact URL, and redeploy the backend.

---

## Step 5 — Post-Deployment Production Test Checklist
1. Register a new `USER` at `/register` → verify redirect to `/user/dashboard` and `USER` role.
2. Sign out and sign in as `ADMIN` at `/login` → verify `/admin/dashboard`, **Technicians**, **Users**, and **Analytics** load.
3. Sign out and sign in as a `TECHNICIAN` → verify `/technician/dashboard` loads and admin URLs redirect to `/unauthorized`.
4. Submit a complaint (e.g., `Home` location type, `"Wi-Fi not working"`) → verify AI category (`IT Support`), priority prediction, and automatic assignment (`Network Technician`).
5. Verify the assigned complaint appears on the technician's dashboard, update status to `IN_PROGRESS` / `COMPLETED` with maintenance notes.
6. Open **Admin → Analytics** → verify charts including **Requests by Location Type** and test CSV/Excel/PDF exports.
7. Refresh nested routes (`/admin/dashboard`, `/technicians`, `/analytics`) directly in the browser to confirm zero 404s.
8. Restart the Railway backend service and verify complaints, users, and technicians persist in MySQL.
9. Check browser DevTools → Network & Console for zero CORS errors or cookie warnings.
