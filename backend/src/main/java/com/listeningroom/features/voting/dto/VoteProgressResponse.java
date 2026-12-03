package com.listeningroom.features.voting.dto;

import com.listeningroom.features.voting.enums.VotingRoundStatus;

import java.util.List;
import java.util.UUID;

public record VoteProgressResponse(
        UUID roundId,
        UUID roomId,
        UUID trackId,
        String trackTitle,
        VotingRoundStatus status,
        int currentVotes,
        int requiredVotes,
        int eligibleVoters,
        int votesRemaining,
        double progressPercent,
        boolean hasCurrentUserVoted,
        boolean userEligible,
        String failureReason,
        List<VoterResponse> voters
) {
}
