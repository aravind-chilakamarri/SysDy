# Launch Readiness: Optimizations & Modifications for World-Scale

A prioritized list of changes a senior engineer would make before a global launch. Ordered by impact and risk.

---

## 1. Security (Critical)

### 1.1 Secrets & configuration
- **JWT_SECRET**  
  - Never ship with default `change-me-in-production-min-32-chars!!`.  
  - Fail fast at startup if `JWT_SECRET` is default or too short in production (e.g. profile `prod`).  
  - Use a secrets manager (AWS Secrets Manager, Vault, GCP Secret Manager) and inject at runtime.
- **Database credentials**  
  - No credentials in repo or default in code. Use env or secrets manager only.
- **OPENAI_API_KEY**  
  - Ensure it’s only in backend env/secrets; never expose to frontend.

### 1.2 HTTP security headers
Add a filter or Spring Security configuration that sets:
- **Strict-Transport-Security (HSTS)** – enforce HTTPS.
- **X-Content-Type-Options: nosniff**
- **X-Frame-Options: DENY** (or SAMEORIGIN if you need embedding).
- **Content-Security-Policy** – restrict script/style origins (frontend and API).
- **Referrer-Policy: strict-origin-when-cross-origin**

### 1.3 CORS
- Configure CORS explicitly in the backend (allowed origins, methods, headers).  
- In production allow only your real frontend origin(s), e.g. `https://app.yourdomain.com`.  
- Do not use `*` for credentials or sensitive APIs.

### 1.4 Rate limiting
- Add rate limiting for:
  - **Auth:** login, register, 2FA verify (e.g. 5–10 req/min per IP or per identifier).
  - **Public APIs:** e.g. article list, today (per IP or per user).
- Use Bucket4j, Resilience4j, or a gateway (Kong, Nginx) in front of the app.  
- Return 429 with Retry-After and a stable error code so the frontend can show “Too many attempts”.

### 1.5 Auth hardening
- **2FA:** Add one-time recovery codes at setup; store hashed; allow login when user has no device.
- **Login:** After N failed attempts, temporary lockout or CAPTCHA (per email or IP).
- **JWT:** Use short-lived access tokens (e.g. 15–60 min) and refresh tokens (httpOnly cookie or separate endpoint) for production.
- **Logout:** Invalidate refresh token; optional token blocklist for access token if you keep them short.

### 1.6 Actuator & Swagger
- **Actuator:** In production, expose only `health` (and optionally `health/liveness`, `health/readiness`). Restrict `/actuator/**` to internal network or disable.
- **Swagger/OpenAPI:** Disable or protect behind auth and only enable in non-production (or behind feature flag).

---

## 2. Reliability & observability (Critical)

### 2.1 Structured logging
- Use structured logs (JSON) with consistent fields: `timestamp`, `level`, `message`, `traceId`, `userId`, `path`, `errorCode`.
- Add a request filter that sets a **trace/correlation ID** (e.g. from `X-Request-Id` or generate one) and put it in MDC so every log line includes it.
- Avoid logging full request/response bodies or tokens; log only safe identifiers and status.

### 2.2 Metrics
- Expose metrics (e.g. Micrometer) for:
  - Request count/latency by path and status.
  - Auth: login success/failure, 2FA success/failure.
  - External calls: OpenAI latency and errors.
  - DB: connection pool usage, query latency (if available).
- Ship metrics to a monitoring system (Prometheus, Datadog, etc.) and set basic alerts (error rate, latency p99, DB pool).

### 2.3 Health checks
- **Liveness:** “Is the process up?” (e.g. `/actuator/health/liveness`).
- **Readiness:** “Can we take traffic?” – include DB connectivity and, if critical, OpenAI (or mark as degraded). Use for k8s/orchestrator readiness probes.
- **Startup:** Use `/actuator/health/startup` if you have slow startup (e.g. Flyway + large DB).

### 2.4 Error handling
- **GlobalExceptionHandler:** Do not return stack traces or internal messages to the client in production. Return a generic “Internal server error” and a stable `errorCode` (e.g. `INTERNAL_ERROR`). Log full exception server-side with trace ID.
- **ApiError:** Consider adding `errorCode` (string) for clients to handle consistently; keep `message` user-friendly.

### 2.5 Idempotency & retries
- For critical mutations (e.g. 2FA verify-setup, payment-like flows), consider idempotency keys so duplicate submissions don’t double-apply.
- Keep retries with backoff for external APIs (you already have this for OpenAI); add timeouts and circuit breakers (Resilience4j) so one failing dependency doesn’t bring down the app.

---

## 3. Performance & scalability (High)

### 3.1 Database
- **Connection pool:** Set HikariCP size (e.g. `spring.datasource.hikari.maximum-pool-size`) based on load; avoid default that’s too small under traffic.
- **Indexes:** Ensure indexes on: `users.email`, `articles` (e.g. status + created_at), `user_reads(user_id, article_id)`, and any hot query paths (e.g. today’s article, chat by thread).
- **Read replicas:** For read-heavy paths (article list, today, chat history), consider read replicas and route read-only queries there.
- **N+1:** Review JPA usage (Chat, Articles, User reads) and add `@EntityGraph` or DTO projections to avoid N+1 in list endpoints.

### 3.2 Caching
- **Application cache:** Cache “today’s article” and possibly article list (invalidate on refresh/ingestion). Use Caffeine or Redis.
- **HTTP cache:** Set `Cache-Control` for static assets and for GET endpoints that are safe to cache (e.g. public article list with short TTL).
- **Session/token:** If you introduce refresh tokens, consider storing them in Redis for fast revocation.

### 3.3 Async & background jobs
- Move heavy work off the request thread: ingestion, learning pack generation, quiz generation, embeddings. Use a job queue (SQS, RabbitMQ, Redis Queue) and worker processes, or Spring `@Async` with a bounded executor.
- Expose “processing” state (e.g. article status) so the frontend can poll or use SSE instead of long HTTP timeouts.

### 3.4 API design
- **Pagination:** All list endpoints (articles, chat history, etc.) should be paginated (cursor or offset) with a max page size to avoid large responses.
- **Field selection:** Optional `?fields=` or sparse fieldsets for large DTOs to reduce payload size and DB work.
- **Compression:** Enable gzip (or Brotli) for API and static assets (often default in gateway or app server).

---

## 4. Frontend & UX (High)

### 4.1 Security (frontend)
- **CSP:** Set Content-Security-Policy (via headers or meta) to restrict script/style sources and inline scripts.
- **Subresource integrity:** For any third-party scripts, use SRI hashes.
- **Sensitive data:** Don’t store tokens in localStorage if you can use httpOnly cookies for refresh; minimize what’s in localStorage.

### 4.2 Resilience
- **Offline / network errors:** Detect offline and failed requests; show a clear “You’re offline” or “Something went wrong” with retry.
- **Timeouts:** Set timeouts on fetch and show a friendly message instead of hanging.
- **Retry:** For 5xx and 429, retry with backoff (and optional “Retry” button) for idempotent operations.

### 4.3 Accessibility & i18n
- **a11y:** Labels, focus management, keyboard navigation, and ARIA where needed (e.g. 2FA code input, modals).
- **i18n:** If launching globally, use a single locale/language strategy (e.g. next-intl or react-i18next) and translate at least critical flows: login, 2FA, errors, and key product strings.

### 4.4 Performance (frontend)
- **Bundle:** Code-split by route; lazy-load heavy components (e.g. Mermaid, chart libs). Monitor bundle size.
- **Images:** Use Next.js Image; optimize and serve from CDN with modern formats (WebP/AVIF).
- **Core Web Vitals:** Measure LCP, FID/INP, CLS; fix obvious regressions (e.g. large images, layout shifts).

### 4.5 Error and loading states
- Every async action (login, 2FA, save, submit) should have clear loading and error states; avoid generic “Something went wrong” when you can show a specific message (e.g. “Invalid code” vs “Session expired”).

---

## 5. DevOps & deployment (High)

### 5.1 Environment discipline
- **Profiles:** Use Spring profiles (`local`, `staging`, `prod`). Production: no default secrets, strict CORS, actuator limited, no Swagger.
- **Frontend:** `NEXT_PUBLIC_*` only for non-sensitive config (e.g. API base URL); build once per environment if needed.

### 5.2 CI/CD
- **Build:** CI runs tests and build on every PR; block merge on failure.
- **Tests:** Unit tests for auth, 2FA, and critical services; integration tests for main API flows (login, 2FA, today, chat).
- **Deploy:** Deploy via pipeline (e.g. GitHub Actions → build image → push to registry → deploy to k8s/ECS/App Engine). No production credentials in CI; use secret injection.

### 5.3 Infrastructure
- **Containers:** Run backend and frontend in containers (Dockerfile); multi-stage builds to keep images small.
- **Orchestration:** Use Kubernetes or a managed app platform (ECS, Cloud Run, App Engine) with health checks, resource limits, and rolling updates.
- **DB:** Managed PostgreSQL (RDS, Cloud SQL) with backups, PITR, and minor version upgrades.
- **CDN:** Serve static assets and optionally cache public API responses at the edge.

### 5.4 Feature flags
- Use feature flags (LaunchDarkly, Unleash, or a simple DB-backed flag) for risky or gradual rollouts (e.g. new 2FA flow, new pricing). Allows quick disable without redeploy.

---

## 6. Legal & compliance (High for broad launch)

### 6.1 Privacy & terms
- **Privacy policy:** Describe what data you collect (email, usage, IP), how long you keep it, and who it’s shared with (e.g. OpenAI for processing). Link from signup and footer.
- **Terms of service:** Acceptable use, liability, governing law. Require acceptance at signup.
- **Cookie/consent:** If you use non-essential cookies or track for analytics, add a consent banner and respect choices (e.g. no tracking until consent).

### 6.2 Data handling
- **GDPR-style:** If you have EU users: data export (download my data), account deletion, and a clear legal basis (e.g. contract, consent). Document retention and deletion in code (e.g. “delete user” cascades to reads, chat, etc.).
- **Minimize:** Only collect and retain what you need; avoid logging PII beyond identifiers.

---

## 7. Cost & efficiency (Medium)

### 7.1 External APIs
- **OpenAI:** Cache LLM responses where safe (e.g. learning packs, quiz) to avoid duplicate calls; use smaller/faster models where quality allows; set usage alerts and limits per env.
- **Rate limiting:** Protect your own API so abuse doesn’t drive unnecessary DB or LLM cost.

### 7.2 Database
- **Queries:** Review slow-query log; add indexes and avoid full scans. Use connection pooling and avoid holding connections during long external calls.
- **Storage:** Define retention (e.g. chat history, logs) and archive or delete old data.

### 7.3 Frontend
- **Caching:** Cache static assets and API responses (with TTL) to reduce repeat traffic and improve perceived performance.

---

## 8. Quick wins (Do first)

1. **Fail startup if JWT_SECRET is default in prod** (or missing).
2. **Add security headers** (HSTS, X-Content-Type-Options, X-Frame-Options, CSP baseline).
3. **Configure CORS** to your real frontend origin(s) only.
4. **Rate limit auth endpoints** (login, register, 2FA verify).
5. **Restrict actuator** in prod to health only; protect or disable Swagger in prod.
6. **Add request ID (trace ID)** and use it in logs and error responses.
7. **Paginate** at least articles and chat history.
8. **Health checks:** liveness + readiness with DB check.
9. **Structured JSON logging** and one place that logs exceptions with trace ID (no stack to client).
10. **2FA recovery codes** and document how to recover account.

---

## Summary table

| Area           | Priority  | Examples                                              |
|----------------|-----------|--------------------------------------------------------|
| Security       | Critical  | Secrets, headers, CORS, rate limit, auth hardening    |
| Observability  | Critical  | Logging, metrics, health, error handling             |
| Performance    | High      | DB pool/indexes, caching, async jobs, pagination      |
| Frontend       | High      | CSP, a11y, i18n, errors, bundle size                  |
| DevOps         | High      | CI/CD, containers, profiles, feature flags           |
| Legal/compliance | High    | Privacy, terms, consent, data export/deletion         |
| Cost           | Medium    | Caching, limits, retention                            |

Implementing the **Critical** and **Quick wins** first will get you to a solid, launch-ready baseline; then layer in **High** and **Medium** based on timeline and team size.
