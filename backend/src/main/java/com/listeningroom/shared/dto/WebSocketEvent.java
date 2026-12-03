package com.listeningroom.shared.dto;

import java.util.UUID;

public record WebSocketEvent<T>(
        UUID eventId,
        UUID roomId,
        String eventType,
        long sequenceNumber,
        long serverTimestamp,
        T payload
) {
}
