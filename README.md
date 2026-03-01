# System Design Daily

**Master system design, one article at a time.** A full-stack learning platform that curates articles, generates AI-powered learning packs and quizzes, supports article chat with RAG, and includes spaced-repetition flashcards—with optional two-factor authentication (Google Authenticator / TOTP).

**Author:** [Aravind Chilakamarri](https://github.com/aravind-chilakamarri)

---

## Table of contents

- [Tech stack](#tech-stack)
- [High-level design (HLD)](#high-level-design-hld)
- [Low-level design (LLD)](#low-level-design-lld)
- [How to run](#how-to-run)
- [Application walkthrough](#application-walkthrough)
- [Project structure](#project-structure)
- [Docs](#docs)

---

## Tech stack

| Layer        | Technology |
|-------------|------------|
| **Frontend** | Next.js 14 (App Router), React 18, TypeScript, Tailwind CSS, Zustand |
| **Backend**  | Spring Boot 3.2, Java 21, Spring Security, JWT |
| **Database** | PostgreSQL 16+, pgvector (embeddings), Flyway (migrations) |
| **AI/LLM**   | OpenAI API (GPT-4, embeddings); optional other providers |
| **2FA**      | TOTP (Google Authenticator–compatible), java-otp, Commons Codec |

---

## High-level design (HLD)

### System context

```
                    ┌─────────────────────────────────────────────────────────┐
                    │                      Users (browser / PWA)                │
                    └─────────────────────────────────────────────────────────┘
                                                    │
                                                    │ HTTPS
                                                    ▼
                    ┌─────────────────────────────────────────────────────────┐
                    │              Next.js frontend (port 3000)                 │
                    │   • App Router, SSR/CSR, API client, auth store (Zustand)  │
                    └─────────────────────────────────────────────────────────┘
                                                    │
                                                    │ REST (JSON), JWT
                                                    ▼
                    ┌─────────────────────────────────────────────────────────┐
                    │            Spring Boot API (port 8080)                     │
                    │   • Auth (JWT, 2FA/TOTP) • Articles • Chat • Quiz • Ops  │
                    └─────────────────────────────────────────────────────────┘
                         │                    │                    │
                         │                    │                    │
              ┌──────────▼──────────┐  ┌──────▼──────┐  ┌──────────▼──────────┐
              │   PostgreSQL        │  │  OpenAI     │  │  Cron / background   │
              │   • Users, reads    │  │  • Chat      │  │  • Daily selection   │
              │   • Articles, chunks│  │  • Embeddings│  │  • Ingestion         │
              │   • Learning packs  │  │  • Learning  │  │  • Pipeline (packs,  │
              │   • Chat, quiz,      │  │    packs,    │  │    terms, quiz)      │
              │     flashcards      │  │    quiz      │  │                      │
              │   • pgvector        │  └─────────────┘  └──────────────────────┘
              └─────────────────────┘
```

### Core data flow

1. **Ingestion:** RSS/configured sources → fetch articles → store in DB → chunk → embed (OpenAI) → store in `article_chunks` (pgvector).
2. **Daily selection:** Cron picks “today’s article”; frontend requests it via `/daily` (or equivalent).
3. **Learning:** For an article, backend can generate learning pack (LLM), glossary terms, quiz; optionally run verification loop.
4. **User actions:** User reads article (mark read), starts chat (RAG over chunks + optional knowledge base), takes quiz, reviews flashcards (spaced repetition).
5. **Auth:** Register/login (JWT); optional 2FA setup (TOTP secret + QR) and login step (6-digit code).

### Security (HLD)

- **Auth:** Stateless JWT (access token); optional TOTP for second factor. Login can return a short-lived “2FA pending” token when 2FA is enabled; frontend exchanges it + code for full token.
- **API:** All non-auth endpoints require `Authorization: Bearer <token>`. CORS and security headers should be configured for production (see [LAUNCH_READINESS.md](LAUNCH_READINESS.md)).

---

## Low-level design (LLD)

### Backend modules and APIs

| Area   | Controllers / entrypoints | Main services |
|--------|---------------------------|----------------|
| **Auth** | `AuthController` (`/auth`) | `AuthService` (register, login, JWT, TOTP setup/verify/disable) |
| **Articles** | `ArticleController` (`/articles`) | `ArticleService` |
| **Daily** | `DailyController` (`/daily`) | `DailySelectionService` |
| **Chat** | `ChatController` (`/chat/...`) | `ChatService` (threads, messages, RAG) |
| **Quiz** | `QuizController` (`/articles/{id}/quiz`) | `QuizService` |
| **Terms** | `TermController` (`/articles/{id}/terms`, `/terms/{id}`) | `TermExplorerService` |
| **Flashcards** | `FlashcardController` (`/flashcards`) | `FlashcardService` (SM-2–style) |
| **Ops** | `OpsController` (`/ops`) | Ingestion, pipeline, process-pending |

**Auth API (summary):**

- `POST /auth/register` – register (email, password) → JWT.
- `POST /auth/login` – login (email, password, optional `totpCode`) → JWT or `requires_totp` + temp token.
- `POST /auth/2fa/verify` – exchange temp token + 6-digit code → JWT.
- `GET /auth/me` – current user (requires JWT).
- `GET /auth/2fa/status` – whether 2FA is enabled.
- `POST /auth/2fa/setup` – start 2FA setup → `secret` + `qr_code_url`.
- `POST /auth/2fa/verify-setup` – submit 6-digit code → enable 2FA (204).
- `POST /auth/2fa/disable` – disable 2FA (204).

### Database schema (conceptual)

- **sources** – RSS/source config.
- **articles** – metadata, status (NEW → PROCESSED, etc.), canonical_url.
- **article_chunks** – text chunks + `embedding` (vector 1536) for RAG.
- **learning_packs** – JSONB per article (from LLM).
- **validation_reports** – scores and issues per article (verification).
- **glossary_terms** – terms; **term_mentions** – link terms to articles.
- **users** – id, email, password_hash, totp_secret, totp_enabled.
- **user_reads** – (user_id, article_id) with status/read_at.
- **quizzes** – quiz_json per article; **quiz_attempts** – user attempts.
- **flashcards** – user/article, card_json, ease, interval_days, due_at (SM-2).
- **chat_threads** – user + article; **chat_messages** – role, content, citations_json.

Migrations: `backend/src/main/resources/db/migration/` (V1 init, V2 2FA columns).

### Frontend structure

- **App Router:** `app/page.tsx` (redirect), `app/login`, `app/register`, `app/today`, `app/article/[id]`, `app/library`, `app/flashcards`, `app/settings`.
- **State:** Zustand auth store (`lib/auth.ts`); optional app store (`lib/store.ts`).
- **API:** Central client in `lib/api.ts` (auth, articles, daily, chat, quiz, terms, flashcards, ops).
- **2FA:** Login page shows password step then TOTP step when backend returns `requires_totp`; Settings has Security section (setup QR + secret, verify code, disable).

### Key flows (LLD)

- **Login with 2FA:**  
  `POST /auth/login` (email, password) → 200 + `requires_totp: true` + temp token → frontend shows 6-digit input → `POST /auth/2fa/verify` (Bearer temp token, body `{ code }`) → 200 + access_token → store token, redirect.

- **2FA setup:**  
  `POST /auth/2fa/setup` → 200 + `secret` + `qr_code_url` → user scans QR / enters secret → user enters current TOTP code → `POST /auth/2fa/verify-setup` (`{ code }`) → 204 → 2FA enabled.

- **Chat (RAG):**  
  Create thread → send message → backend retrieves relevant chunks (vector similarity), optionally includes “knowledge base” (read articles), builds prompt → LLM → response with citations stored and returned.

---

## How to run

### Prerequisites

- **Java 21** (backend)
- **Node.js 18+** and **npm** (frontend)
- **PostgreSQL 16+** with **pgvector** extension

### 1. Database setup

```bash
# Create DB and user (defaults)
CREATE USER sdd WITH PASSWORD 'sddpass';
CREATE DATABASE systemdesigndaily OWNER sdd;
\c systemdesigndaily
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

Or:

```bash
createdb systemdesigndaily
psql -d systemdesigndaily -c "CREATE EXTENSION IF NOT EXISTS vector; CREATE EXTENSION IF NOT EXISTS pgcrypto;"
```

Override via env if needed: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`.

### 2. Backend

```bash
cd backend
./mvnw spring-boot:run
```

- API: **http://localhost:8080**
- Set `JWT_SECRET` (min 32 chars) and `OPENAI_API_KEY` for full features (see [RUN.md](RUN.md)).

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```

- App: **http://localhost:3000** (uses backend at `http://localhost:8080` by default).

### 4. Use the app

1. Open **http://localhost:3000**
2. **Register** (email, password)
3. **Log in**; optionally enable **2FA** under **Settings → Security** (scan QR with Google Authenticator or any TOTP app)
4. Use **Today**, **Library**, **Article** (read, chat, quiz), **Flashcards**, **Settings**

### Mobile (same Wi‑Fi)

- Copy `frontend/.env.mobile.example` to `frontend/.env.local`, set `NEXT_PUBLIC_API_URL=http://YOUR_IP:8080`
- Run `npm run dev:mobile` in `frontend`; open `http://YOUR_IP:3000` on the device.

Detailed steps and env vars: **[RUN.md](RUN.md)**.

---

## Application walkthrough

1. **Landing / auth**  
   Root redirects to login or app. **Register** creates an account; **Login** returns a JWT (or, if 2FA is on, a temp token and a second screen for the 6-digit code).

2. **Today**  
   Shows the current “daily” article. From here you can open the article or go to Library/Flashcards/Settings.

3. **Article**  
   Read the article; mark as read. Open **Chat** to ask questions (RAG over article chunks ± knowledge base). Take the **Quiz** (MCQ/short-answer) and see score. **Terms** and learning pack content are available where implemented in the UI.

4. **Library**  
   List of articles (e.g. read/unread). Click through to the same article experience.

5. **Flashcards**  
   Spaced-repetition cards derived from articles. Review due cards; answers update ease and next due date (SM-2–style).

6. **Settings**  
   Account info; **Security** for 2FA (enable with QR + code, or disable). Optional **Data** actions (e.g. refresh articles, process pending) if exposed.

7. **2FA**  
   In Settings, “Enable 2FA” → scan QR (or enter secret) → enter current 6-digit code → 2FA enabled. Next login: password → then 6-digit code from the same app.

---

## Project structure

```
SysDy/
├── README.md                 # This file (HLD, LLD, how-to, walkthrough)
├── RUN.md                    # Step-by-step run instructions
├── LAUNCH_READINESS.md       # Production checklist (security, observability, etc.)
├── backend/
│   ├── src/main/java/.../   # Controllers, services, config, entity, dto, repository
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration/    # V1__init.sql, V2__add_totp_to_users.sql
│   └── pom.xml
└── frontend/
    ├── app/                  # Next.js App Router (pages, layout)
    ├── components/
    ├── lib/                  # api.ts, auth.ts, store
    └── package.json
```

---

## Docs

- **[RUN.md](RUN.md)** – Detailed run steps and env vars.
- **[LAUNCH_READINESS.md](LAUNCH_READINESS.md)** – Security, observability, performance, and launch checklist.

---

## License

See [LICENSE](LICENSE) in the repository (add a license file if needed).
