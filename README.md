# 🏠 NestIQ — Hostel & PG Finder

**Find a place that feels like home.**
A full-stack web app for discovering, comparing and shortlisting hostels and PG accommodation, built with React, Spring Boot and PostgreSQL.

🔗 Live demo: _add your Vercel URL here_

---

## ✨ Features

| Area | What works today |
|---|---|
| **Search** | Text/locality search, filters (type, gender, price, verified, food, metro, co-working, amenities), sorting, pagination |
| **Nearby search** | Distance-based search using the Haversine formula |
| **Listing details** | Facilities, rules, room types, nearby places, rating breakdown |
| **Compare** | Side-by-side comparison of shortlisted listings |
| **Recommendations** | Top-rated listings per city (rule-based, not a machine-learning model) |
| **Authentication** | Register and login with JWT, BCrypt password hashing, session-expiry handling |
| **Roles** | `USER`, `OWNER`, `ADMIN` enforced on the server |
| **Wishlist & profile** | Save/unsave listings, edit profile and budget |
| **Bookings** | Backend API with status workflow and room-count tracking (the website only lists "my bookings") |
| **Reviews** | Backend API: one review per user per hostel, helpful votes (the website shows reviews but has no submit form yet) |
| **Admin** | Backend API to manage listings, verify, moderate reviews and manage user roles |

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite 5, React Router 7 |
| Backend | Java 21, Spring Boot 3.2, Spring Data JPA, Spring Security |
| Auth | JWT, BCrypt |
| Database | H2 in-memory (local) · PostgreSQL (production) |
| Cache | Caffeine (in-memory) |
| Testing | JUnit 5, Mockito, MockMvc, GitHub Actions |

## 🚀 Run Locally

**Requirements:** Java 21, Maven 3.9+, Node 20+

```bash
git clone https://github.com/YOUR-USERNAME/YOUR-REPO.git
cd YOUR-REPO
```

**Backend** (http://localhost:8080/api)

```bash
cd backend
mvn spring-boot:run
```

The default profile uses an in-memory H2 database, loads demo hostels from `data.sql` and creates demo accounts.

**Frontend** (http://localhost:5173)

```bash
cd frontend
npm install
npm run dev
```

Vite forwards `/api` requests to the backend (see `frontend/vite.config.js`).

**Demo accounts (local development and tests only):**

| Role | Email | Password |
|---|---|---|
| Admin | `admin@nestiq.in` | `admin123` |
| Student | `user@nestiq.in` | `user123` |
| Owner | `owner@nestiq.in` | `owner123` |

> The hostel names, phone numbers, emails and reviews in `data.sql` are fictional demo data.

## ⚙️ Configuration

Secrets are read from environment variables. Nothing sensitive is committed to the repository.

| Variable | Required | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Production | Set to `prod` |
| `APP_JWT_SECRET` | Production | Signing key, at least 32 characters |
| `SPRING_DATASOURCE_URL` | Production | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Production | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Production | Database password |
| `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` | Optional | Creates your first admin (password at least 12 characters) |
| `APP_CORS_ALLOWED_ORIGINS` | Optional | Comma-separated browser origins allowed to call the API |
| `VITE_API_URL` | Optional | Backend URL if the frontend does not proxy `/api` |

## 📡 API Overview

Base URL: `/api`

| Method & path | Access | Description |
|---|---|---|
| `POST /auth/register`, `POST /auth/login` | Public | Create an account / sign in |
| `GET /hostels/search` | Public | Filtered, sorted, paginated search (page size capped at 50) |
| `GET /hostels/{id}` | Public | Listing details |
| `GET /hostels/nearby`, `/recommendations`, `/stats`, `/cities` | Public | Location search, per-city picks, stats, city list |
| `GET /reviews/hostel/{id}` | Public | Reviews for a listing |
| `GET/PUT /users/me`, `GET/POST/DELETE /users/me/saved/{id}` | Logged in | Profile and wishlist |
| `POST /bookings`, `GET /bookings/my`, `DELETE /bookings/{id}` | Logged in | Create, list and cancel your own bookings |
| `POST /reviews`, `POST /reviews/{id}/helpful` | Logged in | Add a review / vote |
| `GET /bookings/hostel/{id}`, `PATCH /bookings/{id}/status` | Admin | Manage bookings |
| `POST /reviews/{id}/owner-reply` | Admin | Reply to a review |
| `/admin/**` | Admin | Listings, verification, moderation, users and roles |
| `GET /actuator/health` | Public | Health check |

## 🔐 Security

- Passwords are hashed with BCrypt and never returned by the API.
- JWT access tokens carry the user's role. Refresh tokens cannot be used as access tokens.
- Roles are enforced on the server with URL rules and `@PreAuthorize`.
- Registration always creates a normal student account. Admin and owner roles can only be given by an admin.
- CORS uses an explicit allow-list, with no wildcard.
- Inputs are validated, and paging and search radius are limited.
- In production, demo accounts, `data.sql` auto-loading, Swagger and the H2 console are all disabled.
- Booking creation uses a row lock so the last room cannot be double-booked.

## 🧪 Testing

```bash
cd backend && mvn test         # unit and integration tests
cd frontend && npm run build   # build check
```

GitHub Actions runs both on every push.

## 📁 Project Structure

```
.
├── backend/
│   ├── src/main/java/com/hostelfinder/
│   │   ├── config/        Security and startup configuration
│   │   ├── security/      JWT filter
│   │   ├── controller/    REST endpoints
│   │   ├── service/       Business logic
│   │   ├── repository/    Database access and search
│   │   ├── model/         Database entities
│   │   ├── dto/           Request / response objects
│   │   └── exception/     Error handling
│   ├── src/main/resources/ application*.properties, data.sql
│   └── src/test/          Tests
├── frontend/              React + Vite app
└── .github/workflows/     CI
```

## 🗺️ Known Limitations

- Hostels are not linked to owner accounts yet, so booking management and review replies are admin-only for now.
- The website has no booking form, review form, or working owner and admin dashboards (the backend APIs exist).
- There is no refresh-token endpoint, so users sign in again after 24 hours.
- Payments, email notifications and image upload are not implemented.