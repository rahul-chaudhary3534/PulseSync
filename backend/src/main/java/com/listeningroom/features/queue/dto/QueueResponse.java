package com.listeningroom.features.queue.dto;

import java.util.List;
import java.util.UUID;

public record QueueResponse(
        UUID roomId,
        QueueItemResponse currentItem,
        List<QueueItemResponse> upcoming,
        List<QueueItemResponse> history,
        int totalUpcomingCount
) {
}
