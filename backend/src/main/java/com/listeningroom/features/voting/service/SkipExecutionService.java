package com.listeningroom.features.voting.service;

import com.listeningroom.features.queue.dto.AdvanceQueueRequest;
import com.listeningroom.features.queue.dto.QueueResponse;
import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.features.queue.enums.QueueItemStatus;
import com.listeningroom.features.queue.repository.QueueItemRepository;
import com.listeningroom.features.queue.service.QueueService;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SkipExecutionService {

    private final QueueService queueService;
    private final QueueItemRepository queueItemRepository;

    public SkipExecutionService(QueueService queueService, QueueItemRepository queueItemRepository) {
        this.queueService = queueService;
        this.queueItemRepository = queueItemRepository;
    }

    /**
     * Delegates track advancement to Collaborative Queue (which in turn updates Playback Sync).
     * Voting never manipulates PlaybackState or HTMLAudioElement directly.
     */
    public QueueResponse executeSkip(UUID roomId, AuthenticatedUser initiator) {
        List<QueueItem> upcoming = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);
        if (upcoming.isEmpty()) {
            throw new ConflictException(
                    "NO_UPCOMING_TRACK",
                    "Skip threshold reached, but there is no upcoming track in the queue"
            );
        }

        Optional<QueueItem> currentPlaying = queueItemRepository
                .findFirstByRoomIdAndStatusOrderByPlayedAtDesc(roomId, QueueItemStatus.PLAYING);
        UUID currentItemId = currentPlaying.map(QueueItem::getId).orElse(null);

        // Authorized consensus principal delegates skip execution to QueueService
        AuthenticatedUser consensusActor = new AuthenticatedUser(
                initiator.userId(),
                "Skip Vote Consensus",
                true
        );

        return queueService.advanceQueue(
                roomId,
                new AdvanceQueueRequest(currentItemId, true),
                consensusActor
        );
    }
}
