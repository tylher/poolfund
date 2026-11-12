package com.poolfund.circle.client;

import java.util.UUID;

public record UserResponse(
        UUID userId,
        String fullName,
        String email
) {
}
