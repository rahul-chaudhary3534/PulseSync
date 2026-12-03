package com.listeningroom.shared.security;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String displayName,
        boolean admin
) {
}
