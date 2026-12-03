package com.listeningroom.features.voting.entity;

import com.listeningroom.features.voting.enums.VoteStatus;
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
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(
        name = "votes",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_votes_round_member", columnNames = {"round_id", "member_id"})
        },
        indexes = {
                @Index(name = "idx_votes_room_track", columnList = "room_id, track_id"),
                @Index(name = "idx_votes_round_status", columnList = "round_id, vote_status")
        }
)
public class Vote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private VotingRound round;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "voter_display_name", nullable = false, length = 50)
    private String voterDisplayName;

    @Column(name = "track_id", nullable = false)
    private UUID trackId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vote_status", nullable = false, length = 16)
    private VoteStatus voteStatus = VoteStatus.SKIP;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public VotingRound getRound() {
        return round;
    }

    public void setRound(VotingRound round) {
        this.round = round;
    }

    public UUID getRoomId() {
        return roomId;
    }

    public void setRoomId(UUID roomId) {
        this.roomId = roomId;
    }

    public UUID getMemberId() {
        return memberId;
    }

    public void setMemberId(UUID memberId) {
        this.memberId = memberId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getVoterDisplayName() {
        return voterDisplayName;
    }

    public void setVoterDisplayName(String voterDisplayName) {
        this.voterDisplayName = voterDisplayName;
    }

    public UUID getTrackId() {
        return trackId;
    }

    public void setTrackId(UUID trackId) {
        this.trackId = trackId;
    }

    public VoteStatus getVoteStatus() {
        return voteStatus;
    }

    public void setVoteStatus(VoteStatus voteStatus) {
        this.voteStatus = voteStatus;
    }
}
