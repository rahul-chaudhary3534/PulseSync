package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.MemberRole;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record HandoverHostRequest(
        @NotNull(message = "Target member ID is required")
        UUID targetMemberId,
        MemberRole previousHostNewRole
) {
}
