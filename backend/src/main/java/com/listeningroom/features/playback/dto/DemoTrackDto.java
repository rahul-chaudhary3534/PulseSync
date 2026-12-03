package com.listeningroom.features.playback.dto;

import java.util.UUID;

public record DemoTrackDto(
        UUID id,
        String title,
        String artist,
        double durationSeconds,
        String audioUrl,
        String artworkUrl,
        String licenseInfo
) {
}
