package com.listeningroom.features.room.service;

import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import com.listeningroom.shared.exception.ConflictException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class RoomAccessService {

    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;

    public RoomAccessService(RoomRepository roomRepository, MemberRepository memberRepository) {
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
    }

    public Room requireRoom(UUID roomId) {
        return roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND", "Listening room not found"));
    }

    public Room requireActiveRoom(UUID roomId) {
        Room room = requireRoom(roomId);
        if (room.getStatus() == RoomStatus.CLOSED) {
            throw new ConflictException("ROOM_CLOSED", "This listening room has been closed");
        }
        return room;
    }

    public Member requireActiveMember(UUID roomId, UUID userId) {
        return memberRepository.findByRoomIdAndUserIdAndMembershipStatus(roomId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ForbiddenException("NOT_ROOM_MEMBER", "You are not an active member of this room"));
    }

    public void requireHostOrAdmin(Room room, AuthenticatedUser user) {
        if (user.admin()) {
            return;
        }
        Member member = requireActiveMember(room.getId(), user.userId());
        if (member.getRole() != MemberRole.HOST) {
            throw new ForbiddenException("HOST_REQUIRED", "Only the room host or an admin can perform this action");
        }
    }

    public void requireHostOnly(Room room, AuthenticatedUser user) {
        if (user.admin()) {
            return;
        }
        Member member = requireActiveMember(room.getId(), user.userId());
        if (member.getRole() != MemberRole.HOST) {
            throw new ForbiddenException("HOST_REQUIRED", "Only the current room host can perform this action");
        }
    }
}
