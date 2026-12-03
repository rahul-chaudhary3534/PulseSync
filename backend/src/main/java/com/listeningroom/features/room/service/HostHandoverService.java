package com.listeningroom.features.room.service;

import com.listeningroom.features.room.dto.HandoverHostRequest;
import com.listeningroom.features.room.dto.LeaveRoomResponse;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.ConnectionStatus;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.mapper.RoomMapper;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.shared.common.RoomTopicDestinations;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import com.listeningroom.shared.websocket.WebSocketEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class HostHandoverService {

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final RoomAccessService roomAccessService;
    private final RoomMapper roomMapper;
    private final WebSocketEventPublisher eventPublisher;

    public HostHandoverService(
            RoomRepository roomRepository,
            MemberRepository memberRepository,
            RoomAccessService roomAccessService,
            RoomMapper roomMapper,
            WebSocketEventPublisher eventPublisher
    ) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.roomAccessService = roomAccessService;
        this.roomMapper = roomMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RoomResponse handoverHost(UUID roomId, HandoverHostRequest request, AuthenticatedUser actor) {
        Room room = roomAccessService.requireActiveRoom(roomId);
        roomAccessService.requireHostOnly(room, actor);

        Member currentHost = memberRepository
                .findByRoomIdAndRoleAndMembershipStatus(roomId, MemberRole.HOST, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("HOST_NOT_FOUND", "Active host not found"));

        Member targetMember = memberRepository.findByIdAndRoomId(request.targetMemberId(), roomId)
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBER_NOT_FOUND", "Target active member not found"));

        if (targetMember.getId().equals(currentHost.getId())) {
            throw new BadRequestException("INVALID_HANDOVER", "Target member is already the room host");
        }

        MemberRole demotedRole = request.previousHostNewRole() == null ? MemberRole.DJ : request.previousHostNewRole();
        if (demotedRole != MemberRole.DJ && demotedRole != MemberRole.LISTENER) {
            throw new BadRequestException("INVALID_HANDOVER", "Previous host role must be DJ or LISTENER");
        }

        MemberRole targetPreviousRole = targetMember.getRole();
        currentHost.setRole(demotedRole);
        targetMember.setRole(MemberRole.HOST);
        room.setHostUserId(targetMember.getUserId());

        memberRepository.save(currentHost);
        memberRepository.save(targetMember);
        roomRepository.save(room);

        String topic = RoomTopicDestinations.membersTopic(roomId);
        eventPublisher.publish(topic, roomId, "MEMBER_ROLE_UPDATED", Map.of(
                "memberId", currentHost.getId(),
                "userId", currentHost.getUserId(),
                "previousRole", MemberRole.HOST.name(),
                "newRole", demotedRole.name()
        ));
        eventPublisher.publish(topic, roomId, "MEMBER_ROLE_UPDATED", Map.of(
                "memberId", targetMember.getId(),
                "userId", targetMember.getUserId(),
                "previousRole", targetPreviousRole.name(),
                "newRole", MemberRole.HOST.name()
        ));
        eventPublisher.publish(topic, roomId, "HOST_CHANGED", Map.of(
                "previousHostUserId", currentHost.getUserId(),
                "previousHostNewRole", demotedRole.name(),
                "newHostUserId", targetMember.getUserId(),
                "newHostMemberId", targetMember.getId(),
                "newHostDisplayName", targetMember.getDisplayName(),
                "automatic", false
        ));

        long activeCount = memberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE);
        long onlineCount = memberRepository.countByRoomIdAndMembershipStatusAndConnectionStatus(
                roomId, MembershipStatus.ACTIVE, ConnectionStatus.ONLINE);

        MemberRole callerRole = actor.userId().equals(currentHost.getUserId())
                ? demotedRole
                : (actor.userId().equals(targetMember.getUserId()) ? MemberRole.HOST : null);

        return roomMapper.toRoomResponse(room, activeCount, onlineCount, callerRole);
    }

    @Transactional
    public LeaveRoomResponse handleHostDeparture(Room room, Member departingHost) {
        UUID roomId = room.getId();
        Instant now = Instant.now();

        departingHost.setMembershipStatus(MembershipStatus.LEFT);
        departingHost.setConnectionStatus(ConnectionStatus.OFFLINE);
        departingHost.setLeftAt(now);
        departingHost.setRole(MemberRole.LISTENER);
        memberRepository.save(departingHost);

        List<Member> remaining = memberRepository
                .findByRoomIdAndMembershipStatusOrderByJoinedAtAsc(roomId, MembershipStatus.ACTIVE);

        String topic = RoomTopicDestinations.membersTopic(roomId);
        eventPublisher.publish(topic, roomId, "MEMBER_LEFT", Map.of(
                "memberId", departingHost.getId(),
                "userId", departingHost.getUserId(),
                "displayName", departingHost.getDisplayName(),
                "reason", "LEFT",
                "activeMemberCount", remaining.size()
        ));

        if (remaining.isEmpty()) {
            room.setStatus(RoomStatus.CLOSED);
            room.setClosedAt(now);
            roomRepository.save(room);

            eventPublisher.publish(topic, roomId, "ROOM_CLOSED", Map.of(
                    "roomId", roomId,
                    "closedByUserId", departingHost.getUserId(),
                    "closedAt", now.toString()
            ));
            return new LeaveRoomResponse(roomId, RoomStatus.CLOSED, null);
        }

        // Elect next host: ONLINE preferred over OFFLINE, DJ preferred over LISTENER, earliest join first
        Member successor = remaining.stream()
                .min(Comparator
                        .comparingInt((Member m) -> m.getConnectionStatus() == ConnectionStatus.ONLINE ? 0 : 1)
                        .thenComparingInt(m -> m.getRole() == MemberRole.DJ ? 0 : 1)
                        .thenComparing(Member::getJoinedAt))
                .orElseThrow();

        MemberRole previousRole = successor.getRole();
        successor.setRole(MemberRole.HOST);
        room.setHostUserId(successor.getUserId());
        memberRepository.save(successor);
        roomRepository.save(room);

        eventPublisher.publish(topic, roomId, "MEMBER_ROLE_UPDATED", Map.of(
                "memberId", successor.getId(),
                "userId", successor.getUserId(),
                "previousRole", previousRole.name(),
                "newRole", MemberRole.HOST.name()
        ));
        eventPublisher.publish(topic, roomId, "HOST_CHANGED", Map.of(
                "previousHostUserId", departingHost.getUserId(),
                "previousHostNewRole", MemberRole.LISTENER.name(),
                "newHostUserId", successor.getUserId(),
                "newHostMemberId", successor.getId(),
                "newHostDisplayName", successor.getDisplayName(),
                "automatic", true
        ));

        return new LeaveRoomResponse(roomId, RoomStatus.ACTIVE, successor.getUserId());
    }
}
