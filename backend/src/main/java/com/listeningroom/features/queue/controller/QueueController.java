package com.listeningroom.features.queue.controller;

import com.listeningroom.features.queue.dto.AddTrackRequest;
import com.listeningroom.features.queue.dto.AdvanceQueueRequest;
import com.listeningroom.features.queue.dto.QueueResponse;
import com.listeningroom.features.queue.dto.ReorderQueueRequest;
import com.listeningroom.features.queue.dto.TrackResponse;
import com.listeningroom.features.queue.service.AudioStorageService;
import com.listeningroom.features.queue.service.QueueManagementService;
import com.listeningroom.features.queue.service.QueueService;
import com.listeningroom.features.queue.service.TrackCatalogService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rooms/{roomId}/queue")
public class QueueController {

    private final QueueService queueService;
    private final TrackCatalogService trackCatalogService;
    private final QueueManagementService queueManagementService;
    private final AudioStorageService audioStorageService;

    public QueueController(
            QueueService queueService,
            TrackCatalogService trackCatalogService,
            QueueManagementService queueManagementService,
            AudioStorageService audioStorageService
    ) {
        this.queueService = queueService;
        this.trackCatalogService = trackCatalogService;
        this.queueManagementService = queueManagementService;
        this.audioStorageService = audioStorageService;
    }

    @GetMapping
    public ApiResponse<QueueResponse> getQueue(@PathVariable UUID roomId) {
        return ApiResponse.ok(queueService.getQueue(roomId, SecurityUtils.currentUser()));
    }

    @GetMapping("/tracks")
    public ApiResponse<List<TrackResponse>> searchCatalogTracks(
            @PathVariable UUID roomId,
            @RequestParam(name = "q", required = false) String query
    ) {
        queueManagementService.requireAccessibleRoom(roomId, SecurityUtils.currentUser());
        return ApiResponse.ok(trackCatalogService.searchTracks(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<QueueResponse>> addTrack(
            @PathVariable UUID roomId,
            @Valid @RequestBody AddTrackRequest request
    ) {
        QueueResponse updated = queueService.addTrack(roomId, request, SecurityUtils.currentUser());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Track added to queue", updated));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UploadTrackResponse>> uploadTrack(
            @PathVariable UUID roomId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "artist", required = false) String artist,
            @RequestParam(value = "durationSeconds", required = false, defaultValue = "180") double durationSeconds,
            @RequestParam(value = "autoQueue", required = false, defaultValue = "true") boolean autoQueue
    ) {
        AuthenticatedUser actor = SecurityUtils.currentUser();
        queueManagementService.requireActiveRoom(roomId);
        queueManagementService.requireAddPermission(roomId, actor);

        String storedFilename = audioStorageService.storeAudioFile(file);
        TrackResponse track = trackCatalogService.registerUploadedTrack(
                title,
                artist,
                durationSeconds,
                storedFilename,
                actor
        );
        QueueResponse queue = autoQueue
                ? queueService.addTrack(roomId, new AddTrackRequest(track.id()), actor)
                : queueService.getQueue(roomId, actor);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Audio track uploaded", new UploadTrackResponse(track, queue)));
    }

    public record UploadTrackResponse(TrackResponse track, QueueResponse queue) {
    }

    @PatchMapping("/reorder")
    public ApiResponse<QueueResponse> reorderQueue(
            @PathVariable UUID roomId,
            @RequestBody ReorderQueueRequest request
    ) {
        return ApiResponse.ok(
                "Queue order updated",
                queueService.reorderQueue(roomId, request, SecurityUtils.currentUser())
        );
    }

    @DeleteMapping("/{itemId}")
    public ApiResponse<QueueResponse> removeTrack(
            @PathVariable UUID roomId,
            @PathVariable UUID itemId
    ) {
        return ApiResponse.ok(
                "Track removed from queue",
                queueService.removeTrack(roomId, itemId, SecurityUtils.currentUser())
        );
    }

    @PostMapping("/advance")
    public ApiResponse<QueueResponse> advanceQueue(
            @PathVariable UUID roomId,
            @RequestBody(required = false) AdvanceQueueRequest request
    ) {
        return ApiResponse.ok(
                "Queue advanced",
                queueService.advanceQueue(roomId, request, SecurityUtils.currentUser())
        );
    }

    @MessageMapping("/rooms/{roomId}/queue")
    public void handleStompAddTrack(
            @DestinationVariable UUID roomId,
            AddTrackRequest request,
            Principal principal
    ) {
        if (request == null || request.trackId() == null) {
            return;
        }
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof AuthenticatedUser user) {
            queueService.addTrack(roomId, request, user);
        }
    }
}
