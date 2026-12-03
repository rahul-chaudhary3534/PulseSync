package com.listeningroom.features.room.mapper;

import com.listeningroom.features.room.dto.InvitationResponse;
import com.listeningroom.features.room.dto.MemberResponse;
import com.listeningroom.features.room.dto.RoomResponse;
import com.listeningroom.features.room.entity.Member;
import com.listeningroom.features.room.entity.Room;
import com.listeningroom.features.room.entity.RoomInvitation;
import com.listeningroom.features.room.enums.MemberRole;
import org.springframework.stereotype.Component;

@Component
public class RoomMapper {

    public RoomResponse toRoomResponse(
            Room room,
            long activeMemberCount,
            long onlineMemberCount,
            MemberRole currentUserRole
    ) {
        return new RoomResponse(
                room.getId(),
                room.getRoomCode(),
                room.getName(),
                room.getDescription(),
                room.getVisibility(),
                room.getStatus(),
                room.getMaxMembers(),
                room.getHostUserId(),
                activeMemberCount,
                onlineMemberCount,
                currentUserRole,
                room.getCreatedAt(),
                room.getClosedAt()
        );
    }

    public MemberResponse toMemberResponse(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getRoom().getId(),
                member.getUserId(),
                member.getDisplayName(),
                member.getRole(),
                member.getConnectionStatus(),
                member.getMembershipStatus(),
                member.getJoinedAt(),
                member.getLastSeenAt()
        );
    }

    public InvitationResponse toInvitationResponse(RoomInvitation invitation) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getRoom().getId(),
                invitation.getToken(),
                "/invite/" + invitation.getToken(),
                invitation.getExpiresAt(),
                invitation.getMaxUses(),
                invitation.getUseCount(),
                invitation.isRevoked(),
                invitation.getCreatedAt()
        );
    }
}
