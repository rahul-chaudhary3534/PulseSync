package com.listeningroom.features.playback.dto;

import com.listeningroom.features.playback.enums.PlaybackStatus;

import java.util.UUID;

public record PlaybackStateResponse(
        UUID roomId,
        UUID trackId,
        String trackTitle,
        String trackArtist,
        String trackAudioUrl,
        String trackArtworkUrl,
        double trackDurationSeconds,
        String trackLicenseInfo,
        PlaybackStatus playbackStatus,
        double positionSeconds,
        long serverTimestamp,
        long sequenceNumber,
        double playbackRate,
        double computedCurrentPositionSeconds
) {
}
