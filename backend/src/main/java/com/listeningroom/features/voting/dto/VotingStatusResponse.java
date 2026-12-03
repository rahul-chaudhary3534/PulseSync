package com.listeningroom.features.voting.dto;

import java.util.UUID;

public record VotingStatusResponse(
        UUID roomId,
        boolean trackPlaying,
        UUID currentTrackId,
        String currentTrackTitle,
        VoteProgressResponse round
) {
}
