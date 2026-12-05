# Free deployment guide (no credit card)

Stack: **Neon** (PostgreSQL) → **Render** (Spring Boot, Docker) → **Vercel** (React).
Free plans change over time — check each provider's pricing page before relying on a limit.

> ⏱️ Free services sleep when idle. The first request after a quiet period can take about a minute while the backend wakes up. Open the site once before showing it to someone.

## 0. Before you start

- Push the project to GitHub (from the folder that contains `backend/` and `frontend/`).
- Generate a **new** JWT secret (never reuse a local one):
  ```bash
  openssl rand -base64 48
  ```
- Pick a strong admin password (≥ 12 characters). It creates your first real admin account.

## 1. Database — Neon

1. Create a project at neon.tech and a database (e.g. `hostelfinderdb`).
2. Copy the connection details: **host**, **database**, **user**, **password**.
3. Build the two forms you need:
   - JDBC (for the backend): `jdbc:postgresql://HOST/DB?sslmode=require`
   - psql (for loading data): `postgresql://USER:PASSWORD@HOST/DB?sslmode=require`

## 2. Backend — Render

1. Render → **New → Web Service** → connect your GitHub repo.
2. Language **Docker**, **Root Directory** `backend`, instance type **Free**.
3. Environment variables:

   | Key | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `SPRING_DATASOURCE_URL` | the JDBC URL from step 1 |
   | `SPRING_DATASOURCE_USERNAME` | Neon user |
   | `SPRING_DATASOURCE_PASSWORD` | Neon password |
   | `APP_JWT_SECRET` | your generated secret |
   | `APP_ADMIN_EMAIL` | your admin email |
   | `APP_ADMIN_PASSWORD` | your admin password (≥ 12 chars) |
   | `APP_CORS_ALLOWED_ORIGINS` | your Vercel URL (set after step 4; optional when using the Vercel rewrite) |

4. **Health Check Path:** `/api/actuator/health`
5. Deploy. The first start creates the tables automatically (`ddl-auto=update`). Your API will be at `https://<service>.onrender.com/api`.

The Docker image already sizes the JVM from the container's memory (`MaxRAMPercentage=70`), so it fits a small free instance.

## 3. Load the demo data (once)

After the backend has started successfully (tables exist), from your computer:

```bash
psql "postgresql://USER:PASSWORD@HOST/DB?sslmode=require" -f backend/src/main/resources/data.sql
```

- Run it **once on an empty database**. It uses plain `INSERT`s, so running it twice creates duplicates.
- Production never auto-loads it (`spring.sql.init.mode=never`) for exactly that reason.
- If you ever need to start over: drop the tables (or recreate the Neon database), restart the backend, then load the data again.
- The script was written for H2 and is plain SQL; it has not been run against PostgreSQL in this repo's tests, so if `psql` reports an error, read the line it names — it is usually a quoting or type difference.

## 4. Frontend — Vercel

1. Edit `frontend/vercel.json` and replace `YOUR-BACKEND.onrender.com` with your Render hostname. Commit and push.
2. Vercel → **Add New → Project** → import the repo.
3. **Root Directory:** `frontend` · Framework: Vite · Build: `npm run build` · Output: `dist`.
4. Deploy.

The rewrite sends `/api/*` from your Vercel domain to Render, so the browser only ever talks to one origin — no CORS configuration needed. The second rewrite makes React Router deep links (e.g. `/hostel/3`) work on refresh.

*Alternative without the rewrite:* set `VITE_API_URL=https://<service>.onrender.com/api` in Vercel's environment variables and add the Vercel URL to `APP_CORS_ALLOWED_ORIGINS` on Render.

## 5. Check that it works

- `https://<service>.onrender.com/api/actuator/health` → `{"status":"UP"}`
- `https://<your-app>.vercel.app` → hostels are listed
- Register a user, then sign in with your admin account.
- Optional: `https://<service>.onrender.com/api/swagger-ui.html` should be **404** (disabled in production on purpose).

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| Backend exits with "app.jwt.secret must be at least 32 characters" | `APP_JWT_SECRET` missing or too short |
| `Could not resolve placeholder 'SPRING_DATASOURCE_URL'` | env vars not set on Render, or `SPRING_PROFILES_ACTIVE` is not `prod` |
| Connection errors to Neon | missing `?sslmode=require`, or the database is waking up — retry |
| Site loads but no hostels | demo data not loaded (step 3) |
| API calls return 404/HTML on Vercel | `vercel.json` still contains the `YOUR-BACKEND` placeholder |
| Browser CORS errors | you are bypassing the rewrite — add your frontend origin to `APP_CORS_ALLOWED_ORIGINS` |
| First load takes ~1 minute | free instance was asleep — expected |
| Data disappeared after a redeploy | you are on H2 (dev profile) instead of Neon — check `SPRING_PROFILES_ACTIVE=prod` |

## Security checklist before sharing the link

- [ ] `APP_JWT_SECRET` is new, random and only stored in Render
- [ ] `APP_ADMIN_PASSWORD` is strong; demo accounts do not exist in production
- [ ] No `.env` file or secret appears in `git log` / GitHub
- [ ] Swagger returns 404 in production
- [ ] If a secret was ever committed or pasted publicly, **rotate it** — deleting the file is not enough
