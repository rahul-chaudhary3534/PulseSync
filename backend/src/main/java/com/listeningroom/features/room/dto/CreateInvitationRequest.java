package com.listeningroom.features.room.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CreateInvitationRequest(
        @Min(value = 1, message = "Expiration must be at least 1 hour")
        @Max(value = 720, message = "Expiration cannot exceed 720 hours")
        Integer expiresInHours,

        @Min(value = 1, message = "Max uses must be at least 1")
        @Max(value = 1000, message = "Max uses cannot exceed 1000")
        Integer maxUses
) {
}
