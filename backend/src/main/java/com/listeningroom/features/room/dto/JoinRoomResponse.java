package com.listeningroom.features.room.dto;

public record JoinRoomResponse(
        RoomResponse room,
        MemberResponse member
) {
}
