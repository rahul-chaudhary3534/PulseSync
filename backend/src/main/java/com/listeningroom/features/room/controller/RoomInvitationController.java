package com.listeningroom.features.room.controller;

import com.listeningroom.features.room.dto.CreateInvitationRequest;
import com.listeningroom.features.room.dto.InvitationPreviewResponse;
import com.listeningroom.features.room.dto.InvitationResponse;
import com.listeningroom.features.room.service.RoomInvitationService;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class RoomInvitationController {

    private final RoomInvitationService invitationService;

    public RoomInvitationController(RoomInvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/rooms/{roomId}/invitations")
    public ResponseEntity<ApiResponse<InvitationResponse>> createInvitation(
            @PathVariable UUID roomId,
            @Valid @RequestBody(required = false) CreateInvitationRequest request
    ) {
        InvitationResponse invitation = invitationService.createInvitation(roomId, request, SecurityUtils.currentUser());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Invitation created", invitation));
    }

    @GetMapping("/rooms/{roomId}/invitations")
    public ApiResponse<List<InvitationResponse>> listInvitations(@PathVariable UUID roomId) {
        return ApiResponse.ok(invitationService.listInvitations(roomId, SecurityUtils.currentUser()));
    }

    @DeleteMapping("/rooms/{roomId}/invitations/{invitationId}")
    public ApiResponse<Void> revokeInvitation(
            @PathVariable UUID roomId,
            @PathVariable UUID invitationId
    ) {
        invitationService.revokeInvitation(roomId, invitationId, SecurityUtils.currentUser());
        return ApiResponse.ok("Invitation revoked", null);
    }

    @GetMapping("/invitations/{token}")
    public ApiResponse<InvitationPreviewResponse> previewInvitation(@PathVariable String token) {
        return ApiResponse.ok(invitationService.previewInvitation(token));
    }
}
