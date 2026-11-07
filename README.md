# 🔗 URL Shortener

A production-ready URL shortener built with Java and Spring Boot, featuring Redis caching, click analytics, link expiration and a pre-generated key pool to avoid collisions under high concurrency.

> **Interactive API docs available at** `/docs` after running the project.

---

## Features

- **URL shortening** with 7-character Base62 keys (collision-free by design)
- **Automatic deduplication** — same long URL always returns the same short key
- **Redirect caching** via Redis with 24h TTL
- **Click analytics** — counts redirects using atomic Redis INCR, flushed to PostgreSQL every 60s
- **Link expiration** — links expire after 30 days (configurable), returning `410 Gone`
- **Paginated listing** of all shortened URLs
- **Pre-generated key pool** — keys are generated in background batches, never blocking requests
- **Graceful degradation** — fallback key generation if Redis is unavailable
- **Standardized error responses** across all endpoints
- **Interactive API documentation** via Swagger UI

---

## Tech Stack

- **Java 21** – Language
- **Spring Boot 4.1** – Framework
- **PostgreSQL 16** – Persistent storage
- **Redis 7** – Cache and key pool
- **Flyway** – Database schema versioning
- **Testcontainers** – Integration tests with real infrastructure
- **Docker & Docker Compose** – Containerization
- **GitHub Actions** – CI/CD pipeline
- **SpringDoc OpenAPI** – API documentation

---

## API Reference

Full interactive documentation available at `http://localhost:8080/docs`.

| Method | Endpoint | Description | Status |
|---|---|---|---|
| `POST` | `/api/urls` | Shorten a URL | `201` |
| `GET` | `/api/urls` | List all URLs (paginated) | `200` |
| `GET` | `/{shortKey}` | Redirect to original URL | `302` |
| `GET` | `/api/urls/{shortKey}/stats` | Get click stats for a URL | `200` |
| `DELETE` | `/api/urls/{shortKey}` | Delete a shortened URL | `204` |
| `GET` | `/actuator/health` | Health check | `200` |

### Error responses

All errors follow a consistent format:

```json
{
  "status": 404,
  "error": "Not Found",
  "message": "Nenhuma URL encontrada para a chave: abc1234",
  "timestamp": "2026-07-05T10:00:00Z"
}
```

| Code | Meaning |
|---|---|
| `400` | Invalid or blank URL |
| `404` | Short key not found |
| `405` | HTTP method not supported |
| `410` | Link has expired |
| `500` | Unexpected server error |

---

## Running Locally

### Option 1 — Docker only (recommended, no Java required)

**Prerequisites:** Docker Desktop

```bash
# 1. Clone the repository
git clone https://github.com/Ruanziinn/url-shortener.git
cd url-shortener

# 2. Create the environment file
cp .env.example .env

# 3. Start everything
docker compose --env-file .env -f docker/docker-compose.yml up --build -d

# 4. Check all services are healthy
docker compose -f docker/docker-compose.yml ps
```

Access the API docs at **http://localhost:8080/docs**

---

### Option 2 — Run the app locally, infrastructure in Docker

**Prerequisites:** JDK 21, Maven, Docker

```bash
# 1. Clone and set up environment
git clone https://github.com/Ruanziinn/url-shortener.git
cd url-shortener
cp .env.example .env

# 2. Start PostgreSQL and Redis
docker compose --env-file .env -f docker/docker-compose.yml up postgres redis -d

# 3. Load environment variables and run
set -a && source .env && set +a
./mvnw spring-boot:run
```

---

### Option 3 — Pull image from registry (no source code needed)

**Prerequisites:** Docker Desktop

Download the two files below, place them in the same folder:
- [`docker/docker-compose.prod.yml`](docker/docker-compose.prod.yml)
- [`.env.example`](.env.example) → rename to `.env`

```bash
docker compose --env-file .env -f docker-compose.prod.yml up -d
```

---

## Environment Variables

Copy `.env.example` to `.env` and adjust if needed. Defaults work out of the box for local development.

| Variable | Description | Default |
|---|---|---|
| `POSTGRES_DB` | Database name | `urlshortener` |
| `POSTGRES_USER` | PostgreSQL user | `app_user` |
| `POSTGRES_PASSWORD` | PostgreSQL password | `app_password` |
| `POSTGRES_PORT` | PostgreSQL host port | `5432` |
| `POSTGRES_HOST` | PostgreSQL host (app connection) | `localhost` |
| `REDIS_HOST` | Redis host | `localhost` |
| `REDIS_PORT` | Redis host port | `6379` |
| `SERVER_PORT` | Application port | `8080` |
| `BASE_URL` | Base URL for generating short links | `http://localhost:8080` |

---

## Running Tests

Integration tests use Testcontainers — Docker must be running.

```bash
./mvnw test
```

Testcontainers automatically spins up real PostgreSQL and Redis instances, runs all tests, and tears them down. No local database setup needed.

**Test coverage:**

| Test | What it proves |
|---|---|
| `shouldShortenUrl` | POST creates link and persists to PostgreSQL |
| `shouldReturnSameKey_whenUrlAlreadyExists` | Deduplication works correctly |
| `shouldReturn400_whenUrlIsInvalid` | URL format validation |
| `shouldReturn400_whenUrlIsBlank` | Required field validation |
| `shouldRedirect_andPopulateCache` | GET redirects and populates Redis |
| `shouldRedirectFromCache_afterDeletingFromDatabase` | Cache serves requests independently |
| `shouldReturn404_whenKeyNotFound` | Missing key returns 404 |
| `shouldDeleteUrl_andRemoveFromCache` | DELETE removes from DB and Redis |
| `shouldReturn404_whenDeletingNonExistentKey` | DELETE on missing key returns 404 |
| `shouldReturnExpiresAt_onCreation` | Response includes expiration date |
| `shouldReturn410_whenLinkIsExpired` | Expired link returns 410 Gone |
| `shouldCountClicks_andReturnInStats` | Click counter increments correctly |
| `shouldReturn404_whenGettingStatsOfNonExistentKey` | Stats for missing key returns 404 |
| `shouldReturnPaginatedUrls` | Paginated listing returns correct metadata |
| `shouldReturnEmptyList_whenNoUrls` | Empty state handled correctly |

---

## CI/CD

GitHub Actions pipeline runs automatically on every push and pull request to `main`.

```
push to main
  └── [test] run 15 integration tests with Testcontainers
        └── passed → [build-and-push] build Docker image → push to ghcr.io
        └── failed → pipeline stops, developer notified
```
---

## Stopping the infrastructure

```bash
# Stop containers (data preserved)
docker compose -f docker/docker-compose.yml down

# Stop containers and remove all data
docker compose -f docker/docker-compose.yml down -v
```

---

## 👨‍💻 Author

Developed by **Ruan Ripardo**.

- GitHub: https://github.com/ruanziinn
- LinkedIn: https://www.linkedin.com/in/ruan-ripardo