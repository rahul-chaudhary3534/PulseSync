package com.listeningroom.features.room.dto;

import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(
        UUID id,
        UUID roomId,
        String token,
        String invitePath,
        Instant expiresAt,
        Integer maxUses,
        int useCount,
        boolean revoked,
        Instant createdAt
) {
}
