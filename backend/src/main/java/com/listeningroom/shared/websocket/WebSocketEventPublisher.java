package com.listeningroom.shared.websocket;

import com.listeningroom.shared.dto.WebSocketEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class WebSocketEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final ConcurrentHashMap<UUID, AtomicLong> roomSequences = new ConcurrentHashMap<>();

    public WebSocketEventPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public <T> WebSocketEvent<T> publish(String destination, UUID roomId, String eventType, T payload) {
        long sequence = roomSequences
                .computeIfAbsent(roomId, ignored -> new AtomicLong(0))
                .incrementAndGet();

        WebSocketEvent<T> event = new WebSocketEvent<>(
                UUID.randomUUID(),
                roomId,
                eventType,
                sequence,
                Instant.now().toEpochMilli(),
                payload
        );
        messagingTemplate.convertAndSend(destination, event);
        return event;
    }
}
