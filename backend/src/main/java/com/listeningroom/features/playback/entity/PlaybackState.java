package com.listeningroom.features.playback.entity;

import com.listeningroom.features.playback.enums.PlaybackStatus;
import com.listeningroom.shared.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

@Entity
@Table(
        name = "playback_states",
        indexes = {
                @Index(name = "idx_playback_states_room_id", columnList = "room_id", unique = true)
        }
)
public class PlaybackState extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "room_id", nullable = false, unique = true)
    private UUID roomId;

    @Column(name = "current_track_id")
    private UUID currentTrackId;

    @Column(name = "track_title", length = 160)
    private String trackTitle;

    @Column(name = "track_artist", length = 120)
    private String trackArtist;

    @Column(name = "track_audio_url", length = 512)
    private String trackAudioUrl;

    @Column(name = "track_artwork_url", length = 512)
    private String trackArtworkUrl;

    @Column(name = "track_duration_seconds", nullable = false)
    private double trackDurationSeconds = 0.0;

    @Column(name = "track_license_info", length = 255)
    private String trackLicenseInfo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private PlaybackStatus status = PlaybackStatus.IDLE;

    @Column(name = "position_seconds", nullable = false)
    private double positionSeconds = 0.0;

    @Column(name = "server_timestamp", nullable = false)
    private long serverTimestamp;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber = 0L;

    @Column(name = "playback_rate", nullable = false)
    private double playbackRate = 1.0;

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

    public UUID getCurrentTrackId() {
        return currentTrackId;
    }

    public void setCurrentTrackId(UUID currentTrackId) {
        this.currentTrackId = currentTrackId;
    }

    public String getTrackTitle() {
        return trackTitle;
    }

    public void setTrackTitle(String trackTitle) {
        this.trackTitle = trackTitle;
    }

    public String getTrackArtist() {
        return trackArtist;
    }

    public void setTrackArtist(String trackArtist) {
        this.trackArtist = trackArtist;
    }

    public String getTrackAudioUrl() {
        return trackAudioUrl;
    }

    public void setTrackAudioUrl(String trackAudioUrl) {
        this.trackAudioUrl = trackAudioUrl;
    }

    public String getTrackArtworkUrl() {
        return trackArtworkUrl;
    }

    public void setTrackArtworkUrl(String trackArtworkUrl) {
        this.trackArtworkUrl = trackArtworkUrl;
    }

    public double getTrackDurationSeconds() {
        return trackDurationSeconds;
    }

    public void setTrackDurationSeconds(double trackDurationSeconds) {
        this.trackDurationSeconds = trackDurationSeconds;
    }

    public String getTrackLicenseInfo() {
        return trackLicenseInfo;
    }

    public void setTrackLicenseInfo(String trackLicenseInfo) {
        this.trackLicenseInfo = trackLicenseInfo;
    }

    public PlaybackStatus getStatus() {
        return status;
    }

    public void setStatus(PlaybackStatus status) {
        this.status = status;
    }

    public double getPositionSeconds() {
        return positionSeconds;
    }

    public void setPositionSeconds(double positionSeconds) {
        this.positionSeconds = positionSeconds;
    }

    public long getServerTimestamp() {
        return serverTimestamp;
    }

    public void setServerTimestamp(long serverTimestamp) {
        this.serverTimestamp = serverTimestamp;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public double getPlaybackRate() {
        return playbackRate;
    }

    public void setPlaybackRate(double playbackRate) {
        this.playbackRate = playbackRate;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
