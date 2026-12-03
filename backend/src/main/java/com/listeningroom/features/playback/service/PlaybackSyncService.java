package com.listeningroom.features.playback.service;

import com.listeningroom.features.playback.dto.PlaybackStateResponse;
import com.listeningroom.features.playback.entity.PlaybackState;
import com.listeningroom.features.playback.enums.PlaybackStatus;
import org.springframework.stereotype.Service;

@Service
public class PlaybackSyncService {

    public double computeCurrentPositionSeconds(PlaybackState state, long nowServerMs) {
        double basePosition = Math.max(0.0, state.getPositionSeconds());
        if (state.getStatus() != PlaybackStatus.PLAYING) {
            return clampToDuration(basePosition, state.getTrackDurationSeconds());
        }
        long elapsedMs = Math.max(0L, nowServerMs - state.getServerTimestamp());
        double advanced = basePosition + (elapsedMs / 1000.0) * state.getPlaybackRate();
        return clampToDuration(advanced, state.getTrackDurationSeconds());
    }

    public PlaybackStateResponse toResponse(PlaybackState state, long nowServerMs) {
        double computed = computeCurrentPositionSeconds(state, nowServerMs);
        return new PlaybackStateResponse(
                state.getRoomId(),
                state.getCurrentTrackId(),
                state.getTrackTitle(),
                state.getTrackArtist(),
                state.getTrackAudioUrl(),
                state.getTrackArtworkUrl(),
                state.getTrackDurationSeconds(),
                state.getTrackLicenseInfo(),
                state.getStatus(),
                state.getPositionSeconds(),
                state.getServerTimestamp(),
                state.getSequenceNumber(),
                state.getPlaybackRate(),
                computed
        );
    }

    public boolean isStaleClientSequence(Long clientSequenceNumber, long authoritativeSequence) {
        return clientSequenceNumber != null && clientSequenceNumber < authoritativeSequence;
    }

    private double clampToDuration(double position, double duration) {
        if (duration <= 0.0) {
            return Math.max(0.0, position);
        }
        return Math.min(Math.max(0.0, position), duration);
    }
}
