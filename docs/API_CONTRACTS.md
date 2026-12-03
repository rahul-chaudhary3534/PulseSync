# REST API Contracts

All endpoints return the standardized `ApiResponse<T>` envelope:

```json
{
  "success": true,
  "message": "Human-readable status",
  "data": {},
  "timestamp": "2026-12-03T10:30:00Z",
  "error": null
}
```

Errors return `success: false` with `error: { "code": "ERROR_CODE", "details": { ... } }`.

---

## 0. Session / Identity (`/api/auth`)

### `POST /api/auth/session`
- **Purpose:** Issue a signed JWT for the client session.
- **Auth:** Public.
- **Request:** `{ "displayName": "Alex", "adminKey": "optional-key" }`
- **Response (`200 OK`):** `{ "token": "jwt...", "userId": "uuid", "displayName": "Alex", "globalRole": "USER|ADMIN" }`

### `GET /api/auth/me`
- **Purpose:** Validate current token and return authenticated identity.
- **Auth:** Authenticated (`Bearer JWT`).

---

## 1. Room Management (`/api/rooms` & `/api/rooms/{roomId}/members`) — *Owner: Member 1*

### `GET /api/rooms`
- **Purpose:** List public `ACTIVE` rooms (plus optionally rooms the current user is a member of via `?scope=public|joined|all`).
- **Auth:** Authenticated.
- **Response (`200 OK`):** List of `RoomResponse`.

### `POST /api/rooms`
- **Purpose:** Create a new listening room and register the creator as `HOST`.
- **Auth:** Authenticated.
- **Request:**
  ```json
  {
    "name": "Late Night Synthwave",
    "description": "Chill retro beats",
    "visibility": "PUBLIC",
    "maxMembers": 25
  }
  ```
- **Response (`201 Created`):** `RoomResponse` containing `id`, `roomCode`, `name`, `visibility`, `status`, `maxMembers`, `hostUserId`, `activeMemberCount`, `currentUserRole`, `createdAt`.
- **Errors:** `400 VALIDATION_ERROR`.

### `GET /api/rooms/{roomId}`
- **Purpose:** Fetch room details. Private rooms require active membership or `ADMIN` role.
- **Auth:** Authenticated (active member or `ADMIN` for `PRIVATE` rooms).
- **Errors:** `404 ROOM_NOT_FOUND`, `403 FORBIDDEN`.

### `PATCH /api/rooms/{roomId}`
- **Purpose:** Update room settings (`name`, `description`, `visibility`, `maxMembers`).
- **Auth:** `HOST` or `ADMIN`.
- **Errors:** `400 VALIDATION_ERROR`, `403 FORBIDDEN`, `404 ROOM_NOT_FOUND`, `409 ROOM_CLOSED`.

### `POST /api/rooms/join`
- **Purpose:** Join a room by human-readable `roomCode` or `invitationToken`.
- **Auth:** Authenticated.
- **Request:** `{ "roomCode": "ABCD1234", "invitationToken": null }` (at least one required).
- **Behavior:**
  - Private rooms cannot be joined by raw `roomCode` unless using a valid `invitationToken` (or already invited/admin).
  - Rejects closed rooms (`409 ROOM_CLOSED`), full rooms (`409 ROOM_FULL`), duplicate active membership (`409 ALREADY_A_MEMBER`), and invalid/expired/revoked invitations (`400 INVALID_INVITATION` / `404 ROOM_NOT_FOUND`).
- **Response (`200 OK`):** `{ "room": RoomResponse, "member": MemberResponse }`.

### `POST /api/rooms/{roomId}/leave`
- **Purpose:** Intentionally leave a room.
- **Auth:** Active member.
- **Behavior:** If `HOST` leaves without specifying a handover target, either automatically elects the next eligible active member (`DJ` then longest-standing online `LISTENER`) or closes the room if the host was the last active member.
- **Response (`200 OK`):** `{ "roomStatus": "ACTIVE|CLOSED", "newHostUserId": "uuid|null" }`.

### `POST /api/rooms/{roomId}/close`
- **Purpose:** Close the room, prevent new joins, and broadcast `ROOM_CLOSED`.
- **Auth:** `HOST` or `ADMIN`.
- **Errors:** `403 FORBIDDEN`, `404 ROOM_NOT_FOUND`, `409 ROOM_CLOSED`.

---

## 2. Room Members (`/api/rooms/{roomId}/members`) — *Owner: Member 1*

### `GET /api/rooms/{roomId}/members`
- **Purpose:** List active members of the room with roles, online/offline status, and join timestamps.
- **Auth:** Active member (or `ADMIN`, or public preview for `PUBLIC` rooms).

### `PATCH /api/rooms/{roomId}/members/{memberId}/role`
- **Purpose:** Promote/demote a member between `DJ` and `LISTENER`.
- **Auth:** `HOST` or `ADMIN`. Cannot assign `HOST` here (use `/handover`).
- **Request:** `{ "role": "DJ" }`
- **Errors:** `400 INVALID_ROLE_CHANGE`, `403 FORBIDDEN`, `404 MEMBER_NOT_FOUND`.

### `DELETE /api/rooms/{roomId}/members/{memberId}`
- **Purpose:** Remove (kick) a member from the room.
- **Auth:** `HOST` or `ADMIN`. Host cannot kick themselves.
- **Errors:** `403 FORBIDDEN`, `404 MEMBER_NOT_FOUND`.

### `POST /api/rooms/{roomId}/host-handover`
- **Purpose:** Transactionally transfer `HOST` ownership to an existing active member.
- **Auth:** Current `HOST` only (or `ADMIN` override).
- **Request:** `{ "targetMemberId": "uuid", "previousHostNewRole": "DJ" }` (`previousHostNewRole` accepts `DJ` or `LISTENER`, defaults to `DJ`).
- **Errors:** `400 INVALID_HANDOVER`, `403 FORBIDDEN`, `404 MEMBER_NOT_FOUND`, `409 ROOM_CLOSED`.

---

## 3. Room Invitations (`/api/rooms/{roomId}/invitations` & `/api/invitations`) — *Owner: Member 1*

### `POST /api/rooms/{roomId}/invitations`
- **Purpose:** Create a shareable invitation token for the room.
- **Auth:** `HOST` (or `DJ` for public rooms, or `ADMIN`).
- **Request:** `{ "expiresInHours": 24, "maxUses": null }`
- **Response (`201 Created`):** `{ "id": "uuid", "token": "...", "invitePath": "/invite/...", "expiresAt": "...", "maxUses": null, "useCount": 0, "revoked": false }`.

### `GET /api/rooms/{roomId}/invitations`
- **Purpose:** List active invitations for the room.
- **Auth:** `HOST` or `ADMIN`.

### `DELETE /api/rooms/{roomId}/invitations/{invitationId}`
- **Purpose:** Revoke an invitation link.
- **Auth:** `HOST` or `ADMIN`.

### `GET /api/invitations/{token}`
- **Purpose:** Validate an invitation token and return minimal safe metadata (`roomId`, `roomName`, `visibility`, `valid`, `expiresAt`) without exposing private room codes or member lists.
- **Auth:** Public / Authenticated.

---

## 4. Collaborative Queue (`/api/rooms/{roomId}/queue`) — *Owner: Member 3*
- `GET /api/rooms/{roomId}/queue` — Fetch current queue & catalog tracks.
- `POST /api/rooms/{roomId}/queue` — Enqueue track (`HOST`, `DJ`, or permitted member).
- `PATCH /api/rooms/{roomId}/queue/reorder` — Reorder queued tracks (`HOST`, `DJ`).
- `DELETE /api/rooms/{roomId}/queue/{itemId}` — Remove track (`HOST`, `DJ`, or track adder).

## 5. Playback Sync (`/api/rooms/{roomId}/playback`) — *Owner: Member 2*
- `GET /api/rooms/{roomId}/playback` — Fetch late-join `PlaybackState` + server clock snapshot.
- `POST /api/rooms/{roomId}/playback/command` — Issue play/pause/seek/advance (`HOST`, `DJ`).
- `GET /api/rooms/{roomId}/playback/clock` — Lightweight server time ping for RTT & clock offset calculation.

## 6. Voting & Skip (`/api/rooms/{roomId}/votes`) — *Owner: Member 4*
- `GET /api/rooms/{roomId}/votes` — Fetch current track skip tally and caller vote status.
- `POST /api/rooms/{roomId}/votes` — Cast skip vote (`HOST`, `DJ`, `LISTENER`).
- `DELETE /api/rooms/{roomId}/votes` — Withdraw skip vote.
