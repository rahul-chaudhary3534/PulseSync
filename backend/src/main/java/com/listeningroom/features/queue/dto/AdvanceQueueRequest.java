package com.listeningroom.features.queue.dto;

import java.util.UUID;

public record AdvanceQueueRequest(
        UUID expectedCurrentItemId,
        boolean skipped
) {
}
