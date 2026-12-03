package com.listeningroom.features.playback.dto;

public record ClockSyncResponse(
        long clientSendTimeMs,
        long serverReceiveTimeMs,
        long serverSendTimeMs
) {
}
