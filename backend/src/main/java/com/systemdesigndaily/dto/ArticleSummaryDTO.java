package com.systemdesigndaily.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ArticleSummaryDTO(
        UUID id,
        String title,
        String sourceName,
        LocalDateTime publishedAt,
        String status,
        Boolean isRead
) {}
