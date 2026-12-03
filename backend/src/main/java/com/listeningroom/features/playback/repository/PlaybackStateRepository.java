package com.listeningroom.features.playback.repository;

import com.listeningroom.features.playback.entity.PlaybackState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PlaybackStateRepository extends JpaRepository<PlaybackState, UUID> {

    Optional<PlaybackState> findByRoomId(UUID roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PlaybackState p WHERE p.roomId = :roomId")
    Optional<PlaybackState> findWithLockByRoomId(@Param("roomId") UUID roomId);
}
