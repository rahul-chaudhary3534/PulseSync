# Collaborative Queue Integration Notes

## Shared Infrastructure Reused
- `shared/services/wsClient`: Subscribes to `/topic/rooms/{roomId}/queue` (and `/topic/rooms/{roomId}/playback`, `/topic/rooms/{roomId}/members`) without duplicating WebSocket services.
- `shared/services/apiClient`: Calls `/api/rooms/{roomId}/queue*` endpoints with the shared JWT session.
- `features/room`: Reuses `RoomRepository` and `MemberRepository` for room accessibility and role permissions (`HOST`, `DJ`, `LISTENER`, `ADMIN`) without modifying `features/room/`.
- `features/playback`: `QueueService` advances `PlaybackState` via `PlaybackStateRepository` and broadcasts `TRACK_CHANGED` / `PLAYBACK_STATE_UPDATED` via `PlaybackBroadcastService` without modifying `features/playback/`.
- `features/room-management`: `collaborative-queue/index.ts` exports `QueuePanel` as `QueuePlaceholder` so `RoomDetailsPage` mounts the live queue automatically without modifying `room-management/`.

## Integration Dependencies for Phase 4 (`voting-skip`)
- When vote-to-skip reaches its threshold, Voting can invoke `QueueService.advanceQueue(roomId, new AdvanceQueueRequest(currentItemId, true), actor)` to mark the current track `SKIPPED`, start the next queued track, and broadcast updates to both `/topic/rooms/{roomId}/queue` and `/topic/rooms/{roomId}/playback`.
