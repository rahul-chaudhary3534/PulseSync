package com.listeningroom.features.queue.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddTrackRequest(
        @NotNull(message = "Track ID is required")
        UUID trackId
) {
}
