package com.listeningroom.features.room.service;

import com.listeningroom.features.room.dto.LeaveRoomResponse;
import com.listeningroom.features.room.dto.MemberResponse;
import com.listeningroom.features.room.dto.UpdateMemberRoleRequest;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.mapper.RoomMapper;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RoomMemberService {

    private final MemberRepository memberRepository;
    private final RoomAccessService roomAccessService;
    private final HostHandoverService hostHandoverService;
    private final RoomMapper roomMapper;
    private final WebSocketEventPublisher eventPublisher;

    public RoomMemberService(
            MemberRepository memberRepository,
            RoomAccessService roomAccessService,
            HostHandoverService hostHandoverService,
            RoomMapper roomMapper,
            WebSocketEventPublisher eventPublisher
    ) {
        this.memberRepository = memberRepository;
        this.roomAccessService = roomAccessService;
        this.hostHandoverService = hostHandoverService;
        this.roomMapper = roomMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> getMembers(UUID roomId, AuthenticatedUser user) {
        Room room = roomAccessService.requireRoom(roomId);
        boolean isActiveMember = memberRepository
                .findByRoomIdAndUserIdAndMembershipStatus(roomId, user.userId(), MembershipStatus.ACTIVE)
                .isPresent();

        if (room.getVisibility() == RoomVisibility.PRIVATE && !isActiveMember && !user.admin()) {
            throw new ForbiddenException("PRIVATE_ROOM", "Only room members can view members of a private room");
        }

        return memberRepository.findByRoomIdAndMembershipStatusOrderByJoinedAtAsc(roomId, MembershipStatus.ACTIVE)
                .stream()
                .map(roomMapper::toMemberResponse)
                .toList();
    }

    @Transactional
    public MemberResponse updateMemberRole(
            UUID roomId,
            UUID memberId,
            UpdateMemberRoleRequest request,
            AuthenticatedUser actor
    ) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, actor);

        if (request.role() != MemberRole.DJ && request.role() != MemberRole.LISTENER) {
            throw new BadRequestException("INVALID_ROLE_CHANGE", "Role can only be updated to DJ or LISTENER here");
        }

        Member target = memberRepository.findByIdAndRoomId(memberId, roomId)
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBER_NOT_FOUND", "Active room member not found"));

        if (target.getRole() == MemberRole.HOST) {
            throw new BadRequestException("CANNOT_DEMOTE_HOST", "Use host handover to transfer host ownership");
        }

        MemberRole previousRole = target.getRole();
        target.setRole(request.role());
        Member saved = memberRepository.save(target);

        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                "MEMBER_ROLE_UPDATED",
                Map.of(
                        "memberId", saved.getId(),
                        "userId", saved.getUserId(),
                        "previousRole", previousRole.name(),
                        "newRole", saved.getRole().name()
                )
        );

        return roomMapper.toMemberResponse(saved);
    }

    @Transactional
    public void removeMember(UUID roomId, UUID memberId, AuthenticatedUser actor) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        roomAccessService.requireHostOrAdmin(room, actor);

        Member target = memberRepository.findByIdAndRoomId(memberId, roomId)
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBER_NOT_FOUND", "Active room member not found"));

        if (target.getRole() == MemberRole.HOST) {
            throw new BadRequestException("CANNOT_REMOVE_HOST", "The room host cannot be removed");
        }

        target.setMembershipStatus(MembershipStatus.REMOVED);
        target.setConnectionStatus(ConnectionStatus.OFFLINE);
        target.setLeftAt(Instant.now());
        memberRepository.save(target);

        long remainingCount = memberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE);
        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                "MEMBER_REMOVED",
                Map.of(
                        "memberId", target.getId(),
                        "userId", target.getUserId(),
                        "displayName", target.getDisplayName(),
                        "reason", "REMOVED",
                        "activeMemberCount", remainingCount
                )
        );
    }

    @Transactional
    public LeaveRoomResponse leaveRoom(UUID roomId, AuthenticatedUser actor) {
        Room room = roomAccessService.requireRoom(roomId);
        Member member = roomAccessService.requireActiveMember(roomId, actor.userId());

        if (room.getStatus() == RoomStatus.CLOSED) {
            member.setMembershipStatus(MembershipStatus.LEFT);
            member.setConnectionStatus(ConnectionStatus.OFFLINE);
            member.setLeftAt(Instant.now());
            memberRepository.save(member);
            return new LeaveRoomResponse(roomId, RoomStatus.CLOSED, null);
        }

        if (member.getRole() == MemberRole.HOST) {
            return hostHandoverService.handleHostDeparture(room, member);
        }

        member.setMembershipStatus(MembershipStatus.LEFT);
        member.setConnectionStatus(ConnectionStatus.OFFLINE);
        member.setLeftAt(Instant.now());
        memberRepository.save(member);

        long remainingCount = memberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE);
        eventPublisher.publish(
                RoomTopicDestinations.membersTopic(roomId),
                roomId,
                "MEMBER_LEFT",
                Map.of(
                        "memberId", member.getId(),
                        "userId", member.getUserId(),
                        "displayName", member.getDisplayName(),
                        "reason", "LEFT",
                        "activeMemberCount", remainingCount
                )
        );

        return new LeaveRoomResponse(roomId, room.getStatus(), room.getHostUserId());
    }
}
