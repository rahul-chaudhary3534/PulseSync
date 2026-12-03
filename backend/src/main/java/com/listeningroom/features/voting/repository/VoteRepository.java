package com.listeningroom.features.voting.repository;

import com.listeningroom.features.voting.entity.Vote;
import com.listeningroom.features.voting.enums.VoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<Vote, UUID> {

    boolean existsByRoundIdAndMemberIdAndVoteStatus(UUID roundId, UUID memberId, VoteStatus voteStatus);

    long countByRoundIdAndVoteStatus(UUID roundId, VoteStatus voteStatus);

    List<Vote> findByRoundIdAndVoteStatusOrderByCreatedAtAsc(UUID roundId, VoteStatus voteStatus);
}
