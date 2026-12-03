package com.listeningroom.features.room.dto;

public record JoinRoomRequest(
        String roomCode,
        String invitationToken
) {
}
