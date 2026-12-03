package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;

import java.time.Instant;
import java.util.UUID;

public record MemberResponse(
        UUID id,
        UUID roomId,
        UUID userId,
        String displayName,
        MemberRole role,
        ConnectionStatus connectionStatus,
        MembershipStatus membershipStatus,
        Instant joinedAt,
        Instant lastSeenAt
) {
}
