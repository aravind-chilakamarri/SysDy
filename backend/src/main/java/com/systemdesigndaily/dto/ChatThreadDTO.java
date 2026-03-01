package com.systemdesigndaily.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChatThreadDTO(
        UUID id,
        UUID articleId,
        LocalDateTime createdAt
) {}
