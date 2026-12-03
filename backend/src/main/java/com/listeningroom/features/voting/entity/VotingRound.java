package com.listeningroom.features.voting.entity;

import com.listeningroom.features.voting.enums.VotingRoundStatus;
import com.listeningroom.shared.common.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(
        name = "voting_rounds",
        indexes = {
                @Index(name = "idx_voting_rounds_room_status", columnList = "room_id, status"),
                @Index(name = "idx_voting_rounds_room_track", columnList = "room_id, track_id")
        }
)
public class VotingRound extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "track_id", nullable = false)
    private UUID trackId;

    @Column(name = "track_title", length = 160)
    private String trackTitle;

    @Column(name = "playback_sequence_number", nullable = false)
    private long playbackSequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private VotingRoundStatus status;

    @Column(name = "eligible_voter_count", nullable = false)
    private int eligibleVoterCount;

    @Column(name = "required_votes", nullable = false)
    private int requiredVotes;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "voting_round_eligible_voters",
            joinColumns = @JoinColumn(name = "round_id")
    )
    @Column(name = "user_id", nullable = false)
    private Set<UUID> eligibleUserIds = new HashSet<>();

    @Version
    private Long version;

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

    public UUID getTrackId() {
        return trackId;
    }

    public void setTrackId(UUID trackId) {
        this.trackId = trackId;
    }

    public String getTrackTitle() {
        return trackTitle;
    }

    public void setTrackTitle(String trackTitle) {
        this.trackTitle = trackTitle;
    }

    public long getPlaybackSequenceNumber() {
        return playbackSequenceNumber;
    }

    public void setPlaybackSequenceNumber(long playbackSequenceNumber) {
        this.playbackSequenceNumber = playbackSequenceNumber;
    }

    public VotingRoundStatus getStatus() {
        return status;
    }

    public void setStatus(VotingRoundStatus status) {
        this.status = status;
    }

    public int getEligibleVoterCount() {
        return eligibleVoterCount;
    }

    public void setEligibleVoterCount(int eligibleVoterCount) {
        this.eligibleVoterCount = eligibleVoterCount;
    }

    public int getRequiredVotes() {
        return requiredVotes;
    }

    public void setRequiredVotes(int requiredVotes) {
        this.requiredVotes = requiredVotes;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Set<UUID> getEligibleUserIds() {
        return eligibleUserIds;
    }

    public void setEligibleUserIds(Set<UUID> eligibleUserIds) {
        this.eligibleUserIds = eligibleUserIds;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
