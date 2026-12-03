package com.listeningroom.features.playback.service;

import com.listeningroom.features.playback.dto.DemoTrackDto;
import com.listeningroom.features.playback.dto.PlaybackCommand;
import com.listeningroom.features.playback.dto.PlaybackStateResponse;
import com.listeningroom.features.playback.entity.PlaybackState;
import com.listeningroom.features.playback.enums.PlaybackCommandType;
import com.listeningroom.features.playback.enums.PlaybackStatus;
import com.listeningroom.features.playback.repository.PlaybackStateRepository;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PlaybackService {

    private final PlaybackStateRepository playbackStateRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final DemoTrackCatalog demoTrackCatalog;
    private final PlaybackSyncService playbackSyncService;
    private final PlaybackBroadcastService playbackBroadcastService;

    public PlaybackService(
            PlaybackStateRepository playbackStateRepository,
            RoomRepository roomRepository,
            MemberRepository memberRepository,
            DemoTrackCatalog demoTrackCatalog,
            PlaybackSyncService playbackSyncService,
            PlaybackBroadcastService playbackBroadcastService
    ) {
        this.playbackStateRepository = playbackStateRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.demoTrackCatalog = demoTrackCatalog;
        this.playbackSyncService = playbackSyncService;
        this.playbackBroadcastService = playbackBroadcastService;
    }

    @Transactional
    public PlaybackStateResponse getPlaybackState(UUID roomId, AuthenticatedUser user) {
        Room room = requireAccessibleRoom(roomId, user);
        PlaybackState state = playbackStateRepository.findByRoomId(room.getId())
                .orElseGet(() -> initializeRoomPlaybackState(room.getId()));
        long nowMs = Instant.now().toEpochMilli();
        return playbackSyncService.toResponse(state, nowMs);
    }

    @Transactional
    public PlaybackStateResponse executeCommand(
            UUID roomId,
            PlaybackCommand command,
            AuthenticatedUser actor
    ) {
        Room room = requireAccessibleRoom(roomId, actor);

        if (command.commandType() == PlaybackCommandType.SYNC_REQUEST) {
            PlaybackState current = playbackStateRepository.findByRoomId(roomId)
                    .orElseGet(() -> initializeRoomPlaybackState(roomId));
            long nowMs = Instant.now().toEpochMilli();
            PlaybackStateResponse response = playbackSyncService.toResponse(current, nowMs);
            playbackBroadcastService.broadcastPlaybackEvent(
                    roomId,
                    "SYNC_RESPONSE",
                    PlaybackCommandType.SYNC_REQUEST,
                    actor,
                    response
            );
            return response;
        }

        if (room.getStatus() == RoomStatus.CLOSED) {
            throw new ConflictException("ROOM_CLOSED", "Cannot control playback in a closed room");
        }

        requirePlaybackControlPermission(roomId, actor);

        PlaybackState state = playbackStateRepository.findWithLockByRoomId(roomId)
                .orElseGet(() -> initializeRoomPlaybackState(roomId));

        if (playbackSyncService.isStaleClientSequence(command.clientSequenceNumber(), state.getSequenceNumber())) {
            throw new ConflictException(
                    "STALE_PLAYBACK_EVENT",
                    "Stale playback command rejected; a newer playback state exists"
            );
        }

        long nowMs = Instant.now().toEpochMilli();
        double livePosition = playbackSyncService.computeCurrentPositionSeconds(state, nowMs);
        String eventType;

        switch (command.commandType()) {
            case PLAY, RESUME -> {
                if (command.trackId() != null && !command.trackId().equals(state.getCurrentTrackId())) {
                    applyTrackMetadata(state, requireTrack(command.trackId()));
                    livePosition = 0.0;
                }
                if (command.positionSeconds() != null) {
                    validateSeekPosition(command.positionSeconds(), state.getTrackDurationSeconds());
                    state.setPositionSeconds(command.positionSeconds());
                } else {
                    state.setPositionSeconds(livePosition);
                }
                state.setStatus(PlaybackStatus.PLAYING);
                eventType = "PLAY";
            }
            case PAUSE -> {
                double pausePos = command.positionSeconds() != null ? command.positionSeconds() : livePosition;
                validateSeekPosition(pausePos, state.getTrackDurationSeconds());
                state.setPositionSeconds(pausePos);
                state.setStatus(PlaybackStatus.PAUSED);
                eventType = "PAUSE";
            }
            case SEEK -> {
                if (command.positionSeconds() == null) {
                    throw new BadRequestException("SEEK_POSITION_REQUIRED", "Seek position in seconds is required");
                }
                validateSeekPosition(command.positionSeconds(), state.getTrackDurationSeconds());
                state.setPositionSeconds(command.positionSeconds());
                eventType = "SEEK";
            }
            case TRACK_CHANGE -> {
                if (command.trackId() == null) {
                    throw new BadRequestException("TRACK_ID_REQUIRED", "Track ID is required to change track");
                }
                DemoTrackDto nextTrack = requireTrack(command.trackId());
                applyTrackMetadata(state, nextTrack);
                state.setPositionSeconds(0.0);
                state.setStatus(PlaybackStatus.PLAYING);
                eventType = "TRACK_CHANGED";
            }
            default -> throw new BadRequestException("UNSUPPORTED_COMMAND", "Unsupported playback command");
        }

        if (command.playbackRate() != null) {
            if (command.playbackRate() < 0.5 || command.playbackRate() > 2.0) {
                throw new BadRequestException("INVALID_PLAYBACK_RATE", "Playback rate must be between 0.5 and 2.0");
            }
            state.setPlaybackRate(command.playbackRate());
        }

        state.setServerTimestamp(nowMs);
        state.setSequenceNumber(state.getSequenceNumber() + 1);
        PlaybackState saved = playbackStateRepository.save(state);

        PlaybackStateResponse response = playbackSyncService.toResponse(saved, nowMs);
        playbackBroadcastService.broadcastPlaybackEvent(roomId, eventType, command.commandType(), actor, response);
        playbackBroadcastService.broadcastPlaybackEvent(
                roomId,
                "PLAYBACK_STATE_UPDATED",
                command.commandType(),
                actor,
                response
        );
        return response;
    }

    public List<DemoTrackDto> listDemoTracks() {
        return demoTrackCatalog.listTracks();
    }

    private PlaybackState initializeRoomPlaybackState(UUID roomId) {
        DemoTrackDto defaultTrack = demoTrackCatalog.defaultTrack();
        PlaybackState state = new PlaybackState();
        state.setRoomId(roomId);
        applyTrackMetadata(state, defaultTrack);
        state.setStatus(PlaybackStatus.IDLE);
        state.setPositionSeconds(0.0);
        state.setServerTimestamp(Instant.now().toEpochMilli());
        state.setSequenceNumber(1L);
        state.setPlaybackRate(1.0);
        return playbackStateRepository.save(state);
    }

    private void applyTrackMetadata(PlaybackState state, DemoTrackDto track) {
        state.setCurrentTrackId(track.id());
        state.setTrackTitle(track.title());
        state.setTrackArtist(track.artist());
        state.setTrackAudioUrl(track.audioUrl());
        state.setTrackArtworkUrl(track.artworkUrl());
        state.setTrackDurationSeconds(track.durationSeconds());
        state.setTrackLicenseInfo(track.licenseInfo());
    }

    private DemoTrackDto requireTrack(UUID trackId) {
        return demoTrackCatalog.findById(trackId)
                .orElseThrow(() -> new ResourceNotFoundException("TRACK_NOT_FOUND", "Track not found in catalog"));
    }

    private void validateSeekPosition(double positionSeconds, double durationSeconds) {
        if (Double.isNaN(positionSeconds) || Double.isInfinite(positionSeconds) || positionSeconds < 0.0) {
            throw new BadRequestException("INVALID_SEEK_POSITION", "Seek position must be a non-negative number");
        }
        if (durationSeconds > 0.0 && positionSeconds > durationSeconds) {
            throw new BadRequestException(
                    "INVALID_SEEK_POSITION",
                    "Seek position exceeds track duration (" + durationSeconds + "s)"
            );
        }
    }

    private Room requireAccessibleRoom(UUID roomId, AuthenticatedUser user) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "Listening room not found"));

        if (room.getVisibility() == RoomVisibility.PRIVATE && !user.admin()) {
            memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, user.userId(), MembershipStatus.ACTIVE)
                    .orElseThrow(() -> new ForbiddenException("PRIVATE_ROOM", "You must be an active member of this room"));
        }
        return room;
    }

    private void requirePlaybackControlPermission(UUID roomId, AuthenticatedUser actor) {
        if (actor.admin()) {
            return;
        }
        Member member = memberRepository
                .findByRoomIdAndUserIdAndMembershipStatus(roomId, actor.userId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ForbiddenException("NOT_ROOM_MEMBER", "You must be an active room member"));

        if (member.getRole() != MemberRole.HOST && member.getRole() != MemberRole.DJ) {
            throw new ForbiddenException(
                    "PLAYBACK_CONTROL_FORBIDDEN",
                    "Only the room Host or an authorized DJ can control playback"
            );
        }
    }
}
