package com.listeningroom.features.queue.dto;

import java.util.UUID;

public record TrackResponse(
        UUID id,
        String title,
        String artist,
        String album,
        double durationSeconds,
        String audioUrl,
        String artworkUrl,
        String source,
        String licenseInfo,
        boolean available
) {
}
