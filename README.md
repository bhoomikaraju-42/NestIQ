# 🏠 NestIQ — Hostel & PG Finder

**Find a place that feels like home.**
A full-stack web app for discovering, comparing and shortlisting hostels and PG accommodation — React + Spring Boot + PostgreSQL.

> 🔗 Live demo: _add your Vercel URL here after deploying_
> 📄 Free-tier deployment guide: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)

---

## Table of contents

1. [Features and current status](#-features-and-current-status)
2. [Tech stack](#-tech-stack)
3. [Architecture](#-architecture)
4. [Quick start (local)](#-quick-start-local)
5. [Configuration](#-configuration)
6. [API overview](#-api-overview)
7. [Security model](#-security-model)
8. [Testing](#-testing)
9. [Docker](#-docker)
10. [Deployment (free tier)](#-deployment-free-tier)
11. [Project structure](#-project-structure)
12. [Known limitations and roadmap](#-known-limitations-and-roadmap)

---

## ✨ Features and current status

| Area | What works today | Status |
|---|---|---|
| **Search** | Text/locality search, filters (type, gender, price, verified, food, metro, co-working, amenities, sharing type), sorting, pagination | ✅ Backend + UI |
| **Nearby search** | Distance-based search with the Haversine formula | ✅ Backend + UI |
| **Listing details** | Photos, facilities, rules, room types, nearby places, rating breakdown | ✅ Backend + UI |
| **Compare** | Side-by-side comparison of shortlisted listings | ✅ UI |
| **AI-style recommendations** | Top-rated / flagged listings per city with a generated summary (rule-based, not a real ML model) | ✅ Backend + UI |
| **Auth** | Register / login with JWT, BCrypt password hashing, session-expiry handling | ✅ Backend + UI |
| **Roles** | `USER`, `OWNER`, `ADMIN` enforced on the server | ✅ Backend |
| **Wishlist & profile** | Save/unsave listings, edit profile and budget | ✅ Backend + UI |
| **Bookings** | Create, list, cancel, confirm/reject with a status workflow and room-count tracking | ✅ Backend · 🟡 UI only lists "my bookings" |
| **Reviews** | Create (one per user per hostel), helpful votes, owner reply, moderation | ✅ Backend · 🟡 UI shows reviews, no submit form yet |
| **Admin** | Manage listings, verify, deactivate, moderate reviews, manage user roles | ✅ Backend · 🟡 dashboards are placeholders |

## 🛠️ Tech stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite 5, React Router 7 |
| Backend | Java 21, Spring Boot 3.2, Spring Web, Spring Data JPA (Hibernate), Spring Security, Bean Validation |
| Auth | JWT (jjwt 0.12), BCrypt |
| Database | H2 in-memory (local dev) · PostgreSQL (production) |
| Cache | Caffeine (in-memory, 10 min TTL) — no Redis needed |
| API docs | springdoc-openapi / Swagger UI (dev only) |
| Quality | JUnit 5, Mockito, MockMvc, GitHub Actions CI |
| Containers | Docker, Docker Compose, nginx |

## 🏗️ Architecture

```mermaid
flowchart LR
    B[Browser<br/>React SPA] -->|/api/*| P[Reverse proxy<br/>Vite dev / nginx / Vercel rewrite]
    P --> S[Spring Boot API<br/>context path /api]
    S --> F[JwtAuthFilter<br/>role from token]
    F --> C[Controllers]
    C --> V[Services<br/>business rules]
    V --> R[Repositories<br/>Spring Data JPA]
    R --> D[(H2 dev<br/>PostgreSQL prod)]
```

- **Layers:** Controller → Service → Repository → Database. Controllers stay thin; rules (room counts, status transitions, duplicate reviews) live in services.
- **Stateless auth:** the API issues a signed JWT; the filter turns it into a Spring `Authentication` with `ROLE_USER|OWNER|ADMIN`.
- **Same-origin API:** the SPA always calls the relative path `/api`, which a proxy forwards to the backend. That avoids CORS entirely in dev and production.

## 🚀 Quick start (local)

**Prerequisites:** Java 21, Maven 3.9+, Node 20+.

```bash
git clone https://github.com/jahnavipgowda-cell/NestIQ.git
cd NestIQ          # use the folder that contains backend/ and frontend/
```

**1. Backend** (http://localhost:8080/api)

```bash
cd backend
mvn spring-boot:run
```

No setup needed: the default profile uses an in-memory H2 database, loads demo hostels from `data.sql` and creates demo accounts. Swagger UI: http://localhost:8080/api/swagger-ui.html

**2. Frontend** (http://localhost:5173)

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/api` to the backend (see `frontend/vite.config.js`).

**Demo accounts — local/dev and tests only** (never created in production):

| Role | Email | Password |
|---|---|---|
| Admin | `admin@nestiq.in` | `admin123` |
| Student | `user@nestiq.in` | `user123` |
| Owner | `owner@nestiq.in` | `owner123` |

> The data in `data.sql` (hostel names, phone numbers, emails, reviews) is **fictional demo data**.

## ⚙️ Configuration

All secrets come from environment variables. Nothing sensitive is committed (`.env` is git-ignored; copy `.env.example`).

| Variable | Where | Required | Purpose |
|---|---|---|---|
| `JWT_SECRET` | dev profile | optional | Signing key, ≥ 32 chars. A clearly-labelled dev-only fallback exists so a fresh clone starts. |
| `APP_JWT_SECRET` | prod | **yes** | Signing key, ≥ 32 chars. Generate: `openssl rand -base64 48`. The app refuses to start with a short key. |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | prod | **yes** | PostgreSQL, e.g. `jdbc:postgresql://HOST/DB?sslmode=require` |
| `APP_CORS_ALLOWED_ORIGINS` | prod | no | Comma-separated browser origins. Empty = same-origin only. |
| `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` | prod | no | Creates your first real admin (password ≥ 12 chars). |
| `PORT` | prod | no | Injected by most hosts; defaults to 8080. |
| `SPRING_PROFILES_ACTIVE` | prod | **yes** | Set to `prod`. |
| `VITE_API_URL` | frontend build | no | Only if frontend and backend are on different domains without a proxy. |

## 📡 API overview

Base URL: `/api`. Errors use one JSON shape: `{ timestamp, status, error, message }` with correct status codes (400 / 401 / 403 / 404 / 409 / 422).

| Method & path | Access | Description |
|---|---|---|
| `POST /auth/register`, `POST /auth/login` | public | Create account / sign in → access + refresh token |
| `GET /hostels/search` | public | Filtered, sorted, paginated search (page size capped at 50) |
| `GET /hostels/{id}` | public | Full listing details |
| `GET /hostels/nearby`, `/recommendations`, `/stats`, `/cities` | public | Location search, per-city picks, stats, city list |
| `GET /reviews/hostel/{id}` | public | Reviews for a listing |
| `GET/PUT /users/me`, `GET/POST/DELETE /users/me/saved/{id}` | logged in | Profile and wishlist |
| `POST /bookings`, `GET /bookings/my`, `DELETE /bookings/{id}` | logged in | Create / list / cancel **your own** bookings |
| `GET /bookings/ref/{reference}` | owner of booking, OWNER, ADMIN | Look up by reference |
| `GET /bookings/hostel/{id}`, `PATCH /bookings/{id}/status` | OWNER, ADMIN | Manage bookings |
| `POST /reviews`, `POST /reviews/{id}/helpful` | logged in | Add a review (one per hostel) / vote |
| `POST /reviews/{id}/owner-reply` | OWNER, ADMIN | Reply to a review |
| `/admin/**` | ADMIN | Listings, verification, moderation, users and roles, dashboard stats |
| `GET /actuator/health`, `/actuator/info` | public | Health checks (everything else under `/actuator` is ADMIN-only) |

## 🔐 Security model

- Passwords hashed with **BCrypt**; the hash is never serialised (`@JsonIgnore`) or logged.
- **JWT access tokens** carry the user's role; **refresh tokens are typed** and rejected as access tokens. Secrets must be ≥ 32 chars or the app will not start.
- **Roles enforced server-side** via URL rules *and* `@PreAuthorize`; the frontend role check is only a UI convenience.
- All actions use the **authenticated user's id** (never a client-supplied or hardcoded id); admins cannot change their own role.
- **CORS** is an explicit allow-list — no wildcard.
- Bean Validation on inputs; paging and radius are bounded; `data.sql` and demo accounts never run in production.
- Production profile disables Swagger and the H2 console and exposes only `health`/`info`.
- Booking creation uses a **row lock** so the last room cannot be double-booked, and status changes follow a strict workflow (`PENDING → CONFIRMED/CANCELLED/REJECTED`, `CONFIRMED → COMPLETED/CANCELLED`).

## 🧪 Testing

```bash
cd backend && mvn test        # unit tests + MockMvc integration tests (H2)
cd frontend && npm run build  # type/bundle check
```

CI (`.github/workflows/ci.yml`) runs both on every push and pull request. Highlights: role-based access, refresh-token rejection, duplicate registration, paging caps, booking room accounting, JWT validation.

## 🐳 Docker

```bash
cp .env.example .env       # set POSTGRES_PASSWORD and APP_JWT_SECRET
docker compose up --build  # app on http://localhost
```

The stack is PostgreSQL + Spring Boot + nginx serving the built React app. Tables are created on first start; load the demo data once:

```bash
docker compose exec -T postgres psql -U nestiq -d hostelfinderdb < backend/src/main/resources/data.sql
```

## ☁️ Deployment (free tier)

Recommended zero-cost setup: **Neon** (PostgreSQL) + **Render** (Spring Boot, Docker) + **Vercel** (React). Free tiers sleep when idle, so the first request after a pause can take about a minute. Step-by-step instructions and troubleshooting: **[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)**.

## 📁 Project structure

```
.
├── backend/
│   ├── src/main/java/com/hostelfinder/
│   │   ├── config/        SecurityConfig, DataInitializer, ...
│   │   ├── security/      JwtAuthFilter
│   │   ├── controller/    REST endpoints
│   │   ├── service/       business logic (Auth, Jwt, Hostel, Booking, Review)
│   │   ├── repository/    Spring Data JPA + search specifications
│   │   ├── model/         JPA entities
│   │   ├── dto/           request / response objects
│   │   └── exception/     typed exceptions + global handler
│   ├── src/main/resources/ application*.properties, data.sql (demo data)
│   └── src/test/          unit + integration tests
├── frontend/              React + Vite app (Dockerfile, nginx.conf, vercel.json)
├── docs/DEPLOYMENT.md     free-tier deployment guide
├── docker-compose.yml     local full stack
└── .github/workflows/     CI
```

## 🗺️ Known limitations and roadmap

Being upfront about what is not finished:

- **Owners are not linked to hostels yet.** Any `OWNER` can manage bookings/replies for any listing. Next step: add `owner_id` to `hostels` and check it in the services.
- **Frontend gaps:** no booking form, review form or cancel button yet (the APIs and service functions exist); Owner/Admin dashboards are placeholders.
- **Tokens:** access tokens last 24 h, there is no refresh endpoint yet, and the token lives in `localStorage` (XSS-sensitive). Role changes apply when the token is renewed.
- **Database migrations:** production uses `ddl-auto=update`; move to Flyway for long-lived data.
- **No rate limiting** on login/register yet.
- **Dependencies:** Spring Boot 3.2.x is an older line — upgrade to a current release.
- **Payments, email notifications and image upload** are not implemented.

## 📝 License

Add a license of your choice (e.g. MIT) as `LICENSE` before sharing the repository publicly.
