package com.listeningroom.features.room.service;

import com.listeningroom.features.room.dto.CreateInvitationRequest;
import com.listeningroom.features.room.dto.InvitationPreviewResponse;
import com.listeningroom.features.room.dto.InvitationResponse;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.entity.RoomInvitation;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.mapper.RoomMapper;
import com.listeningroom.features.room.repository.RoomInvitationRepository;
import com.listeningroom.shared.config.AppProperties;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class RoomInvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RoomInvitationRepository invitationRepository;
    private final RoomAccessService roomAccessService;
    private final RoomMapper roomMapper;
    private final AppProperties appProperties;

    public RoomInvitationService(
            RoomInvitationRepository invitationRepository,
            RoomAccessService roomAccessService,
            RoomMapper roomMapper,
            AppProperties appProperties
    ) {
        this.invitationRepository = invitationRepository;
        this.roomAccessService = roomAccessService;
        this.roomMapper = roomMapper;
        this.appProperties = appProperties;
    }

    @Transactional
    public InvitationResponse createInvitation(
            UUID roomId,
            CreateInvitationRequest request,
            AuthenticatedUser actor
    ) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        if (!actor.admin()) {
            Member member = roomAccessService.requireActiveMember(roomId, actor.userId());
            if (room.getVisibility() == RoomVisibility.PRIVATE && member.getRole() != MemberRole.HOST) {
                throw new ForbiddenException("HOST_REQUIRED", "Only the host can create invitations for a private room");
            }
            if (member.getRole() != MemberRole.HOST && member.getRole() != MemberRole.DJ) {
                throw new ForbiddenException("INSUFFICIENT_ROLE", "Only the host or a DJ can generate invite links");
            }
        }

        int hours = (request != null && request.expiresInHours() != null)
                ? request.expiresInHours()
                : appProperties.getRoom().getDefaultInviteExpirationHours();

        RoomInvitation invitation = new RoomInvitation();
        invitation.setRoom(room);
        invitation.setToken(generateOpaqueToken());
        invitation.setCreatedBy(actor.userId());
        invitation.setExpiresAt(Instant.now().plus(hours, ChronoUnit.HOURS));
        invitation.setMaxUses(request != null ? request.maxUses() : null);
        invitation.setUseCount(0);
        invitation.setRevoked(false);

        return roomMapper.toInvitationResponse(invitationRepository.save(invitation));
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listInvitations(UUID roomId, AuthenticatedUser actor) {
        Room room = roomAccessService.requireRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, actor);
        return invitationRepository.findByRoomIdOrderByCreatedAtDesc(roomId).stream()
                .map(roomMapper::toInvitationResponse)
                .toList();
    }

    @Transactional
    public void revokeInvitation(UUID roomId, UUID invitationId, AuthenticatedUser actor) {
        Room room = roomAccessService.requireRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, actor);

        RoomInvitation invitation = invitationRepository.findById(invitationId)
                .filter(inv -> inv.getRoom().getId().equals(roomId))
                .orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found for this room"));

        invitation.setRevoked(true);
        invitationRepository.save(invitation);
    }

    @Transactional(readOnly = true)
    public InvitationPreviewResponse previewInvitation(String token) {
        RoomInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation link is invalid"));

        Room room = invitation.getRoom();
        String reason = null;
        boolean valid = true;

        if (invitation.isRevoked()) {
            valid = false;
            reason = "This invitation has been revoked";
        } else if (invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(Instant.now())) {
            valid = false;
            reason = "This invitation has expired";
        } else if (invitation.getMaxUses() != null && invitation.getUseCount() >= invitation.getMaxUses()) {
            valid = false;
            reason = "This invitation has reached its maximum number of uses";
        } else if (room.getStatus() == RoomStatus.CLOSED) {
            valid = false;
            reason = "This listening room is closed";
        }

        // Note: roomCode and member details are intentionally omitted from public invitation preview
        return new InvitationPreviewResponse(
                room.getId(),
                room.getName(),
                room.getVisibility(),
                room.getStatus(),
                valid,
                invitation.getExpiresAt(),
                reason
        );
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
