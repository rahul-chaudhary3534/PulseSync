package com.listeningroom.features.queue.entity;

import com.listeningroom.shared.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(
        name = "tracks",
        indexes = {
                @Index(name = "idx_tracks_title", columnList = "title"),
                @Index(name = "idx_tracks_artist", columnList = "artist")
        }
)
public class Track extends BaseEntity {

    @Id
    private UUID id;

    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @Column(name = "artist", nullable = false, length = 120)
    private String artist;

    @Column(name = "album", length = 120)
    private String album;

    @Column(name = "duration_seconds", nullable = false)
    private double durationSeconds;

    @Column(name = "audio_url", nullable = false, length = 512)
    private String audioUrl;

    @Column(name = "artwork_url", length = 512)
    private String artworkUrl;

    @Column(name = "source", nullable = false, length = 80)
    private String source;

    @Column(name = "license_info", nullable = false, length = 255)
    private String licenseInfo;

    @Column(name = "available", nullable = false)
    private boolean available = true;

    @PrePersist
    void ensureId() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getArtist() {
        return artist;
    }

    public void setArtist(String artist) {
        this.artist = artist;
    }

    public String getAlbum() {
        return album;
    }

    public void setAlbum(String album) {
        this.album = album;
    }

    public double getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(double durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
    }

    public String getArtworkUrl() {
        return artworkUrl;
    }

    public void setArtworkUrl(String artworkUrl) {
        this.artworkUrl = artworkUrl;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getLicenseInfo() {
        return licenseInfo;
    }

    public void setLicenseInfo(String licenseInfo) {
        this.licenseInfo = licenseInfo;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}
