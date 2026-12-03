package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;

import java.time.Instant;
import java.util.UUID;

public record InvitationPreviewResponse(
        UUID roomId,
        String roomName,
        RoomVisibility visibility,
        RoomStatus roomStatus,
        boolean valid,
        Instant expiresAt,
        String reason
) {
}
