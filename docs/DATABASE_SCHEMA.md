# Database Schema

All entities use UUID primary keys and UTC timestamps (`Instant` / `TIMESTAMPTZ`).

---

## 1. Entity Relationship Overview

```
rooms (1) ----< members (N)
rooms (1) ----< room_invitations (N)
rooms (1) ----< queue_items (N) >---- tracks (1)
rooms (1) ----  playback_states (1) >-- tracks (0..1)
rooms (1) ----< votes (N) >---- members (1), tracks (1)
```

---

## 2. Core Entities

### 2.1 `rooms` (`Room`)
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Room identifier |
| `room_code` | `VARCHAR(12)` | `NOT NULL, UNIQUE` | Human-readable code (e.g. `ABCD-1234`) |
| `name` | `VARCHAR(80)` | `NOT NULL` | Display title |
| `description` | `VARCHAR(500)` | `NULLABLE` | Optional room description |
| `visibility` | `VARCHAR(16)` | `NOT NULL` | Enum: `PUBLIC`, `PRIVATE` |
| `status` | `VARCHAR(16)` | `NOT NULL` | Enum: `ACTIVE`, `CLOSED` |
| `max_members` | `INTEGER` | `NOT NULL` | Default 25 (range 2–200) |
| `host_user_id` | `UUID` | `NOT NULL` | Current host user UUID |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp |
| `closed_at` | `TIMESTAMPTZ` | `NULLABLE` | Populated when closed |

**Indexes:** `idx_rooms_room_code` (`room_code`), `idx_rooms_status_visibility` (`status`, `visibility`), `idx_rooms_host_user_id` (`host_user_id`).

---

### 2.2 `members` (`Member`)
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Membership ID |
| `room_id` | `UUID` | `FK -> rooms(id), NOT NULL` | Room association |
| `user_id` | `UUID` | `NOT NULL` | Authenticated user UUID |
| `display_name` | `VARCHAR(50)` | `NOT NULL` | User display name |
| `role` | `VARCHAR(16)` | `NOT NULL` | Enum: `HOST`, `DJ`, `LISTENER`, `ADMIN` |
| `connection_status` | `VARCHAR(16)` | `NOT NULL` | Enum: `ONLINE`, `OFFLINE` |
| `membership_status` | `VARCHAR(16)` | `NOT NULL` | Enum: `ACTIVE`, `LEFT`, `REMOVED` |
| `joined_at` | `TIMESTAMPTZ` | `NOT NULL` | Initial or latest join timestamp |
| `last_seen_at` | `TIMESTAMPTZ` | `NOT NULL` | Last REST or WS heartbeat |
| `left_at` | `TIMESTAMPTZ` | `NULLABLE` | Populated when leaving/removed |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp |

**Constraints & Indexes:**
- `UNIQUE (room_id, user_id)` — prevents duplicate membership records per user/room while allowing re-entry by reactivating `membership_status`.
- `idx_members_room_status` (`room_id`, `membership_status`).
- `idx_members_user_id` (`user_id`).

---

### 2.3 `room_invitations` (`RoomInvitation`)
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Invitation ID |
| `room_id` | `UUID` | `FK -> rooms(id), NOT NULL` | Target room |
| `token` | `VARCHAR(64)` | `NOT NULL, UNIQUE` | Opaque URL-safe token |
| `created_by` | `UUID` | `NOT NULL` | Creator user ID |
| `expires_at` | `TIMESTAMPTZ` | `NULLABLE` | Optional expiry |
| `revoked` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Manual revocation flag |
| `max_uses` | `INTEGER` | `NULLABLE` | Optional usage limit |
| `use_count` | `INTEGER` | `NOT NULL DEFAULT 0` | Number of joins via link |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp |

**Indexes:** `idx_room_invitations_token` (`token`), `idx_room_invitations_room_id` (`room_id`).

---

### 2.4 `tracks` (`Track`) — *Implemented by Queue/Playback Phases*
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Track ID |
| `title` | `VARCHAR(160)` | `NOT NULL` | Track title |
| `artist` | `VARCHAR(120)` | `NOT NULL` | Artist name |
| `duration_ms` | `BIGINT` | `NOT NULL` | Track length in milliseconds |
| `audio_url` | `VARCHAR(512)` | `NOT NULL` | Publicly playable legal demo audio URL |
| `license_info` | `VARCHAR(255)` | `NOT NULL` | License / attribution |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Creation timestamp |

---

### 2.5 `queue_items` (`QueueItem`) — *Implemented by Queue Phase*
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Queue entry ID |
| `room_id` | `UUID` | `FK -> rooms(id), NOT NULL` | Room association |
| `track_id` | `UUID` | `FK -> tracks(id), NOT NULL` | Track reference |
| `position` | `INTEGER` | `NOT NULL` | 0-based order in queue |
| `added_by_user_id` | `UUID` | `NOT NULL` | Member who added the track |
| `status` | `VARCHAR(20)` | `NOT NULL` | `QUEUED`, `PLAYING`, `PLAYED`, `SKIPPED` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Added timestamp |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Updated timestamp |

**Indexes:** `idx_queue_items_room_pos` (`room_id`, `status`, `position`).

---

### 2.6 `playback_states` (`PlaybackState`) — *Implemented by Playback Phase*
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | State ID |
| `room_id` | `UUID` | `FK -> rooms(id), NOT NULL, UNIQUE` | One active state per room |
| `current_track_id` | `UUID` | `FK -> tracks(id), NULLABLE` | Currently loaded track |
| `status` | `VARCHAR(16)` | `NOT NULL` | `IDLE`, `PLAYING`, `PAUSED`, `BUFFERING` |
| `position_ms` | `BIGINT` | `NOT NULL DEFAULT 0` | Track position at `server_timestamp` |
| `server_timestamp` | `BIGINT` | `NOT NULL` | Epoch ms of last state update |
| `sequence_number` | `BIGINT` | `NOT NULL DEFAULT 0` | Monotonic ordering counter |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Updated timestamp |

---

### 2.7 `votes` (`Vote`) — *Implemented by Voting Phase*
| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `UUID` | `PK` | Vote ID |
| `room_id` | `UUID` | `FK -> rooms(id), NOT NULL` | Room association |
| `member_id` | `UUID` | `FK -> members(id), NOT NULL` | Voting member |
| `track_id` | `UUID` | `FK -> tracks(id), NOT NULL` | Track voted on |
| `vote_status` | `VARCHAR(16)` | `NOT NULL` | `SKIP`, `WITHDRAWN` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Vote timestamp |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Update timestamp |

**Constraints:** `UNIQUE (room_id, member_id, track_id)`.
