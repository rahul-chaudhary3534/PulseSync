package com.listeningroom.features.voting.dto;

import java.util.UUID;

public record CastVoteRequest(
        UUID trackId,
        UUID roundId
) {
}
