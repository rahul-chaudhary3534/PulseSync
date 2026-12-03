package com.listeningroom.features.playback.dto;

import com.listeningroom.features.playback.enums.PlaybackCommandType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PlaybackCommand(
        @NotNull(message = "Command type is required")
        PlaybackCommandType commandType,
        UUID trackId,
        Double positionSeconds,
        Double playbackRate,
        Long clientSequenceNumber
) {
}
