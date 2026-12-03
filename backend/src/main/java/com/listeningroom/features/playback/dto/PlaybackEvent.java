package com.listeningroom.features.playback.dto;

import com.listeningroom.features.playback.enums.PlaybackCommandType;

import java.util.UUID;

public record PlaybackEvent(
        PlaybackCommandType commandType,
        UUID triggeredByUserId,
        String triggeredByName,
        PlaybackStateResponse state
) {
}
