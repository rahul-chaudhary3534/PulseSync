# PS06 – Synced Listening Rooms (PulseSync)

Full-stack collaborative real-time music listening platform implementing:
- **Phase 1:** Room Management, Roles (`HOST`, `DJ`, `LISTENER`, `ADMIN`), Invitations, Real-time Presence & Host Handover
- **Phase 2:** Server-Authoritative Playback Synchronization, NTP-style Clock Offset Estimation & Drift Correction
- **Phase 3:** Collaborative Music Queue, Searchable Legal Demo Catalog & Auto-Advancement
- **Phase 4:** Majority Vote-to-Skip Consensus (`floor(N/2) + 1`), Frozen Eligibility Snapshots & Delegated Skip Execution

---

## Live Database Inspection

- **In-App DB Explorer:** Open `/database` (click **DB Entries** in the top navigation bar in local dev or when signed in with `ADMIN_BOOTSTRAP_KEY`) to inspect all persisted rows in `rooms`, `members`, `room_invitations`, `tracks`, `queue_items`, `playback_states`, `voting_rounds`, and `votes`.
- **H2 Web Console (`local` profile):** Open `http://localhost:8080/h2-console` with JDBC URL `jdbc:h2:file:./data/listening_rooms`, username `sa`, blank password.
- **Docker PostgreSQL + Adminer:** Run `docker compose up --build` and open **Adminer** at `http://localhost:8081` (`System: PostgreSQL`, `Server: postgres`, `Username: postgres`, `Database: listening_rooms`).

---

## Local Development

### Option 1: Docker Compose (Full Stack + PostgreSQL 16 + Adminer)
```bash
docker compose up --build
```
- Frontend: `http://localhost:3000`
- Backend: `http://localhost:8080`
- Adminer DB UI: `http://localhost:8081`

### Option 2: Persistent Local Dev (`local` profile, no PostgreSQL install needed)
Backend (`synced-listening-rooms/backend`):
```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```
Frontend (`synced-listening-rooms/frontend`):
```bash
npm install
npm run dev
```

---

## Testing & Verification
```bash
# Backend unit + integration tests (15 tests)
mvn -f backend/pom.xml test

# Frontend Vitest suite (12 tests) & TypeScript/Vite build
npm --prefix frontend test
npm --prefix frontend run build
```

---

## Cloud Deployment Ready
- **Backend Container:** `backend/Dockerfile` + `backend/entrypoint.sh` (automatically parses PaaS `DATABASE_URL` and `PORT`).
- **Render Blueprint:** `render.yaml` (Managed PostgreSQL + Docker Web Service + Static Site with SPA rewrites).
- **Vercel / Netlify / Cloudflare:** `frontend/vercel.json`, `frontend/netlify.toml`, and `frontend/public/_redirects` handle SPA fallback rewrites for `/rooms/:id` and `/invite/:token`.
