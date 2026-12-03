package com.listeningroom.features.room.dto;

import com.listeningroom.features.room.enums.MemberRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull(message = "Role is required")
        MemberRole role
) {
}
