package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.RoomStatus;

import java.util.UUID;

public record LeaveRoomResponse(
        UUID roomId,
        RoomStatus roomStatus,
        UUID newHostUserId
) {
}
