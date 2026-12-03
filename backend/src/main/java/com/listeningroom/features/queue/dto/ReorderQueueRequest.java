package com.listeningroom.features.queue.dto;

import java.util.List;
import java.util.UUID;

public record ReorderQueueRequest(
        List<UUID> itemIds,
        UUID itemId,
        Integer targetPosition
) {
}
