package com.listeningroom.features.queue.service;

import com.listeningroom.features.playback.dto.PlaybackStateResponse;
import com.listeningroom.features.playback.entity.PlaybackState;
import com.listeningroom.features.playback.enums.PlaybackCommandType;
import com.listeningroom.features.playback.enums.PlaybackStatus;
import com.listeningroom.features.playback.repository.PlaybackStateRepository;
import com.listeningroom.features.playback.service.PlaybackBroadcastService;
import com.listeningroom.features.playback.service.PlaybackSyncService;
import com.listeningroom.features.queue.dto.AddTrackRequest;
import com.listeningroom.features.queue.dto.AdvanceQueueRequest;
import com.listeningroom.features.queue.dto.QueueResponse;
import com.listeningroom.features.queue.dto.ReorderQueueRequest;
import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.features.queue.entity.Track;
import com.listeningroom.features.queue.enums.QueueItemStatus;
import com.listeningroom.features.queue.mapper.QueueMapper;
import com.listeningroom.features.queue.repository.QueueItemRepository;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class QueueService {

    private final QueueItemRepository queueItemRepository;
    private final TrackCatalogService trackCatalogService;
    private final QueueManagementService queueManagementService;
    private final QueueOrderingService queueOrderingService;
    private final QueueBroadcastService queueBroadcastService;
    private final QueueMapper queueMapper;
    private final PlaybackStateRepository playbackStateRepository;
    private final PlaybackSyncService playbackSyncService;
    private final PlaybackBroadcastService playbackBroadcastService;

    public QueueService(
            QueueItemRepository queueItemRepository,
            TrackCatalogService trackCatalogService,
            QueueManagementService queueManagementService,
            QueueOrderingService queueOrderingService,
            QueueBroadcastService queueBroadcastService,
            QueueMapper queueMapper,
            PlaybackStateRepository playbackStateRepository,
            PlaybackSyncService playbackSyncService,
            PlaybackBroadcastService playbackBroadcastService
    ) {
        this.queueItemRepository = queueItemRepository;
        this.trackCatalogService = trackCatalogService;
        this.queueManagementService = queueManagementService;
        this.queueOrderingService = queueOrderingService;
        this.queueBroadcastService = queueBroadcastService;
        this.queueMapper = queueMapper;
        this.playbackStateRepository = playbackStateRepository;
        this.playbackSyncService = playbackSyncService;
        this.playbackBroadcastService = playbackBroadcastService;
    }

    @Transactional(readOnly = true)
    public QueueResponse getQueue(UUID roomId, AuthenticatedUser user) {
        queueManagementService.requireAccessibleRoom(roomId, user);
        return buildQueueResponse(roomId);
    }

    @Transactional
    public QueueResponse addTrack(UUID roomId, AddTrackRequest request, AuthenticatedUser actor) {
        queueManagementService.requireActiveRoom(roomId);
        queueManagementService.requireAddPermission(roomId, actor);

        Track track = trackCatalogService.requireAvailableTrack(request.trackId());

        boolean duplicate = queueItemRepository.existsByRoomIdAndTrackIdAndStatusIn(
                roomId,
                track.getId(),
                List.of(QueueItemStatus.QUEUED, QueueItemStatus.PLAYING)
        );
        if (duplicate) {
            throw new ConflictException(
                    "DUPLICATE_QUEUE_ITEM",
                    "This track is already in the active queue or currently playing"
            );
        }

        List<QueueItem> upcoming = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);

        QueueItem item = new QueueItem();
        item.setRoomId(roomId);
        item.setTrack(track);
        item.setPosition(upcoming.size());
        item.setAddedByUserId(actor.userId());
        item.setAddedByName(actor.displayName());
        item.setStatus(QueueItemStatus.QUEUED);
        queueItemRepository.save(item);

        QueueResponse response = buildQueueResponse(roomId);
        queueBroadcastService.broadcastQueueEvent(roomId, "QUEUE_ITEM_ADDED", response);
        return response;
    }

    @Transactional
    public QueueResponse removeTrack(UUID roomId, UUID itemId, AuthenticatedUser actor) {
        queueManagementService.requireActiveRoom(roomId);

        QueueItem item = queueItemRepository.findByIdAndRoomId(itemId, roomId)
                .orElseThrow(() -> new ResourceNotFoundException("QUEUE_ITEM_NOT_FOUND", "Queue item not found"));

        if (item.getStatus() == QueueItemStatus.PLAYING) {
            throw new ConflictException(
                    "CANNOT_REMOVE_PLAYING_TRACK",
                    "Cannot remove the currently playing track through queue removal"
            );
        }
        if (item.getStatus() != QueueItemStatus.QUEUED) {
            throw new BadRequestException("QUEUE_ITEM_NOT_QUEUED", "Only upcoming queued items can be removed");
        }

        queueManagementService.requireRemovePermission(roomId, item, actor);

        queueItemRepository.delete(item);
        queueItemRepository.flush();

        List<QueueItem> remaining = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);
        queueOrderingService.recalculatePositions(remaining);
        queueItemRepository.saveAll(remaining);

        QueueResponse response = buildQueueResponse(roomId);
        queueBroadcastService.broadcastQueueEvent(roomId, "QUEUE_ITEM_REMOVED", response);
        return response;
    }

    @Transactional
    public QueueResponse reorderQueue(UUID roomId, ReorderQueueRequest request, AuthenticatedUser actor) {
        queueManagementService.requireActiveRoom(roomId);
        queueManagementService.requireDjOrHostPermission(roomId, actor);

        List<QueueItem> upcoming = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);

        List<QueueItem> reordered;
        if (request.itemIds() != null && !request.itemIds().isEmpty()) {
            reordered = queueOrderingService.reorderByIds(upcoming, request.itemIds());
        } else if (request.itemId() != null && request.targetPosition() != null) {
            reordered = queueOrderingService.moveItem(upcoming, request.itemId(), request.targetPosition());
        } else {
            throw new BadRequestException("INVALID_REORDER_REQUEST", "Provide itemIds or itemId with targetPosition");
        }

        queueItemRepository.saveAll(reordered);

        QueueResponse response = buildQueueResponse(roomId);
        queueBroadcastService.broadcastQueueEvent(roomId, "QUEUE_REORDERED", response);
        return response;
    }

    @Transactional
    public QueueResponse advanceQueue(UUID roomId, AdvanceQueueRequest request, AuthenticatedUser actor) {
        queueManagementService.requireActiveRoom(roomId);
        queueManagementService.requireDjOrHostPermission(roomId, actor);

        Optional<QueueItem> currentPlayingOpt = queueItemRepository
                .findFirstByRoomIdAndStatusOrderByPlayedAtDesc(roomId, QueueItemStatus.PLAYING);

        // Idempotency guard against duplicate end-of-track triggers from multiple authorized tabs
        if (request != null && request.expectedCurrentItemId() != null) {
            boolean matchesCurrent = currentPlayingOpt
                    .map(cur -> cur.getId().equals(request.expectedCurrentItemId()))
                    .orElse(false);
            if (!matchesCurrent) {
                return buildQueueResponse(roomId);
            }
        }

        Instant now = Instant.now();
        boolean skipped = request != null && request.skipped();

        currentPlayingOpt.ifPresent(current -> {
            current.setStatus(skipped ? QueueItemStatus.SKIPPED : QueueItemStatus.PLAYED);
            current.setPosition(-1);
            current.setPlayedAt(now);
            queueItemRepository.save(current);
        });

        List<QueueItem> upcoming = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);

        if (!upcoming.isEmpty()) {
            QueueItem next = upcoming.getFirst();
            next.setStatus(QueueItemStatus.PLAYING);
            next.setPosition(-1);
            next.setPlayedAt(now);
            queueItemRepository.save(next);

            List<QueueItem> rest = upcoming.subList(1, upcoming.size());
            queueOrderingService.recalculatePositions(rest);
            queueItemRepository.saveAll(rest);

            syncPlaybackToTrack(roomId, next.getTrack(), PlaybackStatus.PLAYING, actor);
        } else {
            pausePlaybackAtEnd(roomId, actor);
        }

        QueueResponse response = buildQueueResponse(roomId);
        queueBroadcastService.broadcastQueueEvent(roomId, "QUEUE_ADVANCED", response);
        return response;
    }

    private void syncPlaybackToTrack(UUID roomId, Track track, PlaybackStatus status, AuthenticatedUser actor) {
        long nowMs = Instant.now().toEpochMilli();
        PlaybackState state = playbackStateRepository.findWithLockByRoomId(roomId)
                .orElseGet(() -> {
                    PlaybackState created = new PlaybackState();
                    created.setRoomId(roomId);
                    created.setSequenceNumber(0L);
                    created.setPlaybackRate(1.0);
                    return created;
                });

        state.setCurrentTrackId(track.getId());
        state.setTrackTitle(track.getTitle());
        state.setTrackArtist(track.getArtist());
        state.setTrackAudioUrl(track.getAudioUrl());
        state.setTrackArtworkUrl(track.getArtworkUrl());
        state.setTrackDurationSeconds(track.getDurationSeconds());
        state.setTrackLicenseInfo(track.getLicenseInfo());
        state.setStatus(status);
        state.setPositionSeconds(0.0);
        state.setServerTimestamp(nowMs);
        state.setSequenceNumber(state.getSequenceNumber() + 1);
        PlaybackState saved = playbackStateRepository.save(state);

        PlaybackStateResponse response = playbackSyncService.toResponse(saved, nowMs);
        playbackBroadcastService.broadcastPlaybackEvent(
                roomId,
                "TRACK_CHANGED",
                PlaybackCommandType.TRACK_CHANGE,
                actor,
                response
        );
        playbackBroadcastService.broadcastPlaybackEvent(
                roomId,
                "PLAYBACK_STATE_UPDATED",
                PlaybackCommandType.TRACK_CHANGE,
                actor,
                response
        );
    }

    private void pausePlaybackAtEnd(UUID roomId, AuthenticatedUser actor) {
        playbackStateRepository.findWithLockByRoomId(roomId).ifPresent(state -> {
            long nowMs = Instant.now().toEpochMilli();
            state.setStatus(PlaybackStatus.PAUSED);
            state.setPositionSeconds(0.0);
            state.setServerTimestamp(nowMs);
            state.setSequenceNumber(state.getSequenceNumber() + 1);
            PlaybackState saved = playbackStateRepository.save(state);

            PlaybackStateResponse response = playbackSyncService.toResponse(saved, nowMs);
            playbackBroadcastService.broadcastPlaybackEvent(
                    roomId,
                    "PAUSE",
                    PlaybackCommandType.PAUSE,
                    actor,
                    response
            );
            playbackBroadcastService.broadcastPlaybackEvent(
                    roomId,
                    "PLAYBACK_STATE_UPDATED",
                    PlaybackCommandType.PAUSE,
                    actor,
                    response
            );
        });
    }

    private QueueResponse buildQueueResponse(UUID roomId) {
        QueueItem current = queueItemRepository
                .findFirstByRoomIdAndStatusOrderByPlayedAtDesc(roomId, QueueItemStatus.PLAYING)
                .orElse(null);
        List<QueueItem> upcoming = queueItemRepository
                .findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(roomId, QueueItemStatus.QUEUED);
        List<QueueItem> history = queueItemRepository
                .findTop10ByRoomIdAndStatusInOrderByPlayedAtDesc(
                        roomId,
                        List.of(QueueItemStatus.PLAYED, QueueItemStatus.SKIPPED)
                );
        return queueMapper.toQueueResponse(roomId, current, upcoming, history);
    }
}
