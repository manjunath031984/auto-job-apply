# Auto Job Apply

Production-oriented modular monolith for authenticated job-application workflows, plus Next.js web and Expo Android clients.

## Phase 4 status

Production-readiness work landed (Docker/Compose hardening, Jenkins + GitHub Actions, Terraform skeleton, Redis resilient cache, observability metrics, security hardening). Automated backend/web/mobile suites pass and both production Docker images build.

**Final verdict: NOT PRODUCTION READY** — see [`docs/PRODUCTION_READINESS.md`](docs/PRODUCTION_READINESS.md) (backend overall coverage 76.5% &lt; 80%, live cross-platform E2E and Android emulator UI not completed, web lint gate broken).

## Phase 3 status

Application lifecycle (SAVED → … → OFFER/WITHDRAWN) with status transitions, audit logs, idempotency, duplicate prevention, and optimistic concurrency. AI job discovery pipeline (DISCOVER → … → USER_REVIEW) using permitted feeds only — **never auto-submits**. Next.js web app and Expo Android app with auth, protected routes, and test suites.

## Phase 2 status

Resume upload/parsing/embeddings, RAG query, expanded job CRUD, deterministic+semantic matching, and AI resume/cover-letter generation (fact-guarded). Real OpenAI is not called in automated tests.

## Phase 1 status

Foundation, database schema (Flyway + pgvector), Supabase JWT authentication, ownership-enforced APIs, Docker, and automated tests.

## Stack

- Java 21, Spring Boot 3.3, Maven
- PostgreSQL / Supabase + Flyway + pgvector
- Spring Security (OAuth2 resource server / Supabase JWT)
- Next.js (TypeScript) web client
- Expo / React Native (TypeScript) Android client
- Redis (provisioned; health check disabled until caching phase)
- Docker Compose
- Actuator + Prometheus + OpenAPI

## Quick start

```bash
cp .env.example .env
# set SUPABASE_JWT_SECRET (and DB passwords)

docker compose up -d postgres redis
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

API base: `http://localhost:8080/api/v1`  
Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`  
Health: `http://localhost:8080/actuator/health`

### Web

```bash
cd web
cp .env.example .env.local
npm install
npm run dev
```

Open `http://localhost:3000`. Sign in with a Supabase access token (Bearer JWT). No JWT secrets are stored in the client.

### Android (Expo)

```bash
cd mobile
cp .env.example .env
npm install
npm run android
```

Emulator default API URL: `http://10.0.2.2:8080/api/v1`. Tokens use Expo SecureStore.

## Auth

Send Supabase access tokens:

```http
Authorization: Bearer <supabase-jwt>
```

Ownership is derived from JWT `sub`, never from client-supplied user IDs.

Roles: `USER`, `ADMIN` (via `app_metadata.role`, claim `role`, or `ADMIN_EMAILS`).

## Application statuses

`SAVED` → `READY_TO_APPLY` → `USER_REVIEW` → `SUBMITTED` → (`INTERVIEW` | `REJECTED` | `OFFER` | `WITHDRAWN`)

Invalid transitions are rejected. Transition to `SUBMITTED` requires `confirmSubmit=true`. Concurrent creates for the same user/job yield a single active application (unique index + idempotency key).

## Job discovery

`POST /api/v1/discovery/runs` runs:

DISCOVER → NORMALIZE → DEDUPLICATE → ANALYZE → MATCH → RANK → USER_REVIEW

Uses the in-process permitted feed only. Replacing the source must use official/partner APIs — never scrapers, CAPTCHA bypasses, or auth circumvention. The agent never submits applications.

## Tests

```bash
# Backend
cd backend && mvn clean verify

# Web
cd web && npm test

# Android
cd mobile && npm test
```

Backend uses Testcontainers (`pgvector/pgvector:pg16`). On Windows Docker Desktop, set:

`DOCKER_HOST=npipe:////./pipe/dockerDesktopLinuxEngine` and `DOCKER_API_VERSION=1.44`.

## Modules

`auth`, `user`, `resume`, `job`, `matching`, `rag`, `ai`, `application`, `discovery`, `notification`, `common`

## API endpoints (Postman)

There is **one REST API**. Web and Android call the same backend. Use these in Postman.

| Setting | Value |
|---------|--------|
| Base URL | `http://localhost:8080/api/v1` |
| Auth header | `Authorization: Bearer <supabase-jwt>` |
| Content-Type | `application/json` (except resume upload) |
| Optional | `Idempotency-Key: <unique-string>` on create application |
| Optional | `X-Correlation-Id: <uuid>` |

Swagger (dev): `http://localhost:8080/api/v1/swagger-ui.html`

### Auth & profile

| Method | Endpoint | Notes |
|--------|----------|--------|
| GET | `/auth/me` | Current user |
| GET | `/profiles/me` | Own profile |
| PUT | `/profiles/me` | Body: `{"fullName":"...","headline":"..."}` |
| GET | `/profiles/{profileId}` | Own/admin only |

### Resumes

| Method | Endpoint | Notes |
|--------|----------|--------|
| GET | `/resumes` | List |
| POST | `/resumes` | `{"title":"Primary"}` |
| POST | `/resumes/upload` | **multipart**: `file` + optional `title` |
| GET | `/resumes/{resumeId}` | |
| PUT | `/resumes/{resumeId}` | |
| DELETE | `/resumes/{resumeId}` | |
| POST | `/resumes/{resumeId}/reprocess` | |
| GET | `/resumes/{resumeId}/versions` | |
| POST | `/resumes/{resumeId}/versions` | `{"contentText":"..."}` |
| GET | `/resume-versions/{versionId}` | |
| GET | `/resume-versions/{versionId}/sections` | |
| GET | `/resume-versions/{versionId}/chunks` | |
| POST | `/resume-versions/{versionId}/chunks` | `{"chunkIndex":0,"content":"..."}` |
| GET | `/resume-chunks/{chunkId}` | |

### Jobs

| Method | Endpoint | Notes |
|--------|----------|--------|
| GET | `/jobs?title=&company=&location=&employmentType=&source=&page=0&size=20&sortBy=createdAt&sortDir=desc` | Search |
| POST | `/jobs` | `{"title":"...","company":"...","skills":["Java"],"employmentType":"FULL_TIME"}` |
| GET | `/jobs/{jobId}` | |
| PUT | `/jobs/{jobId}` | |
| DELETE | `/jobs/{jobId}` | |

### Discovery

| Method | Endpoint | Notes |
|--------|----------|--------|
| POST | `/discovery/runs` | `{"query":"Java","limit":5,"resumeId":"<optional>"}` |
| GET | `/discovery/runs` | |
| GET | `/discovery/runs/{runId}` | Never auto-submits |

### Matching & RAG

| Method | Endpoint | Notes |
|--------|----------|--------|
| POST | `/matches` | `{"jobId":"...","resumeId":"..."}` |
| GET | `/matches` | |
| GET | `/matches/{matchId}` | |
| POST | `/rag/query` | `{"question":"...","resumeId":"...","includeAnswer":true}` |

### AI generation

| Method | Endpoint | Notes |
|--------|----------|--------|
| POST | `/ai/resumes/customize` | `{"jobId":"...","resumeId":"...","applicationId":null}` |
| POST | `/ai/cover-letters/generate` | Same shape |

### Applications

| Method | Endpoint | Notes |
|--------|----------|--------|
| GET | `/applications` | Tracker |
| POST | `/applications` | `{"jobId":"...","resumeId":"...","notes":"..."}` + optional `Idempotency-Key` |
| GET | `/applications/{applicationId}` | |
| PUT | `/applications/{applicationId}` | Update resume/cover/notes |
| PUT | `/applications/{applicationId}/status` | See status examples below |
| POST | `/applications/{applicationId}/answers` | `{"question":"...","answer":"..."}` |
| POST | `/generated-resumes` | Store generated doc |
| GET | `/generated-resumes/{id}` | |
| POST | `/cover-letters` | |
| GET | `/cover-letters/{id}` | |

Status body examples:

```json
{"status":"READY_TO_APPLY"}
{"status":"USER_REVIEW"}
{"status":"SUBMITTED","confirmSubmit":true,"note":"user approved"}
```

Valid submit flow: `SAVED` → `READY_TO_APPLY` → `USER_REVIEW` → `SUBMITTED` (`confirmSubmit` required).

### Admin & health

| Method | Endpoint | Notes |
|--------|----------|--------|
| GET | `/admin/users` | ADMIN role |
| GET | `http://localhost:8080/actuator/health` | No auth |
| GET | `http://localhost:8080/actuator/health/liveness` | No auth |
| GET | `http://localhost:8080/actuator/health/readiness` | No auth |
| GET | `http://localhost:8080/actuator/metrics` | ADMIN |
| GET | `http://localhost:8080/actuator/prometheus` | ADMIN |

### Frontend pages → APIs

Web UI: `http://localhost:3000`. Android uses the same API (emulator: `http://10.0.2.2:8080/api/v1`).

| Frontend page | Backend calls to exercise |
|---------------|---------------------------|
| Login | `GET /auth/me` (after pasting JWT) |
| Dashboard | `/auth/me`, `/applications`, `/jobs`, `/resumes` |
| Profile | `GET/PUT /profiles/me` |
| Resume | `GET /resumes`, `POST /resumes/upload`, versions/status |
| Jobs | `GET /jobs`, `POST /discovery/runs` |
| Job Details | `GET /jobs/{id}` |
| Match Analysis | `POST /matches`, `GET /matches/{id}` |
| Customized Resume | `POST /ai/resumes/customize`, `GET /generated-resumes/{id}` |
| Cover Letter | `POST /ai/cover-letters/generate`, `GET /cover-letters/{id}` |
| Application Review | `GET /applications/{id}`, `PUT .../status` with `confirmSubmit` |
| Application Tracker | `GET /applications` |
| Analytics | derived from `/applications` (+ jobs) |
| Settings | logout clears token; optional `/profiles/me` |

### Suggested Postman order

1. `GET /auth/me`
2. `PUT /profiles/me`
3. `POST /resumes/upload` → note `resumeId`
4. `POST /jobs` → note `jobId`
5. `POST /discovery/runs`
6. `POST /matches`
7. `POST /rag/query`
8. `POST /ai/resumes/customize` + `POST /ai/cover-letters/generate`
9. `POST /applications` → status transitions → submit with `confirmSubmit:true`
10. `GET /applications` (tracker)

## Security notes

- JWT required for `/api/v1/**` (except health/docs)
- IDOR blocked via ownership checks + Supabase RLS policies
- CORS allow-list via `CORS_ALLOWED_ORIGINS`
- File upload type/size validation on resume upload
- AI prompt-injection and factual-consistency guardrails
- Clients must not embed secrets; configure only public API base URLs
