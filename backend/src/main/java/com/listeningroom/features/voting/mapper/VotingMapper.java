package com.listeningroom.features.voting.mapper;

import com.listeningroom.features.voting.dto.VoteProgressResponse;
import com.listeningroom.features.voting.dto.VoterResponse;
import com.listeningroom.features.voting.entity.Vote;
import com.listeningroom.features.voting.entity.VotingRound;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class VotingMapper {

    public VoterResponse toVoterResponse(Vote vote) {
        return new VoterResponse(
                vote.getMemberId(),
                vote.getUserId(),
                vote.getVoterDisplayName(),
                vote.getCreatedAt()
        );
    }

    public VoteProgressResponse toProgressResponse(
            VotingRound round,
            List<Vote> votes,
            UUID currentUserId
    ) {
        int currentVotes = votes.size();
        int required = round.getRequiredVotes();
        int remaining = Math.max(0, required - currentVotes);
        double pct = required <= 0 ? 100.0 : Math.min(100.0, Math.round((currentVotes * 1000.0) / required) / 10.0);
        boolean hasVoted = currentUserId != null && votes.stream().anyMatch(v -> v.getUserId().equals(currentUserId));
        boolean userEligible = currentUserId != null && round.getEligibleUserIds().contains(currentUserId);

        return new VoteProgressResponse(
                round.getId(),
                round.getRoomId(),
                round.getTrackId(),
                round.getTrackTitle(),
                round.getStatus(),
                currentVotes,
                required,
                round.getEligibleVoterCount(),
                remaining,
                pct,
                hasVoted,
                userEligible,
                round.getFailureReason(),
                votes.stream().map(this::toVoterResponse).toList()
        );
    }
}
