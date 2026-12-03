package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;

import java.time.Instant;
import java.util.UUID;

public record RoomResponse(
        UUID id,
        String roomCode,
        String name,
        String description,
        RoomVisibility visibility,
        RoomStatus status,
        Integer maxMembers,
        UUID hostUserId,
        long activeMemberCount,
        long onlineMemberCount,
        MemberRole currentUserRole,
        Instant createdAt,
        Instant closedAt
) {
}
