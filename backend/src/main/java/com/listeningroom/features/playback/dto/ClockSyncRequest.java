package com.listeningroom.features.playback.dto;

import jakarta.validation.constraints.NotNull;

public record ClockSyncRequest(
        @NotNull(message = "Client send timestamp is required")
        Long clientSendTimeMs
) {
}
