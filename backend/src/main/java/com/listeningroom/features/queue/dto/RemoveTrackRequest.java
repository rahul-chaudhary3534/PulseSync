package com.listeningroom.features.queue.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RemoveTrackRequest(
        @NotNull(message = "Queue item ID is required")
        UUID itemId
) {
}
