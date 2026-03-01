package com.systemdesigndaily.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

public record AuthResponse(
        @JsonProperty("access_token") String token,
        @JsonProperty("user_id") UUID userId,
        String email,
        @JsonProperty("requires_totp") Boolean requiresTotp
) {
    public AuthResponse(String token, UUID userId, String email) {
        this(token, userId, email, null);
    }
}
