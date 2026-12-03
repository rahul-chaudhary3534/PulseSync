package com.listeningroom.features.playback.service;

import com.listeningroom.features.playback.dto.PlaybackEvent;
import com.listeningroom.features.playback.dto.PlaybackStateResponse;
import com.listeningroom.features.playback.enums.PlaybackCommandType;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class PlaybackBroadcastService {

    private final WebSocketEventPublisher eventPublisher;

    public PlaybackBroadcastService(WebSocketEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void broadcastPlaybackEvent(
            UUID roomId,
            String eventType,
            PlaybackCommandType commandType,
            AuthenticatedUser actor,
            PlaybackStateResponse state
    ) {
        PlaybackEvent payload = new PlaybackEvent(
                commandType,
                actor.userId(),
                actor.displayName(),
                state
        );
        eventPublisher.publish(
                RoomTopicDestinations.playbackTopic(roomId),
                roomId,
                eventType,
                payload
        );
    }
}
