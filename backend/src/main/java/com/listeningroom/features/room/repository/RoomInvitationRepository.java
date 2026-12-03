package com.listeningroom.features.room.repository;

import com.listeningroom.features.room.entity.RoomInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomInvitationRepository extends JpaRepository<RoomInvitation, UUID> {

    Optional<RoomInvitation> findByToken(String token);

    List<RoomInvitation> findByRoomIdOrderByCreatedAtDesc(UUID roomId);
}
