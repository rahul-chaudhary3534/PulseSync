package com.listeningroom.features.queue.service;

import com.listeningroom.features.queue.dto.QueueResponse;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class QueueBroadcastService {

    private final WebSocketEventPublisher eventPublisher;

    public QueueBroadcastService(WebSocketEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void broadcastQueueEvent(UUID roomId, String eventType, QueueResponse queue) {
        String topic = RoomTopicDestinations.queueTopic(roomId);
        eventPublisher.publish(topic, roomId, eventType, Map.of("queue", queue));
        if (!"QUEUE_UPDATED".equals(eventType)) {
            eventPublisher.publish(topic, roomId, "QUEUE_UPDATED", Map.of("queue", queue));
        }
    }
}
