# PS06 – Synced Listening Rooms: Project Architecture

## 1. Overview
**Synced Listening Rooms** is a collaborative real-time music listening web application where multiple users join shared listening rooms and listen to audio tracks in synchronization across browsers and devices.

The codebase is structured as a modular monorepo enabling **four independent developers** to build and test their respective feature slices without modifying shared contracts or each other's modules.

---

## 2. Technology Stack

| Layer | Technology | Version / Notes |
| --- | --- | --- |
| Frontend | React + TypeScript + Vite | React 19, Vite 6, TS 5.7 |
| Styling & Icons | Tailwind CSS + Lucide React | Tailwind CSS v4, lucide-react |
| Routing | React Router | react-router-dom v7 |
| Real-Time Client | STOMP over WebSocket | `@stomp/stompjs` |
| Audio | Native Browser HTML5 Audio / Web Audio API | Owned by Playback Sync |
| Backend | Java 21 + Spring Boot | Spring Boot 3.4.x |
| Real-Time Broker | Spring WebSocket + STOMP | Simple Broker `/topic`, `/queue` |
| Persistence | Spring Data JPA + PostgreSQL | PostgreSQL 16+ runtime; H2 for test profile |
| Security | Spring Security + JJWT (HS256) | Stateless Bearer JWT + STOMP CONNECT auth |
| Build Tool | Maven | Apache Maven 3.9.x |

---

## 3. High-Level Architecture

```
+-----------------------+        REST (HTTP/JSON)       +-----------------------------------+
|  React + Vite Client  | <---------------------------> |  Spring Boot Modular Monolith     |
|                       |                               |                                   |
|  - room-management    |       STOMP / WebSocket       |  - features/room      (Phase 1)   |
|  - playback-sync      | <===========================> |  - features/playback  (Phase 2)   |
|  - collaborative-queue|   /ws  -> /app/* & /topic/*   |  - features/queue     (Phase 3)   |
|  - voting-skip        |                               |  - features/voting    (Phase 4)   |
+-----------------------+                               +-----------------+-----------------+
                                                                          |
                                                                          v
                                                            +---------------------------+
                                                            |       PostgreSQL DB       |
                                                            +---------------------------+
```

---

## 4. Communication Flow

1. **Identity & Session**:
   - Clients obtain a signed JWT via `POST /api/auth/session` (display name + optional admin bootstrap key).
   - Every REST call sends `Authorization: Bearer <token>`.
   - WebSocket STOMP `CONNECT` frames also supply `Authorization: Bearer <token>`, binding the `AuthenticatedUser` principal to the WebSocket session.
2. **REST for State Mutations & Initial Reads**:
   - Creating/joining/closing rooms, generating invitations, modifying roles, managing the queue, and querying room snapshots happen via REST endpoints returning a unified `ApiResponse<T>` envelope.
3. **STOMP WebSocket for Real-Time Synchronization**:
   - Clients subscribe to `/topic/rooms/{roomId}/{channel}` (`members`, `playback`, `queue`, `votes`).
   - All broadcasts use `WebSocketEvent<T>` with monotonically ordered sequence numbers and UTC server timestamps (`Instant.now().toEpochMilli()`).
4. **Presence & Disconnect Resilience**:
   - WebSocket `SessionSubscribeEvent`, `SessionUnsubscribeEvent`, and `SessionDisconnectEvent` are tracked per `(roomId, userId)` session set.
   - A transient socket disconnect marks `connectionStatus = OFFLINE` (after active socket count reaches `0`) **without** removing room membership. Intentional exit occurs only via `POST /api/rooms/{roomId}/leave` (or host removal / room closure).

---

## 5. Role-Based Access Control (RBAC)

| Role | Scope | Permissions |
| --- | --- | --- |
| `HOST` | Room-level | Full room administration: edit settings, assign/remove `DJ`, transfer `HOST`, kick members, close room, control playback, manage queue |
| `DJ` | Room-level | Control playback, manage queue, vote |
| `LISTENER` | Room-level | Listen to playback, view queue, cast skip votes |
| `ADMIN` | Platform-level | Administrative oversight across rooms (can inspect rooms, enforce moderation, close rooms, or manage roles per security policy) |
