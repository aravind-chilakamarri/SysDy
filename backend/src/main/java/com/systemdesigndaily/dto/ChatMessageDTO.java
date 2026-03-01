package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChatMessageDTO(
        UUID id,
        String role,
        String content,
        JsonNode citations,
        LocalDateTime createdAt
) {}
