package com.listeningroom.features.playback.controller;

import com.listeningroom.features.playback.dto.ClockSyncRequest;
import com.listeningroom.features.playback.dto.ClockSyncResponse;
import com.listeningroom.features.playback.dto.DemoTrackDto;
import com.listeningroom.features.playback.dto.PlaybackCommand;
import com.listeningroom.features.playback.dto.PlaybackStateResponse;
import com.listeningroom.features.playback.enums.PlaybackCommandType;
import com.listeningroom.features.playback.service.ClockSyncService;
import com.listeningroom.features.playback.service.PlaybackService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rooms/{roomId}/playback")
public class PlaybackController {

    private final PlaybackService playbackService;
    private final ClockSyncService clockSyncService;

    public PlaybackController(PlaybackService playbackService, ClockSyncService clockSyncService) {
        this.playbackService = playbackService;
        this.clockSyncService = clockSyncService;
    }

    @GetMapping
    public ApiResponse<PlaybackStateResponse> getPlaybackState(@PathVariable UUID roomId) {
        return ApiResponse.ok(playbackService.getPlaybackState(roomId, SecurityUtils.currentUser()));
    }

    @PostMapping("/command")
    public ApiResponse<PlaybackStateResponse> executeCommand(
            @PathVariable UUID roomId,
            @Valid @RequestBody PlaybackCommand command
    ) {
        return ApiResponse.ok(
                "Playback state updated",
                playbackService.executeCommand(roomId, command, SecurityUtils.currentUser())
        );
    }

    @PostMapping("/sync")
    public ApiResponse<PlaybackStateResponse> requestSync(@PathVariable UUID roomId) {
        PlaybackCommand syncCommand = new PlaybackCommand(
                PlaybackCommandType.SYNC_REQUEST,
                null,
                null,
                null,
                null
        );
        return ApiResponse.ok(
                "Playback state synchronized",
                playbackService.executeCommand(roomId, syncCommand, SecurityUtils.currentUser())
        );
    }

    @GetMapping("/tracks")
    public ApiResponse<List<DemoTrackDto>> listDemoTracks(@PathVariable UUID roomId) {
        playbackService.getPlaybackState(roomId, SecurityUtils.currentUser());
        return ApiResponse.ok(playbackService.listDemoTracks());
    }

    @PostMapping("/clock")
    public ApiResponse<ClockSyncResponse> syncClockPost(
            @PathVariable UUID roomId,
            @Valid @RequestBody ClockSyncRequest request
    ) {
        return ApiResponse.ok(clockSyncService.synchronize(request.clientSendTimeMs()));
    }

    @GetMapping("/clock")
    public ApiResponse<ClockSyncResponse> syncClockGet(
            @PathVariable UUID roomId,
            @RequestParam(name = "clientSendTimeMs", required = false) Long clientSendTimeMs
    ) {
        long sendTime = clientSendTimeMs != null ? clientSendTimeMs : Instant.now().toEpochMilli();
        return ApiResponse.ok(clockSyncService.synchronize(sendTime));
    }

    @MessageMapping("/rooms/{roomId}/playback")
    public void handleStompCommand(
            @DestinationVariable UUID roomId,
            PlaybackCommand command,
            Principal principal
    ) {
        if (command == null || command.commandType() == null) {
            return;
        }
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof AuthenticatedUser user) {
            playbackService.executeCommand(roomId, command, user);
        }
    }
}
