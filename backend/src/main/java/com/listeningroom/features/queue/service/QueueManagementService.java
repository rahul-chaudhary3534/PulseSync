package com.listeningroom.features.queue.service;

import com.listeningroom.features.queue.entity.QueueItem;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class QueueManagementService {

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;

    public QueueManagementService(RoomRepository roomRepository, MemberRepository memberRepository) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
    }

    public Room requireAccessibleRoom(UUID roomId, AuthenticatedUser user) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "Listening room not found"));

        if (room.getVisibility() == RoomVisibility.PRIVATE && !user.admin()) {
            memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, user.userId(), MembershipStatus.ACTIVE)
                    .orElseThrow(() -> new ForbiddenException("PRIVATE_ROOM", "You must be an active member of this room"));
        }
        return room;
    }

    public Room requireActiveRoom(UUID roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "Listening room not found"));
        if (room.getStatus() == RoomStatus.CLOSED) {
            throw new ConflictException("ROOM_CLOSED", "Cannot modify queue in a closed room");
        }
        return room;
    }

    public Member requireActiveMember(UUID roomId, AuthenticatedUser user) {
        return memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, user.userId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ForbiddenException("NOT_ROOM_MEMBER", "You must be an active room member"));
    }

    public void requireAddPermission(UUID roomId, AuthenticatedUser actor) {
        if (actor.admin()) {
            return;
        }
        requireActiveMember(roomId, actor);
    }

    public void requireRemovePermission(UUID roomId, QueueItem item, AuthenticatedUser actor) {
        if (actor.admin()) {
            return;
        }
        Member member = requireActiveMember(roomId, actor);
        boolean isHostOrDj = member.getRole() == MemberRole.HOST || member.getRole() == MemberRole.DJ;
        boolean isOwner = item.getAddedByUserId().equals(actor.userId());
        if (!isHostOrDj && !isOwner) {
            throw new ForbiddenException(
                    "QUEUE_REMOVE_FORBIDDEN",
                    "Only the Host, a DJ, or the member who added this track can remove it"
            );
        }
    }

    public void requireDjOrHostPermission(UUID roomId, AuthenticatedUser actor) {
        if (actor.admin()) {
            return;
        }
        Member member = requireActiveMember(roomId, actor);
        if (member.getRole() != MemberRole.HOST && member.getRole() != MemberRole.DJ) {
            throw new ForbiddenException(
                    "QUEUE_CONTROL_FORBIDDEN",
                    "Only the room Host or an authorized DJ can reorder or advance the queue"
            );
        }
    }
}
