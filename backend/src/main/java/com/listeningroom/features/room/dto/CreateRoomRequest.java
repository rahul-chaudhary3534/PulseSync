package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.RoomVisibility;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(
        @NotBlank(message = "Room name is required")
        @Size(min = 2, max = 80, message = "Room name must be between 2 and 80 characters")
        String name,

        @Size(max = 500, message = "Description cannot exceed 500 characters")
        String description,

        @NotNull(message = "Visibility is required")
        RoomVisibility visibility,

        @Min(value = 2, message = "Maximum members must be at least 2")
        @Max(value = 200, message = "Maximum members cannot exceed 200")
        Integer maxMembers
) {
}
