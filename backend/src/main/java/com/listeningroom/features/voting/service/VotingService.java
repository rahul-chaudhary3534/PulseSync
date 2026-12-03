package com.listeningroom.features.voting.service;

import com.listeningroom.features.playback.entity.PlaybackState;
import com.listeningroom.features.playback.enums.PlaybackStatus;
import com.listeningroom.features.playback.repository.PlaybackStateRepository;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.features.voting.dto.CastVoteRequest;
import com.listeningroom.features.voting.dto.VoteProgressResponse;
import com.listeningroom.features.voting.dto.VotingStatusResponse;
import com.listeningroom.features.voting.entity.Vote;
import com.listeningroom.features.voting.entity.VotingRound;
import com.listeningroom.features.voting.enums.VoteStatus;
import com.listeningroom.features.voting.enums.VotingRoundStatus;
import com.listeningroom.features.voting.mapper.VotingMapper;
import com.listeningroom.features.voting.repository.VoteRepository;
import com.listeningroom.features.voting.repository.VotingRoundRepository;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class VotingService {

    private final VotingRoundRepository roundRepository;
    private final VoteRepository voteRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final PlaybackStateRepository playbackStateRepository;
    private final VotingPolicyService policyService;
    private final SkipExecutionService skipExecutionService;
    private final VotingBroadcastService broadcastService;
    private final VotingMapper votingMapper;
    private final TransactionTemplate transactionTemplate;
    private final ConcurrentHashMap<UUID, Object> roomLocks = new ConcurrentHashMap<>();

    public VotingService(
            VotingRoundRepository roundRepository,
            VoteRepository voteRepository,
            RoomRepository roomRepository,
            MemberRepository memberRepository,
            PlaybackStateRepository playbackStateRepository,
            VotingPolicyService policyService,
            SkipExecutionService skipExecutionService,
            VotingBroadcastService broadcastService,
            VotingMapper votingMapper,
            PlatformTransactionManager transactionManager
    ) {
        this.roundRepository = roundRepository;
        this.voteRepository = voteRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.playbackStateRepository = playbackStateRepository;
        this.policyService = policyService;
        this.skipExecutionService = skipExecutionService;
        this.broadcastService = broadcastService;
        this.votingMapper = votingMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public VotingStatusResponse getVotingStatus(UUID roomId, AuthenticatedUser user) {
        synchronized (lockFor(roomId)) {
            return transactionTemplate.execute(status -> {
                Room room = requireAccessibleRoom(roomId, user);
                PlaybackState playback = playbackStateRepository.findByRoomId(room.getId()).orElse(null);

                if (!isTrackActivelyPlaying(playback)) {
                    resetStaleActiveRounds(roomId, null);
                    return new VotingStatusResponse(roomId, false, null, null, null);
                }

                UUID trackId = playback.getCurrentTrackId();
                resetStaleActiveRounds(roomId, trackId);

                Optional<VotingRound> activeOpt = roundRepository
                        .findFirstByRoomIdAndStatusOrderByCreatedAtDesc(roomId, VotingRoundStatus.ACTIVE);

                if (activeOpt.isPresent()) {
                    VotingRound active = activeOpt.get();
                    List<Vote> votes = voteRepository.findByRoundIdAndVoteStatusOrderByCreatedAtAsc(active.getId(), VoteStatus.SKIP);
                    return new VotingStatusResponse(
                            roomId,
                            true,
                            trackId,
                            playback.getTrackTitle(),
                            votingMapper.toProgressResponse(active, votes, user.userId())
                    );
                }

                // Check if the latest round for this track recently failed or skipped before track transition
                Optional<VotingRound> latestOpt = roundRepository.findFirstByRoomIdOrderByCreatedAtDesc(roomId);
                if (latestOpt.isPresent()
                        && latestOpt.get().getTrackId().equals(trackId)
                        && latestOpt.get().getStatus() == VotingRoundStatus.FAILED) {
                    VotingRound failed = latestOpt.get();
                    List<Vote> votes = voteRepository.findByRoundIdAndVoteStatusOrderByCreatedAtAsc(failed.getId(), VoteStatus.SKIP);
                    return new VotingStatusResponse(
                            roomId,
                            true,
                            trackId,
                            playback.getTrackTitle(),
                            votingMapper.toProgressResponse(failed, votes, user.userId())
                    );
                }

                // Preview READY round before the first vote freezes the eligibility snapshot
                Set<UUID> onlineEligible = policyService.snapshotEligibleVoterUserIds(roomId);
                int eligibleCount = Math.max(1, onlineEligible.size());
                int requiredVotes = policyService.calculateRequiredVotes(eligibleCount);
                boolean userEligible = onlineEligible.contains(user.userId());

                VoteProgressResponse preview = new VoteProgressResponse(
                        null,
                        roomId,
                        trackId,
                        playback.getTrackTitle(),
                        VotingRoundStatus.READY,
                        0,
                        requiredVotes,
                        eligibleCount,
                        requiredVotes,
                        0.0,
                        false,
                        userEligible,
                        null,
                        List.of()
                );
                return new VotingStatusResponse(roomId, true, trackId, playback.getTrackTitle(), preview);
            });
        }
    }

    public VoteProgressResponse castSkipVote(UUID roomId, CastVoteRequest request, AuthenticatedUser actor) {
        synchronized (lockFor(roomId)) {
            VoteCastOutcome outcome = transactionTemplate.execute(status -> {
                Room room = requireAccessibleRoom(roomId, actor);
                if (room.getStatus() == RoomStatus.CLOSED) {
                    throw new ConflictException("ROOM_CLOSED", "Cannot vote in a closed room");
                }

                Member member = memberRepository
                        .findByRoomIdAndUserIdAndMembershipStatus(roomId, actor.userId(), MembershipStatus.ACTIVE)
                        .orElseThrow(() -> new ForbiddenException("NOT_ROOM_MEMBER", "Only active room members can vote to skip"));

                if (member.getConnectionStatus() != ConnectionStatus.ONLINE) {
                    throw new ForbiddenException("MEMBER_OFFLINE", "Reconnect to the room before casting a skip vote");
                }

                PlaybackState playback = playbackStateRepository.findByRoomId(roomId).orElse(null);
                if (!isTrackActivelyPlaying(playback)) {
                    throw new ConflictException("NO_ACTIVE_TRACK", "Skip voting is only available while a track is playing");
                }

                UUID currentTrackId = playback.getCurrentTrackId();
                if (request != null && request.trackId() != null && !request.trackId().equals(currentTrackId)) {
                    throw new ConflictException("STALE_VOTE", "The track changed before your vote was processed");
                }

                resetStaleActiveRounds(roomId, currentTrackId);

                List<VotingRound> activeRounds = roundRepository.findWithLockByRoomIdAndStatus(roomId, VotingRoundStatus.ACTIVE);
                VotingRound round;

                if (activeRounds.isEmpty()) {
                    if (request != null && request.roundId() != null) {
                        throw new ConflictException("STALE_VOTE", "This voting round has expired");
                    }
                    Set<UUID> snapshot = policyService.snapshotEligibleVoterUserIds(roomId);
                    snapshot.add(actor.userId());
                    round = new VotingRound();
                    round.setRoomId(roomId);
                    round.setTrackId(currentTrackId);
                    round.setTrackTitle(playback.getTrackTitle());
                    round.setPlaybackSequenceNumber(playback.getSequenceNumber());
                    round.setStatus(VotingRoundStatus.ACTIVE);
                    round.setEligibleUserIds(snapshot);
                    round.setEligibleVoterCount(snapshot.size());
                    round.setRequiredVotes(policyService.calculateRequiredVotes(snapshot.size()));
                    round = roundRepository.save(round);
                } else {
                    round = activeRounds.getFirst();
                    if (request != null && request.roundId() != null && !request.roundId().equals(round.getId())) {
                        throw new ConflictException("STALE_VOTE", "Vote belongs to an older voting round");
                    }
                }

                if (!round.getEligibleUserIds().contains(actor.userId())) {
                    throw new ForbiddenException(
                            "NOT_ELIGIBLE_FOR_ROUND",
                            "You joined after this voting round began. Eligibility refreshes on the next track."
                    );
                }

                if (voteRepository.existsByRoundIdAndMemberIdAndVoteStatus(round.getId(), member.getId(), VoteStatus.SKIP)) {
                    throw new ConflictException("DUPLICATE_VOTE", "You have already voted to skip this track");
                }

                Vote vote = new Vote();
                vote.setRound(round);
                vote.setRoomId(roomId);
                vote.setMemberId(member.getId());
                vote.setUserId(actor.userId());
                vote.setVoterDisplayName(member.getDisplayName());
                vote.setTrackId(currentTrackId);
                vote.setVoteStatus(VoteStatus.SKIP);
                voteRepository.saveAndFlush(vote);

                List<Vote> votes = voteRepository.findByRoundIdAndVoteStatusOrderByCreatedAtAsc(round.getId(), VoteStatus.SKIP);

                if (votes.size() >= round.getRequiredVotes() && round.getStatus() == VotingRoundStatus.ACTIVE) {
                    round.setStatus(VotingRoundStatus.THRESHOLD_REACHED);
                    roundRepository.saveAndFlush(round);

                    try {
                        skipExecutionService.executeSkip(roomId, actor);
                        round.setStatus(VotingRoundStatus.SKIPPED);
                        roundRepository.save(round);
                        VoteProgressResponse progress = votingMapper.toProgressResponse(round, votes, actor.userId());
                        return new VoteCastOutcome(progress, true, null);
                    } catch (Exception ex) {
                        String reason = ex.getMessage() != null ? ex.getMessage() : "Unable to advance to next track";
                        round.setStatus(VotingRoundStatus.FAILED);
                        round.setFailureReason(reason);
                        roundRepository.save(round);
                        VoteProgressResponse progress = votingMapper.toProgressResponse(round, votes, actor.userId());
                        return new VoteCastOutcome(progress, false, reason);
                    }
                }

                VoteProgressResponse progress = votingMapper.toProgressResponse(round, votes, actor.userId());
                return new VoteCastOutcome(progress, false, null);
            });

            if (outcome == null) {
                throw new IllegalStateException("Voting transaction returned no result");
            }

            broadcastService.broadcastVoteCast(roomId, outcome.progress());
            if (outcome.skipSucceeded()) {
                broadcastService.broadcastThresholdReached(roomId, outcome.progress());
            } else if (outcome.failureReason() != null) {
                broadcastService.broadcastSkipFailed(roomId, outcome.progress(), outcome.failureReason());
            }

            return outcome.progress();
        }
    }

    private void resetStaleActiveRounds(UUID roomId, UUID currentTrackId) {
        List<VotingRound> activeRounds = roundRepository.findByRoomIdAndStatus(roomId, VotingRoundStatus.ACTIVE);
        for (VotingRound round : activeRounds) {
            if (currentTrackId == null || !round.getTrackId().equals(currentTrackId)) {
                round.setStatus(VotingRoundStatus.RESET);
                roundRepository.save(round);
                List<Vote> votes = voteRepository.findByRoundIdAndVoteStatusOrderByCreatedAtAsc(round.getId(), VoteStatus.SKIP);
                broadcastService.broadcastRoundReset(roomId, votingMapper.toProgressResponse(round, votes, null));
            }
        }
    }

    private boolean isTrackActivelyPlaying(PlaybackState playback) {
        return playback != null
                && playback.getCurrentTrackId() != null
                && (playback.getStatus() == PlaybackStatus.PLAYING || playback.getStatus() == PlaybackStatus.BUFFERING);
    }

    private Room requireAccessibleRoom(UUID roomId, AuthenticatedUser user) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "Listening room not found"));

        if (room.getVisibility() == RoomVisibility.PRIVATE && !user.admin()) {
            memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, user.userId(), MembershipStatus.ACTIVE)
                    .orElseThrow(() -> new ForbiddenException("PRIVATE_ROOM", "You must be an active member of this room"));
        }
        return room;
    }

    private Object lockFor(UUID roomId) {
        return roomLocks.computeIfAbsent(roomId, ignored -> new Object());
    }

    private record VoteCastOutcome(
            VoteProgressResponse progress,
            boolean skipSucceeded,
            String failureReason
    ) {
    }
}
