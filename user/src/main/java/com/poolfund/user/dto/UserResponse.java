package com.poolfund.user.dto;

import java.util.UUID;

public record UserResponse(
        UUID userId,
        String email,
        String fullName
) {
}
