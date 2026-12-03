package com.listeningroom.features.room.repository;

import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID> {

    Optional<Room> findByRoomCodeIgnoreCase(String roomCode);

    boolean existsByRoomCodeIgnoreCase(String roomCode);

    List<Room> findByStatusAndVisibilityOrderByCreatedAtDesc(RoomStatus status, RoomVisibility visibility);

    List<Room> findByStatusOrderByCreatedAtDesc(RoomStatus status);
}
