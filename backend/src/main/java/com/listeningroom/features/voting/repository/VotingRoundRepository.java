package com.listeningroom.features.voting.repository;

import com.listeningroom.features.voting.entity.VotingRound;
import com.listeningroom.features.voting.enums.VotingRoundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VotingRoundRepository extends JpaRepository<VotingRound, UUID> {

    Optional<VotingRound> findFirstByRoomIdAndStatusOrderByCreatedAtDesc(UUID roomId, VotingRoundStatus status);

    List<VotingRound> findByRoomIdAndStatus(UUID roomId, VotingRoundStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT vr FROM VotingRound vr WHERE vr.roomId = :roomId AND vr.status = :status ORDER BY vr.createdAt DESC")
    List<VotingRound> findWithLockByRoomIdAndStatus(
            @Param("roomId") UUID roomId,
            @Param("status") VotingRoundStatus status
    );

    Optional<VotingRound> findFirstByRoomIdOrderByCreatedAtDesc(UUID roomId);
}
