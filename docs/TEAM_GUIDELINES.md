# Team Collaboration Guidelines

## 1. Module Isolation Rules
1. Developers MUST implement feature code only within their assigned `frontend/src/features/<feature>/` and `backend/src/main/java/com/listeningroom/features/<feature>/` directories.
2. Never modify another developer's feature directory.
3. Never import internal components, services, or repositories from another feature module directly.
4. Cross-feature communication must go through documented REST APIs, STOMP WebSocket topics, or approved shared interfaces/contracts.

## 2. Shared Code & Contracts
- `frontend/src/shared/`, `frontend/src/layouts/`, `frontend/src/routes/` and `backend/src/main/java/com/listeningroom/shared/` are owned by the Team Lead.
- Any required change to shared DTOs, database contracts, security rules, or routing must be documented in `docs/*_INTEGRATION_NOTES.md` and approved via Pull Request.

## 3. Git Workflow
- Create feature work on your assigned branch (`feat/room-management`, `feat/playback-sync`, `feat/collaborative-queue`, `feat/voting-skip`).
- Never push directly to `main`.
- Submit changes via Pull Request with passing unit/integration tests and a green frontend build.
- Never commit `.env` files, credentials, or local secrets.
