# Playback Synchronization Integration Notes

## Shared Infrastructure Reused
- `shared/services/wsClient`: Subscribes to `/topic/rooms/{roomId}/playback` and publishes STOMP commands to `/app/rooms/{roomId}/playback` without creating a separate WebSocket client.
- `shared/services/apiClient`: Calls `/api/rooms/{roomId}/playback*` endpoints using the shared JWT bearer session.
- `features/room`: Reuses `RoomRepository` and `MemberRepository` for active room & role validation (`HOST`, `DJ`, `ADMIN`) without modifying `features/room/`.
- `features/room-management`: `index.ts` exports `MusicPlayer` as `PlaybackPlaceholder`, seamlessly mounting the live player into `RoomDetailsPage` without modifying `room-management/`.

## Integration Dependencies for Subsequent Phases
1. **Phase 3 (`collaborative-queue`)**:
   - `PlaybackState` currently stores `currentTrackId` plus track metadata fields and uses `DemoTrackCatalog` inside `features/playback/` so it does not conflict with the `Track` entity to be created in `features/queue/`.
   - When Phase 3 introduces `Track` and `QueueItem`, `PlaybackService` can delegate track resolution and end-of-track auto-advancement (`TRACK_CHANGE`) to the Queue service.
2. **Phase 4 (`voting-skip`)**:
   - When a vote-to-skip threshold is reached, Voting can trigger `PlaybackService.executeCommand(..., TRACK_CHANGE / PAUSE)` to advance playback and broadcast the updated state to all subscribers.
