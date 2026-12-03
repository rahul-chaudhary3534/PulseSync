package com.listeningroom.features.queue.dto;

import com.listeningroom.features.queue.enums.QueueItemStatus;

import java.time.Instant;
import java.util.UUID;

public record QueueItemResponse(
        UUID id,
        UUID roomId,
        TrackResponse track,
        int position,
        UUID addedByUserId,
        String addedByName,
        QueueItemStatus status,
        Instant createdAt,
        Instant playedAt
) {
}
