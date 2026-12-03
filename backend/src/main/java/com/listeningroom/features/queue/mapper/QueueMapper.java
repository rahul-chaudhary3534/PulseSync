package com.listeningroom.features.queue.mapper;

import com.listeningroom.features.queue.dto.QueueItemResponse;
import com.listeningroom.features.queue.dto.QueueResponse;
import com.listeningroom.features.queue.dto.TrackResponse;
import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.features.queue.entity.Track;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class QueueMapper {

    public TrackResponse toTrackResponse(Track track) {
        return new TrackResponse(
                track.getId(),
                track.getTitle(),
                track.getArtist(),
                track.getAlbum(),
                track.getDurationSeconds(),
                track.getAudioUrl(),
                track.getArtworkUrl(),
                track.getSource(),
                track.getLicenseInfo(),
                track.isAvailable()
        );
    }

    public QueueItemResponse toQueueItemResponse(QueueItem item) {
        return new QueueItemResponse(
                item.getId(),
                item.getRoomId(),
                toTrackResponse(item.getTrack()),
                item.getPosition(),
                item.getAddedByUserId(),
                item.getAddedByName(),
                item.getStatus(),
                item.getCreatedAt(),
                item.getPlayedAt()
        );
    }

    public QueueResponse toQueueResponse(
            UUID roomId,
            QueueItem currentItem,
            List<QueueItem> upcoming,
            List<QueueItem> history
    ) {
        List<QueueItemResponse> upcomingDtos = upcoming.stream().map(this::toQueueItemResponse).toList();
        return new QueueResponse(
                roomId,
                currentItem != null ? toQueueItemResponse(currentItem) : null,
                upcomingDtos,
                history.stream().map(this::toQueueItemResponse).toList(),
                upcomingDtos.size()
        );
    }
}
