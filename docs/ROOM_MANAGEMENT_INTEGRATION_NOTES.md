# Room Management Integration Notes

## Shared Infrastructure Used
- `shared/security`: JWT session authentication (`POST /api/auth/session`, `GET /api/auth/me`) and `SecurityUtils.currentUser()`.
- `shared/websocket`: `WebSocketEventPublisher` and `/topic/rooms/{roomId}/members` STOMP destination.
- `shared/dto`: `ApiResponse<T>`, `ApiError`, and `WebSocketEvent<T>`.

## Integration Points for Subsequent Phases
1. **Phase 2 (`playback-sync`)**:
   - Mount real player inside `RoomDetailsPage.tsx` replacing `<PlaybackPlaceholder roomId={room.id} canControl={canControlPlayback} />`.
   - Use `RoomAccessService` / `MemberRepository` role checks (`HOST`, `DJ`, or `ADMIN`) before allowing playback commands.
2. **Phase 3 (`collaborative-queue`)**:
   - Mount queue component replacing `<QueuePlaceholder roomId={room.id} />`.
3. **Phase 4 (`voting-skip`)**:
   - Mount voting widget replacing `<VotingPlaceholder roomId={room.id} />`.
   - Active member count for skip threshold calculations can query `MemberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE)`.
