package com.listeningroom.features.room.service;

import com.listeningroom.features.room.dto.CreateRoomRequest;
import com.listeningroom.features.room.dto.JoinRoomRequest;
import com.listeningroom.features.room.dto.JoinRoomResponse;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.dto.UpdateRoomRequest;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.entity.RoomInvitation;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.mapper.RoomMapper;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomInvitationRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.config.AppProperties;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class RoomService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final RoomInvitationRepository invitationRepository;
    private final RoomAccessService roomAccessService;
    private final RoomMapper roomMapper;
    private final AppProperties appProperties;
    private final WebSocketEventPublisher eventPublisher;

    public RoomService(
            RoomRepository roomRepository,
            MemberRepository memberRepository,
            RoomInvitationRepository invitationRepository,
            RoomAccessService roomAccessService,
            RoomMapper roomMapper,
            AppProperties appProperties,
            WebSocketEventPublisher eventPublisher
    ) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.roomAccessService = roomAccessService;
        this.roomMapper = roomMapper;
        this.appProperties = appProperties;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RoomResponse createRoom(CreateRoomRequest request, AuthenticatedUser user) {
        int maxMembers = request.maxMembers() != null
                ? request.maxMembers()
                : appProperties.getRoom().getDefaultMaxMembers();

        Room room = new Room();
        room.setRoomCode(generateUniqueRoomCode());
        room.setName(request.name().trim());
        room.setDescription(request.description() != null ? request.description().trim() : null);
        room.setVisibility(request.visibility());
        room.setStatus(RoomStatus.ACTIVE);
        room.setMaxMembers(maxMembers);
        room.setHostUserId(user.userId());
        Room savedRoom = roomRepository.save(room);

        Instant now = Instant.now();
        Member host = new Member();
        host.setRoom(savedRoom);
        host.setUserId(user.userId());
        host.setDisplayName(user.displayName());
        host.setRole(MemberRole.HOST);
        host.setConnectionStatus(ConnectionStatus.ONLINE);
        host.setMembershipStatus(MembershipStatus.ACTIVE);
        host.setJoinedAt(now);
        host.setLastSeenAt(now);
        memberRepository.save(host);

        return roomMapper.toRoomResponse(savedRoom, 1L, 1L, MemberRole.HOST);
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> listRooms(String scope, AuthenticatedUser user) {
        String normalizedScope = scope == null ? "public" : scope.trim().toLowerCase(Locale.ROOT);

        return switch (normalizedScope) {
            case "joined" -> memberRepository
                    .findByUserIdAndMembershipStatusOrderByJoinedAtDesc(user.userId(), MembershipStatus.ACTIVE)
                    .stream()
                    .map(Member::getRoom)
                    .filter(r -> r.getStatus() == RoomStatus.ACTIVE)
                    .map(r -> toRoomResponseForUser(r, user))
                    .toList();
            case "recent" -> memberRepository
                    .findByUserIdOrderByUpdatedAtDesc(user.userId())
                    .stream()
                    .map(Member::getRoom)
                    .distinct()
                    .limit(10)
                    .map(r -> toRoomResponseForUser(r, user))
                    .toList();
            case "all" -> {
                if (user.admin()) {
                    yield roomRepository.findByStatusOrderByCreatedAtDesc(RoomStatus.ACTIVE).stream()
                            .map(r -> toRoomResponseForUser(r, user))
                            .toList();
                }
                Map<UUID, Room> combined = new LinkedHashMap<>();
                roomRepository.findByStatusAndVisibilityOrderByCreatedAtDesc(RoomStatus.ACTIVE, RoomVisibility.PUBLIC)
                        .forEach(r -> combined.put(r.getId(), r));
                memberRepository.findByUserIdAndMembershipStatusOrderByJoinedAtDesc(user.userId(), MembershipStatus.ACTIVE)
                        .stream()
                        .map(Member::getRoom)
                        .filter(r -> r.getStatus() == RoomStatus.ACTIVE)
                        .forEach(r -> combined.put(r.getId(), r));
                yield combined.values().stream()
                        .map(r -> toRoomResponseForUser(r, user))
                        .toList();
            }
            default -> roomRepository
                    .findByStatusAndVisibilityOrderByCreatedAtDesc(RoomStatus.ACTIVE, RoomVisibility.PUBLIC)
                    .stream()
                    .map(r -> toRoomResponseForUser(r, user))
                    .toList();
        };
    }

    @Transactional(readOnly = true)
    public RoomResponse getRoom(UUID roomId, AuthenticatedUser user) {
        Room room = roomAccessService.requireRoom(roomId);
        Optional<Member> membership = memberRepository.findByRoomIdAndUserId(roomId, user.userId());

        boolean isActiveMember = membership
                .map(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .orElse(false);

        if (room.getVisibility() == RoomVisibility.PRIVATE && !isActiveMember && !user.admin()) {
            throw new ForbiddenException("PRIVATE_ROOM", "You do not have access to this private room");
        }

        return toRoomResponseForUser(room, user);
    }

    @Transactional
    public RoomResponse updateRoom(UUID roomId, UpdateRoomRequest request, AuthenticatedUser user) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, user);

        long activeCount = memberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE);
        if (request.name() != null && !request.name().isBlank()) {
            room.setName(request.name().trim());
        }
        if (request.description() != null) {
            room.setDescription(request.description().isBlank() ? null : request.description().trim());
        }
        if (request.visibility() != null) {
            room.setVisibility(request.visibility());
        }
        if (request.maxMembers() != null) {
            if (request.maxMembers() < activeCount) {
                throw new BadRequestException(
                        "INVALID_MAX_MEMBERS",
                        "Maximum members cannot be less than current active members (" + activeCount + ")"
                );
            }
            room.setMaxMembers(request.maxMembers());
        }

        Room updated = roomRepository.save(room);
        RoomResponse response = toRoomResponseForUser(updated, user);

        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                "ROOM_UPDATED",
                Map.of("room", response)
        );
        return response;
    }

    @Transactional
    public JoinRoomResponse joinRoom(JoinRoomRequest request, AuthenticatedUser user) {
        boolean hasToken = request.invitationToken() != null && !request.invitationToken().isBlank();
        boolean hasCode = request.roomCode() != null && !request.roomCode().isBlank();

        if (!hasToken && !hasCode) {
            throw new BadRequestException("JOIN_IDENTIFIER_REQUIRED", "Provide a room code or invitation token");
        }

        RoomInvitation invitation = null;
        Room room;

        if (hasToken) {
            invitation = invitationRepository.findByToken(request.invitationToken().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("INVALID_INVITATION", "Invitation link not found"));
            validateInvitationUsable(invitation);
            room = invitation.getRoom();

            if (hasCode) {
                String normalizedCode = normalizeRoomCode(request.roomCode());
                if (!room.getRoomCode().equalsIgnoreCase(normalizedCode)) {
                    throw new BadRequestException("INVITATION_ROOM_MISMATCH", "Invitation does not belong to this room");
                }
            }
        } else {
            String normalizedCode = normalizeRoomCode(request.roomCode());
            room = roomRepository.findByRoomCodeIgnoreCase(normalizedCode)
                    .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "No listening room found with code " + request.roomCode().trim()));
        }

        if (room.getStatus() == RoomStatus.CLOSED) {
            throw new ConflictException("ROOM_CLOSED", "This listening room has already been closed");
        }

        if (room.getVisibility() == RoomVisibility.PRIVATE && invitation == null && !user.admin()) {
            throw new ForbiddenException(
                    "PRIVATE_ROOM_INVITE_REQUIRED",
                    "This is a private room. A valid invitation link is required to join."
            );
        }

        Optional<Member> existingOpt = memberRepository.findByRoomIdAndUserId(room.getId(), user.userId());
        if (existingOpt.isPresent()) {
            Member existing = existingOpt.get();
            if (existing.getMembershipStatus() == MembershipStatus.ACTIVE) {
                throw new ConflictException("ALREADY_A_MEMBER", "You are already a member of this room");
            }
            if (existing.getMembershipStatus() == MembershipStatus.REMOVED && invitation == null && !user.admin()) {
                throw new ForbiddenException("MEMBER_REMOVED", "You were removed from this room by the host");
            }
        }

        long activeCount = memberRepository.countByRoomIdAndMembershipStatus(room.getId(), MembershipStatus.ACTIVE);
        if (activeCount >= room.getMaxMembers()) {
            throw new ConflictException("ROOM_FULL", "This room has reached its maximum capacity of " + room.getMaxMembers() + " members");
        }

        Instant now = Instant.now();
        Member member = existingOpt.orElseGet(Member::new);
        member.setRoom(room);
        member.setUserId(user.userId());
        member.setDisplayName(user.displayName());
        member.setRole(MemberRole.LISTENER);
        member.setConnectionStatus(ConnectionStatus.ONLINE);
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setJoinedAt(now);
        member.setLastSeenAt(now);
        member.setLeftAt(null);
        Member savedMember = memberRepository.save(member);

        if (invitation != null) {
            invitation.setUseCount(invitation.getUseCount() + 1);
            invitationRepository.save(invitation);
        }

        long updatedActiveCount = activeCount + 1;
        long updatedOnlineCount = memberRepository.countByRoomIdAndMembershipStatusAndConnectionStatus(
                room.getId(), MembershipStatus.ACTIVE, ConnectionStatus.ONLINE);

        var memberResponse = roomMapper.toMemberResponse(savedMember);
        var roomResponse = roomMapper.toRoomResponse(room, updatedActiveCount, updatedOnlineCount, savedMember.getRole());

        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(room.getId()),
                room.getId(),
                "MEMBER_JOINED",
                Map.of(
                        "member", memberResponse,
                        "activeMemberCount", updatedActiveCount
                )
        );

        return new JoinRoomResponse(roomResponse, memberResponse);
    }

    @Transactional
    public RoomResponse closeRoom(UUID roomId, AuthenticatedUser user) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, user);

        Instant now = Instant.now();
        room.setStatus(RoomStatus.CLOSED);
        room.setClosedAt(now);
        Room saved = roomRepository.save(room);

        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                "ROOM_CLOSED",
                Map.of(
                        "roomId", roomId,
                        "closedByUserId", user.userId(),
                        "closedAt", now.toString()
                )
        );

        return toRoomResponseForUser(saved, user);
    }

    private void validateInvitationUsable(RoomInvitation invitation) {
        if (invitation.isRevoked()) {
            throw new BadRequestException("INVITATION_REVOKED", "This invitation link has been revoked");
        }
        if (invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("INVITATION_EXPIRED", "This invitation link has expired");
        }
        if (invitation.getMaxUses() != null && invitation.getUseCount() >= invitation.getMaxUses()) {
            throw new BadRequestException("INVITATION_EXHAUSTED", "This invitation link has reached its usage limit");
        }
    }

    private RoomResponse toRoomResponseForUser(Room room, AuthenticatedUser user) {
        long activeCount = memberRepository.countByRoomIdAndMembershipStatus(room.getId(), MembershipStatus.ACTIVE);
        long onlineCount = memberRepository.countByRoomIdAndMembershipStatusAndConnectionStatus(
                room.getId(), MembershipStatus.ACTIVE, ConnectionStatus.ONLINE);
        MemberRole role = memberRepository
                .findByRoomIdAndUserIdAndMembershipStatus(room.getId(), user.userId(), MembershipStatus.ACTIVE)
                .map(Member::getRole)
                .orElse(user.admin() ? MemberRole.ADMIN : null);

        return roomMapper.toRoomResponse(room, activeCount, onlineCount, role);
    }

    private String generateUniqueRoomCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = randomCodeBlock(4) + "-" + randomCodeBlock(4);
            if (!roomRepository.existsByRoomCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique room code");
    }

    private String randomCodeBlock(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    private String normalizeRoomCode(String raw) {
        String cleaned = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (cleaned.length() == 8) {
            return cleaned.substring(0, 4) + "-" + cleaned.substring(4);
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }
}
