package com.listeningroom.features.voting.dto;

import java.time.Instant;
import java.util.UUID;

public record VoterResponse(
        UUID memberId,
        UUID userId,
        String displayName,
        Instant votedAt
) {
}
