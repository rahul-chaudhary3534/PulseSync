# WebSocket & STOMP Event Contracts

## 1. Connection Endpoint
- **STOMP Endpoint:** `/ws` (supports native WebSocket + SockJS fallback `/ws-sockjs` if needed; primary client connects via `@stomp/stompjs` to `/ws`).
- **Authentication:** Client supplies `Authorization: Bearer <jwt>` in the STOMP `CONNECT` native headers.
- **Application Destination Prefix:** `/app`
- **Topic Broker Prefix:** `/topic`

---

## 2. Standard Event Envelope

Every server-to-client broadcast MUST conform to `WebSocketEvent<T>`:

```json
{
  "eventId": "d290f1ee-6c54-4b01-90e6-d701748f0851",
  "roomId": "9c4c2f7a-3b12-4d9f-9a10-1b2c3d4e5f60",
  "eventType": "MEMBER_JOINED",
  "sequenceNumber": 42,
  "serverTimestamp": 1733223000123,
  "payload": {}
}
```

| Field | Type | Description |
| --- | --- | --- |
| `eventId` | `string (UUID)` | Unique identifier for deduplication |
| `roomId` | `string (UUID)` | Room scope |
| `eventType` | `string` | Uppercase event constant |
| `sequenceNumber` | `number` | Monotonic per-room sequence number |
| `serverTimestamp` | `number` | UTC epoch milliseconds on server |
| `payload` | `object` | Feature-defined event payload |

---

## 3. Destinations & Ownership

| Topic / App Destination | Owner | Purpose |
| --- | --- | --- |
| `/topic/rooms/{roomId}/members` | Member 1 (Room Management) | Presence, joins, leaves, role changes, host handover, room closure |
| `/app/rooms/{roomId}/presence` | Member 1 (Room Management) | Optional client presence ping/heartbeat |
| `/topic/rooms/{roomId}/playback` | Member 2 (Playback Sync) | Play, pause, seek, track change, drift sync |
| `/app/rooms/{roomId}/playback` | Member 2 (Playback Sync) | Client playback control commands |
| `/topic/rooms/{roomId}/queue` | Member 3 (Collaborative Queue) | Track added, reordered, removed, popped |
| `/app/rooms/{roomId}/queue` | Member 3 (Collaborative Queue) | Queue updates |
| `/topic/rooms/{roomId}/votes` | Member 4 (Voting & Skip) | Vote cast/withdrawn, threshold reached |
| `/app/rooms/{roomId}/votes` | Member 4 (Voting & Skip) | Skip votes |

---

## 4. Room Management Events (`/topic/rooms/{roomId}/members`)

### `MEMBER_JOINED`
```json
{
  "member": {
    "id": "uuid",
    "roomId": "uuid",
    "userId": "uuid",
    "displayName": "Maya",
    "role": "LISTENER",
    "connectionStatus": "ONLINE",
    "joinedAt": "2026-12-03T10:30:00Z"
  },
  "activeMemberCount": 4
}
```

### `MEMBER_LEFT` / `MEMBER_REMOVED`
```json
{
  "memberId": "uuid",
  "userId": "uuid",
  "displayName": "Maya",
  "reason": "LEFT | REMOVED",
  "activeMemberCount": 3
}
```

### `MEMBER_CONNECTED` / `MEMBER_DISCONNECTED`
```json
{
  "memberId": "uuid",
  "userId": "uuid",
  "connectionStatus": "ONLINE | OFFLINE",
  "lastSeenAt": "2026-12-03T10:31:15Z"
}
```

### `MEMBER_ROLE_UPDATED`
```json
{
  "memberId": "uuid",
  "userId": "uuid",
  "previousRole": "LISTENER",
  "newRole": "DJ"
}
```

### `HOST_CHANGED`
```json
{
  "previousHostUserId": "uuid",
  "previousHostNewRole": "DJ",
  "newHostUserId": "uuid",
  "newHostMemberId": "uuid",
  "newHostDisplayName": "Maya",
  "automatic": false
}
```

### `ROOM_UPDATED`
```json
{
  "room": { "id": "uuid", "name": "...", "description": "...", "visibility": "PUBLIC", "maxMembers": 25 }
}
```

### `ROOM_CLOSED`
```json
{
  "roomId": "uuid",
  "closedByUserId": "uuid",
  "closedAt": "2026-12-03T11:00:00Z"
}
```
