package com.listeningroom.features.queue.entity;

import com.listeningroom.features.queue.enums.QueueItemStatus;
import com.listeningroom.shared.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "queue_items",
        indexes = {
                @Index(name = "idx_queue_items_room_status_pos", columnList = "room_id, status, position")
        }
)
public class QueueItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "track_id", nullable = false)
    private Track track;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "added_by_user_id", nullable = false)
    private UUID addedByUserId;

    @Column(name = "added_by_name", nullable = false, length = 50)
    private String addedByName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QueueItemStatus status;

    @Column(name = "played_at")
    private Instant playedAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getRoomId() {
        return roomId;
    }

    public void setRoomId(UUID roomId) {
        this.roomId = roomId;
    }

    public Track getTrack() {
        return track;
    }

    public void setTrack(Track track) {
        this.track = track;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public UUID getAddedByUserId() {
        return addedByUserId;
    }

    public void setAddedByUserId(UUID addedByUserId) {
        this.addedByUserId = addedByUserId;
    }

    public String getAddedByName() {
        return addedByName;
    }

    public void setAddedByName(String addedByName) {
        this.addedByName = addedByName;
    }

    public QueueItemStatus getStatus() {
        return status;
    }

    public void setStatus(QueueItemStatus status) {
        this.status = status;
    }

    public Instant getPlayedAt() {
        return playedAt;
    }

    public void setPlayedAt(Instant playedAt) {
        this.playedAt = playedAt;
    }
}
