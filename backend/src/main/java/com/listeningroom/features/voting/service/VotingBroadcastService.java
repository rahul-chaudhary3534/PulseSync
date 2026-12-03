package com.listeningroom.features.voting.service;

import com.listeningroom.features.voting.dto.VoteProgressResponse;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class VotingBroadcastService {

    private final WebSocketEventPublisher eventPublisher;

    public VotingBroadcastService(WebSocketEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void broadcastVoteCast(UUID roomId, VoteProgressResponse progress) {
        String topic = RoomTopicDestinations.votesTopic(roomId);
        eventPublisher.publish(topic, roomId, "VOTE_CAST", Map.of("progress", progress));
        eventPublisher.publish(topic, roomId, "VOTE_PROGRESS_UPDATED", Map.of("progress", progress));
    }

    public void broadcastThresholdReached(UUID roomId, VoteProgressResponse progress) {
        eventPublisher.publish(
                RoomTopicDestinations.votesTopic(roomId),
                roomId,
                "SKIP_THRESHOLD_REACHED",
                Map.of("progress", progress)
        );
    }

    public void broadcastRoundReset(UUID roomId, VoteProgressResponse progress) {
        eventPublisher.publish(
                RoomTopicDestinations.votesTopic(roomId),
                roomId,
                "VOTING_ROUND_RESET",
                Map.of("progress", progress)
        );
    }

    public void broadcastSkipFailed(UUID roomId, VoteProgressResponse progress, String reason) {
        eventPublisher.publish(
                RoomTopicDestinations.votesTopic(roomId),
                roomId,
                "SKIP_EXECUTION_FAILED",
                Map.of("progress", progress, "reason", reason)
        );
    }
}
