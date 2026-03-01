# How to Run System Design Daily

Follow these steps in order.

---

## 1. Prerequisites

- **Java 21** (for backend)
- **Node.js 18+** and **npm** (for frontend)
- **PostgreSQL 16+** with the **pgvector** extension (for database)

---

## 2. Set up the database

1. Install and start PostgreSQL.

2. Create a database and user (defaults used by the app):

   ```bash
   # In psql or your SQL client, as a superuser:
   CREATE USER sdd WITH PASSWORD 'sddpass';
   CREATE DATABASE systemdesigndaily OWNER sdd;
   \c systemdesigndaily
   CREATE EXTENSION IF NOT EXISTS vector;
   CREATE EXTENSION IF NOT EXISTS pgcrypto;
   ```

   Or with a single command (replace if you use different user/password):

   ```bash
   createdb systemdesigndaily
   psql -d systemdesigndaily -c "CREATE EXTENSION IF NOT EXISTS vector; CREATE EXTENSION IF NOT EXISTS pgcrypto;"
   ```

3. If your DB URL, user, or password differ, set these when running the backend (Step 4):
   - `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/your_db`
   - `SPRING_DATASOURCE_USERNAME=your_user`
   - `SPRING_DATASOURCE_PASSWORD=your_password`

---

## 3. (Optional) Backend environment variables

Export these in your shell or set them in your IDE before running the backend (Spring Boot reads standard environment variables):

- **JWT_SECRET** – Secret for signing JWTs (min 32 characters). Default: `change-me-in-production-min-32-chars!!`
- **OPENAI_API_KEY** – Required for chat, learning packs, quiz, and embeddings. Leave empty if you only want to run without AI features.

Example (export in terminal or set in IDE):

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/systemdesigndaily
export SPRING_DATASOURCE_USERNAME=sdd
export SPRING_DATASOURCE_PASSWORD=sddpass
export JWT_SECRET=your-secret-at-least-32-characters-long
export OPENAI_API_KEY=sk-...
```

---

## 4. Start the backend

```bash
cd backend
./mvnw spring-boot:run
```

Or with Maven installed:

```bash
cd backend
mvn spring-boot:run
```

- Backend runs at **http://localhost:8080**
- Flyway will run migrations on first start (creates tables including `users` and 2FA columns).
- Wait until you see something like: `Started ... Application in ... seconds`

---

## 5. Install frontend dependencies

In a **new terminal**:

```bash
cd frontend
npm install
```

---

## 6. Start the frontend

```bash
cd frontend
npm run dev
```

- Frontend runs at **http://localhost:3000**
- It will call the backend at **http://localhost:8080** by default.

---

## 7. Open the app

1. In your browser go to **http://localhost:3000**
2. Sign up (Register) with an email and password (min 8 characters).
3. After login you can use Today, Settings, etc.
4. Optional: enable **2FA** under **Settings → Security** and use Google Authenticator (or any TOTP app).

---

## Quick reference

| Step | Command / Action |
|------|------------------|
| 1 | Install Java 21, Node 18+, PostgreSQL 16+ with pgvector |
| 2 | Create DB `systemdesigndaily`, user `sdd` / pass `sddpass`, extensions `vector` + `pgcrypto` |
| 3 | (Optional) Set `backend/.env` for DB, JWT_SECRET, OPENAI_API_KEY |
| 4 | `cd backend` → `./mvnw spring-boot:run` |
| 5 | `cd frontend` → `npm install` |
| 6 | `cd frontend` → `npm run dev` |
| 7 | Open **http://localhost:3000** and register / log in |

---

## Running on a phone (same Wi‑Fi)

1. Find your computer’s local IP (e.g. `192.168.1.5`).
2. In `frontend`, copy `.env.mobile.example` to `.env.local` and set:
   ```env
   NEXT_PUBLIC_API_URL=http://YOUR_COMPUTER_IP:8080
   ```
3. Start backend (it will listen on all interfaces by default; ensure no firewall blocks port 8080).
4. Run frontend with: `npm run dev:mobile`
5. On your phone, open `http://YOUR_COMPUTER_IP:3000`.
