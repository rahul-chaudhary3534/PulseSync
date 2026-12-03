package com.listeningroom.features.queue.service;

import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.shared.exception.BadRequestException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class QueueOrderingService {

    public void recalculatePositions(List<QueueItem> upcoming) {
        for (int i = 0; i < upcoming.size(); i++) {
            upcoming.get(i).setPosition(i);
        }
    }

    public List<QueueItem> reorderByIds(List<QueueItem> upcoming, List<UUID> requestedIds) {
        if (requestedIds == null || requestedIds.size() != upcoming.size()) {
            throw new BadRequestException(
                    "INVALID_QUEUE_ORDER",
                    "Reorder list must contain every upcoming queued track exactly once"
            );
        }

        Set<UUID> uniqueIds = new HashSet<>(requestedIds);
        if (uniqueIds.size() != requestedIds.size()) {
            throw new BadRequestException("INVALID_QUEUE_ORDER", "Duplicate queue item IDs in reorder request");
        }

        Map<UUID, QueueItem> byId = new HashMap<>();
        for (QueueItem item : upcoming) {
            byId.put(item.getId(), item);
        }

        List<QueueItem> reordered = new ArrayList<>(upcoming.size());
        for (int i = 0; i < requestedIds.size(); i++) {
            UUID id = requestedIds.get(i);
            QueueItem match = byId.get(id);
            if (match == null) {
                throw new BadRequestException("INVALID_QUEUE_ORDER", "Unknown or non-queued item ID: " + id);
            }
            match.setPosition(i);
            reordered.add(match);
        }
        return reordered;
    }

    public List<QueueItem> moveItem(List<QueueItem> upcoming, UUID itemId, int targetPosition) {
        if (targetPosition < 0 || targetPosition >= upcoming.size()) {
            throw new BadRequestException(
                    "INVALID_QUEUE_POSITION",
                    "Target position must be between 0 and " + Math.max(0, upcoming.size() - 1)
            );
        }

        List<QueueItem> mutable = new ArrayList<>(upcoming);
        int currentIndex = -1;
        for (int i = 0; i < mutable.size(); i++) {
            if (mutable.get(i).getId().equals(itemId)) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex == -1) {
            throw new BadRequestException("QUEUE_ITEM_NOT_QUEUED", "Item is not in the upcoming queue");
        }

        QueueItem moved = mutable.remove(currentIndex);
        mutable.add(targetPosition, moved);
        recalculatePositions(mutable);
        return mutable;
    }
}
