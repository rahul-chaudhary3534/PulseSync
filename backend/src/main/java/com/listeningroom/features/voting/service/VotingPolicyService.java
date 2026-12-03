package com.listeningroom.features.voting.service;

import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.repository.MemberRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class VotingPolicyService {

    private final MemberRepository memberRepository;

    public VotingPolicyService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /**
     * Majority threshold policy:
     * requiredVotes = floor(eligibleVoters / 2) + 1 (minimum 1).
     */
    public int calculateRequiredVotes(int eligibleVoters) {
        int effective = Math.max(1, eligibleVoters);
        return Math.floorDiv(effective, 2) + 1;
    }

    /**
     * Snapshots currently active and connected (ONLINE) room members when a voting round starts.
     */
    public Set<UUID> snapshotEligibleVoterUserIds(UUID roomId) {
        List<Member> activeMembers = memberRepository
                .findByRoomIdAndMembershipStatusOrderByJoinedAtAsc(roomId, MembershipStatus.ACTIVE);

        return activeMembers.stream()
                .filter(m -> m.getConnectionStatus() == ConnectionStatus.ONLINE)
                .map(Member::getUserId)
                .collect(Collectors.toSet());
    }
}
