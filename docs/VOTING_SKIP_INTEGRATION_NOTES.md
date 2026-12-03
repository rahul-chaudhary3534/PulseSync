# Voting & Skip Integration Notes

## 1. Voting Behavior & Threshold Policy
- **Threshold Formula (`VotingPolicyService`)**:
  $$\text{requiredVotes} = \lfloor \text{eligibleVoters} / 2 \rfloor + 1$$
  Minimum `1` vote (e.g., 1 member -> 1, 2 -> 2, 3 -> 2, 4 -> 3).
- **Eligibility Snapshot Policy**:
  - When the first skip vote is cast for a playing track, `VotingService` snapshots all active, `ONLINE` room members into `voting_round_eligible_voters` and freezes `eligibleVoterCount` and `requiredVotes` for that `VotingRound`.
  - **Member disconnecting after round starts**: Frozen `eligibleVoterCount` and `requiredVotes` remain unchanged. While `OFFLINE`, the member cannot submit a vote (`403 MEMBER_OFFLINE`) until reconnecting.
  - **Member joining after round starts**: Excluded from the current round's snapshot (`403 NOT_ELIGIBLE_FOR_ROUND`); automatically eligible on the next track.
  - **Track change mid-round**: Any `ACTIVE` round whose `trackId` no longer matches `PlaybackState.currentTrackId` is marked `RESET` and `VOTING_ROUND_RESET` is broadcast. Old votes cannot affect the new track.
  - **Single eligible member**: `eligibleVoterCount = 1`, `requiredVotes = 1`; one vote triggers skip immediately.

---

## 2. REST APIs & WebSocket Events
- **REST (`/api/rooms/{roomId}/votes`)**:
  - `GET /` and `GET /status` — Returns `VotingStatusResponse` (active track status + `VoteProgressResponse`; used on initial load and WebSocket reconnection).
  - `POST /` — Accepts optional `{ trackId, roundId }` for stale-vote validation, records a `Vote`, evaluates threshold transactionally, and triggers skip if reached.
- **WebSocket / STOMP**:
  - Inbound: `/app/rooms/{roomId}/votes`
  - Outbound (`/topic/rooms/{roomId}/votes` using `WebSocketEvent<T>`):
    - `VOTE_CAST`
    - `VOTE_PROGRESS_UPDATED`
    - `SKIP_THRESHOLD_REACHED`
    - `VOTING_ROUND_RESET`
    - `SKIP_EXECUTION_FAILED`

---

## 3. Database Schema & Concurrency
- **`voting_rounds` (`VotingRound`)**: Stores round status (`READY`, `ACTIVE`, `THRESHOLD_REACHED`, `SKIPPED`, `RESET`, `FAILED`), frozen `eligible_voter_count`, `required_votes`, `playback_sequence_number`, `failure_reason`, and frozen voter IDs in `voting_round_eligible_voters`.
- **`votes` (`Vote`)**: Reuses the shared `votes` table contract (`round_id`, `room_id`, `member_id`, `user_id`, `voter_display_name`, `track_id`, `vote_status`). Enforces database-level duplicate prevention via `UNIQUE (round_id, member_id)` (allowing the same track to be voted on again if re-queued in a later round).
- **Concurrency Safety**: `VotingService.castSkipVote` serializes per-room transactions via a room-scoped lock + `TransactionTemplate` + `PESSIMISTIC_WRITE` on `VotingRound`, ensuring concurrent votes cannot create duplicate rounds or trigger skip more than once.

---

## 4. Cross-Module Integration & Limitations
- **Collaborative Queue (`QueueService.advanceQueue`)**:
  - `SkipExecutionService` checks for at least one upcoming `QUEUED` item and delegates advancement to `QueueService.advanceQueue(roomId, new AdvanceQueueRequest(currentItemId, true), consensusActor)`.
  - Because `QueueManagementService.requireDjOrHostPermission` checks `HOST`/`DJ`/`ADMIN`, `SkipExecutionService` passes an `AuthenticatedUser` consensus principal (`admin = true`) only after verifying voter eligibility and majority threshold, avoiding any modification to `features/queue/`.
  - If the queue has no upcoming track or advancement throws, the round transitions to `FAILED` with `failureReason` and broadcasts `SKIP_EXECUTION_FAILED` rather than faking a successful skip.
- **Playback Sync**: `QueueService.advanceQueue` updates `PlaybackState` and broadcasts `TRACK_CHANGED` / `PLAYBACK_STATE_UPDATED`; Voting never touches `PlaybackState` or `HTMLAudioElement` directly.
- **Room Management**: `voting-skip/index.ts` exports `VotingStatus` as `VotingPlaceholder` so `RoomDetailsPage` renders it in the Phase 4 slot without modifying `room-management/`.
- **Known Limitation**: If a Host/DJ manually calls `TRACK_CHANGE` via Playback Sync to switch to the *exact same* track ID while a round is `ACTIVE`, `trackId` equality alone would look identical unless Playback Sync also exposes a track-instance UUID; in practice Queue advancement assigns distinct tracks or moves past `ACTIVE` rounds.
