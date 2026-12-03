package com.listeningroom.features.queue.repository;

import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.features.queue.enums.QueueItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QueueItemRepository extends JpaRepository<QueueItem, UUID> {

    List<QueueItem> findByRoomIdAndStatusOrderByPositionAscCreatedAtAsc(UUID roomId, QueueItemStatus status);

    Optional<QueueItem> findFirstByRoomIdAndStatusOrderByPlayedAtDesc(UUID roomId, QueueItemStatus status);

    List<QueueItem> findTop10ByRoomIdAndStatusInOrderByPlayedAtDesc(UUID roomId, Collection<QueueItemStatus> statuses);

    boolean existsByRoomIdAndTrackIdAndStatusIn(UUID roomId, UUID trackId, Collection<QueueItemStatus> statuses);

    Optional<QueueItem> findByIdAndRoomId(UUID id, UUID roomId);
}
