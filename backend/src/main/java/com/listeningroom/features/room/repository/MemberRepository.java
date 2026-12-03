package com.listeningroom.features.room.repository;

import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {

    Optional<Member> findByRoomIdAndUserId(UUID roomId, UUID userId);

    Optional<Member> findByRoomIdAndUserIdAndMembershipStatus(UUID roomId, UUID userId, MembershipStatus membershipStatus);

    Optional<Member> findByIdAndRoomId(UUID id, UUID roomId);

    List<Member> findByRoomIdAndMembershipStatusOrderByJoinedAtAsc(UUID roomId, MembershipStatus membershipStatus);

    List<Member> findByUserIdAndMembershipStatusOrderByJoinedAtDesc(UUID userId, MembershipStatus membershipStatus);

    List<Member> findByUserIdOrderByUpdatedAtDesc(UUID userId);

    long countByRoomIdAndMembershipStatus(UUID roomId, MembershipStatus membershipStatus);

    long countByRoomIdAndMembershipStatusAndConnectionStatus(
            UUID roomId,
            MembershipStatus membershipStatus,
            ConnectionStatus connectionStatus
    );

    Optional<Member> findByRoomIdAndRoleAndMembershipStatus(
            UUID roomId,
            MemberRole role,
            MembershipStatus membershipStatus
    );
}
