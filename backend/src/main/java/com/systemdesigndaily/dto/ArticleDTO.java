package com.systemdesigndaily.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ArticleDTO(
        UUID id,
        UUID sourceId,
        String sourceName,
        String title,
        String author,
        LocalDateTime publishedAt,
        String canonicalUrl,
        String status,
        Boolean isRead,
        Double groundedScore
) {}
