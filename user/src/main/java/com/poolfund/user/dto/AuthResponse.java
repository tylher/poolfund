package com.poolfund.user.dto;

import java.util.UUID;

public record AuthResponse (
    String token,

    UUID userId
){}
