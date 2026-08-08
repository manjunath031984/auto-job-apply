# Production Readiness Report — Auto Job Apply

**Date:** 2026-08-08  
**Phase:** 4 — Production readiness and release validation  
**Final status:** **NOT PRODUCTION READY**

This report does not hide gaps. Critical automated suites pass, but coverage targets, live cross-platform E2E, and several operational items remain incomplete.

---

## Executive verdict

| Gate | Result |
|------|--------|
| Backend `mvn clean verify` | PASS |
| Backend JaCoCo overall line coverage (≥80% target) | **FAIL** — **76.5%** (gate enforced at 75%) |
| Web `npm test` | PASS (24 tests; scoped lines ~86%) |
| Web `npm run lint` | **FAIL / blocked** — Next.js 16 ESLint config issue |
| Web `npm run build` | PASS (verified in Phase 3; CI builds it) |
| Android `npm test` | PASS (20 tests; scoped lines ~71%) |
| Android emulator UI / device E2E | **NOT RUN** in this environment |
| Docker API image build | PASS (`aja-api:phase4`) |
| Docker web image build | PASS (`aja-web:phase4`) |
| Compose smoke (full stack) | **NOT RUN** end-to-end here |
| Live Web→Android same-account E2E | **NOT AUTOMATED / NOT RUN** |
| Unresolved HIGH/CRITICAL security in code review | None found hardcoded; residual risks listed below |

**Why not PRODUCTION READY**

1. Overall backend line coverage **76.5% < 80%** target (branch ~48%).
2. Full cross-platform E2E (web workflow → Android same account) was not executed against a live stack.
3. Android emulator/device UI automation was not executed.
4. Web lint quality gate is broken on current Next tooling.
5. Job discovery still uses an in-process **permitted curated feed** (intentional safety), not a production partner API.
6. Full compose smoke + container vulnerability scan were not completed in this validation pass.

---

## Architecture

Modular Spring Boot 3.3 monolith (`backend/`) with modules: `auth`, `user`, `resume`, `job`, `matching`, `rag`, `ai`, `application`, `discovery`, `notification`, `common`.

Clients:

- `web/` — Next.js App Router + TypeScript
- `mobile/` — Expo Router + React Native (Android-first)

API base: `/api/v1`  
Infra: Docker Compose, Jenkinsfile, GitHub Actions, Terraform skeleton under `infra/terraform/`.

```text
Clients (Web / Android)
    │  Bearer Supabase JWT
    ▼
Spring Boot API  ── PostgreSQL+pgvector (Flyway+RLS)
    │            ── Redis (cache + graceful local fallback)
    │            ── Supabase Storage (prod-required)
    │            ── OpenAI (optional; fail-fast if enabled without key)
    ▼
Actuator (health public; metrics/prometheus ADMIN)
```

---

## Database

- Flyway migrations `V1`–`V5` (foundation, RLS, app role, Phase 2 enrichment, Phase 3 applications/discovery).
- Ownership columns + RLS policies for user-owned tables.
- Unique active application per `(user_id, job_id)`; idempotency unique index.
- Optimistic locking via `applications.version`.

---

## Authentication

- Supabase HS256 JWT resource server.
- Ownership from JWT `sub` only.
- Roles: `USER` / `ADMIN` (`app_metadata.role`, claim, or `ADMIN_EMAILS`).
- Prod validator requires `SUPABASE_JWT_SECRET`.

---

## Authorization & RLS

- Service-layer `requireSelfOrAdmin` + repository ownership filters.
- Postgres RLS policies (select/insert/update/delete own rows).
- IDOR tests: `OwnershipIdorIT`, `VectorIsolationIT`.
- Admin-only actuator metrics/info/prometheus.

---

## RAG & AI

- Embeddings + similarity search scoped by `user_id`.
- Prompt-injection sanitization + factual consistency guardrails.
- Metrics: `aja.rag.*`, `aja.ai.*`.
- Tests use stub AI (`app.openai.enabled=false`); no live OpenAI in CI.
- Prod: OpenAI key required when enabled; storage URL + service role required.

---

## Application workflow

Statuses: `SAVED` → `READY_TO_APPLY` → `USER_REVIEW` → `SUBMITTED` → (`INTERVIEW`|`REJECTED`|`OFFER`|`WITHDRAWN`).

- Invalid transitions rejected.
- Submit requires `confirmSubmit=true` (never auto-submit).
- Idempotency + concurrency-safe create (unique index + `REQUIRES_NEW` writer).
- Discovery pipeline ends in user review; curated permitted feed only.

---

## Web

Pages: Login, Dashboard, Profile, Resume, Jobs, Job Details, Match Analysis, Customized Resume, Cover Letter, Application Review/Tracker, Analytics, Settings.

- Cookie-primary JWT (legacy localStorage migrated then cleared).
- Middleware + client protected routes.
- Tests: unit/component/API/a11y-oriented; Playwright smoke + responsive specs (skip if server down).
- **Lint gate currently broken** on Next 16 ESLint flat-config integration.

---

## Android

Expo Router screens covering the required workflow; SecureStore for tokens; document picker upload; 401 → login; explicit submit confirmation.

- Jest suites include journeys checklist, token expiry, file upload, error/retry.
- **Device/emulator UI automation not executed** in this pass.

---

## Testing summary (executed)

| Suite | Result |
|-------|--------|
| Backend unit + IT (`mvn clean verify`) | PASS (~64 tests including Phase 4 additions) |
| Web Vitest | PASS 24/24 |
| Mobile Jest | PASS 20/20 |
| Playwright critical/responsive | Present; skip without running Next server |
| Live compose smoke | Not completed here |
| Cross-platform same-account E2E | Not completed here |

---

## Security

**Fixed / hardened in Phase 4**

- Actuator: only health/liveness/readiness public; metrics/prometheus require `ADMIN`.
- Swagger disabled in `prod` profile.
- Fail-fast OpenAI key when enabled; prod storage must be configured (no silent local fallback in prod).
- JWT not written to web `localStorage` going forward.
- CORS allow-list via env.
- Rate limiting retained.
- No hardcoded production secrets found in source (`TODO`/`FIXME`/fake OpenAI placeholders removed from clients).

**Residual risks (documented, not ignored)**

- Browser cookies holding JWTs remain XSS-accessible without an HttpOnly BFF.
- Curated discovery feed is not a production job-board integration.
- Prometheus scrape auth requires ADMIN JWT (operators typically want network ACL + scrape token; document for ops).
- Mobile still depends on correctly set `EXPO_PUBLIC_API_BASE_URL` (public URL only — no secrets).

IDOR isolation verified for REST/RAG paths in automated tests. Storage/DB isolation relies on ownership + RLS; live multi-tenant storage ACL depends on Supabase bucket policies in the target project.

---

## Docker

- `docker-compose.yml` (prod-oriented): required `POSTGRES_PASSWORD`, API healthcheck, web service, restart policies.
- `docker-compose.dev.yml` for local overrides (`SPRING_PROFILES_ACTIVE=dev`).
- Multi-stage `backend/Dockerfile` (non-root, healthcheck, graceful JVM flags) — **image build verified** (`aja-api:phase4`).
- `web/Dockerfile` (standalone Next) — **image build verified** (`aja-web:phase4`).
- Smoke scripts: `scripts/smoke-test.sh`, `scripts/smoke-test.ps1`.

---

## Jenkins & CI/CD

Pipeline stages (Jenkinsfile + `.github/workflows/ci.yml`):

Checkout → Build → Unit Tests → Integration Tests → Security Scan → Web Tests → Android Tests → Docker Build → Container Scan → Smoke Tests → Deployment

- Deployment only when `DEPLOY=true`.
- Critical test failures fail the pipeline.
- Security/container scans use Trivy when available, with grep/dependency fallbacks.

---

## Terraform

`infra/terraform/` AWS-oriented skeleton: secrets manager placeholders, networking notes, ALB HTTPS listener stub, ElastiCache/RDS guidance. **Not applied** to a live account in this phase — treat as starting IaC, not a completed environment.

---

## Redis

- `ResilientCacheService`: Redis primary, in-memory TTL fallback.
- Job detail GET uses cache; metrics for hit/miss/fallback/redis failures.
- Redis health does **not** block readiness (by design for graceful fallback).
- Unit tests cover hit/miss/expiration/fallback without Redis.
- Full Redis Testcontainers IT not added (Redis auto-config excluded from default test profile).

---

## Monitoring / observability

- Structured JSON logging in `prod` (Logstash encoder) with correlation IDs.
- Micrometer + Prometheus registry; custom `aja.*` metrics (API latency, RAG, AI, applications, cache, Redis).
- Never log passwords/JWTs/API keys/resume bodies in application metrics paths (payloads hashed/keyed by id only in cache logs).

---

## Deployment guidance

1. Set secrets via env/secret store (never commit `.env`).
2. `SPRING_PROFILES_ACTIVE=prod`.
3. Terminate TLS at load balancer; `server.forward-headers-strategy=framework` enabled.
4. Graceful shutdown: `server.shutdown=graceful`.
5. Probe `/actuator/health/liveness` and `/actuator/health/readiness`.
6. Scrape `/actuator/prometheus` with ADMIN credentials or network policy.

---

## Coverage

| Area | Measured | Target | Gate |
|------|----------|--------|------|
| Backend overall lines | **76.5%** | ≥80% | Enforced ≥75% |
| Backend branches | ~48% | ≥ meaningful | Not gated |
| Web (scoped exercised files) | lines ~86% | floors 70% | PASS |
| Mobile (scoped) | lines ~71% | floors 60% | PASS |

Critical workflow/security packages are covered by dedicated ITs (applications, IDOR, discovery, RAG isolation, actuator auth). Overall 80% backend target is **not met**.

---

## Known limitations

1. Backend overall coverage below 80%.
2. No live Web↔Android same-account E2E in CI.
3. No Android emulator UI run in this validation.
4. Discovery partner API not wired (curated permitted feed only).
5. Notification delivery is audit-backed stub (no email/push provider).
6. Web ESLint/`next lint` currently broken.
7. Terraform not provisioned to a real environment.
8. Redis Testcontainers IT absent; fallback unit-tested only.
9. Full compose smoke + Trivy container scan not completed here.

---

## Quality gate commands

```bash
# Backend
cd backend && mvn clean verify

# Web
cd web && npm ci && npm test && npm run build
# npm run lint  # currently blocked by Next 16 ESLint config

# Android
cd mobile && npm test

# Docker API
docker build -t aja-api:phase4 ./backend

# Local stack
cp .env.example .env   # fill secrets
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build
```

---

## Final status

# NOT PRODUCTION READY

Re-evaluate for **PRODUCTION READY** only after:

1. Backend overall line coverage ≥ 80% with meaningful tests (not inflation).
2. Live compose smoke + container scan pass in CI.
3. Automated cross-platform E2E (same JWT/account) pass.
4. Android emulator critical journey pass.
5. Web lint gate restored.
6. Production job-source integration (official API) behind config, still never auto-submitting.
